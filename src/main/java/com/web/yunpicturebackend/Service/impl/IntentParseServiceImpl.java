package com.web.yunpicturebackend.Service.impl;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;

import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.stereotype.Service;

import com.web.yunpicturebackend.Service.IntentParseService;
import com.web.yunpicturebackend.exception.BusinessException;
import com.web.yunpicturebackend.exception.ErrorCode;
import com.web.yunpicturebackend.model.dto.plan.QueryGroup;
import com.web.yunpicturebackend.model.dto.plan.SearchIntent;

import cn.hutool.core.collection.CollUtil;
import cn.hutool.core.util.StrUtil;
import cn.hutool.json.JSONArray;
import cn.hutool.json.JSONObject;
import cn.hutool.json.JSONUtil;
import dev.langchain4j.data.message.UserMessage;
import dev.langchain4j.model.chat.ChatLanguageModel;
import lombok.extern.slf4j.Slf4j;

/**
 * 检索意图解析实现。
 * <p>
 * 核心思想：<b>LLM 只负责翻译，不负责决策</b>。
 * <ul>
 * <li>它把抽象情绪翻译成具象名词（"悲凉" -> "落叶/枯树/阴天"）</li>
 * <li>它区分"用户给的"（mustInclude）和"我补的"（softKeywords）</li>
 * <li>它按输入具体度决定展开成几组</li>
 * </ul>
 * 但它<b>不被信任</b>：输出一律经过 {@link #normalize} 校验和修复，
 * 硬约束无论 LLM 是否听话都会被强制注入。
 */
@Slf4j
@Service("llmIntentParseService")
public class IntentParseServiceImpl implements IntentParseService {

  /**
   * 分组数硬上限。不是业务规则，是防 LLM 抽风输出 10 组导致检索次数爆炸的安全阀。
   */
  private static final int MAX_GROUPS = 4;

  /**
   * 单组关键词上限
   */
  private static final int MAX_KEYWORDS_PER_GROUP = 6;

  /**
   * 软关键词上限
   */
  private static final int MAX_SOFT_KEYWORDS = 6;

  /**
   * 单个检索词最大长度。超过说明 LLM 把整句话当关键词了，过滤掉。
   */
  private static final int MAX_TERM_LENGTH = 20;

  private static final String PROMPT_TEMPLATE = """
      你是检索意图解析器。把用户的自然语言需求，转换成结构化的检索意图。

      【用户输入】
      {query}

      【解析规则】

      1. mustInclude：用户在输入里【明确点名】的要素，必须原样提取，不得增删改。
         例：用户说"要咖啡和围巾"  -> mustInclude = ["咖啡","围巾"]
         例：用户只说"秋天氛围"    -> mustInclude = []
         注意：出现"包括/要有/需要/加上/包含"等词时，后面跟的就是 mustInclude。

      2. mustExclude：用户明确排除的要素，例如"不要人物" -> ["人物"]。没有则空数组。

      3. mood：用户描述的氛围、风格或情绪，用一句话概括。没有则空字符串。

      4. groups：检索分组。组数由【输入的具体度】决定，严禁为了凑数而硬拆：

         输入类型            组数    每组做什么
         ------------------------------------------------------------------
         只有模糊氛围         3~4组   每组建一个情绪或风格方向，方向间要有明显反差
         氛围 + 明确要素      2组     每组换一种视觉呈现，但都必须包含全部 mustInclude
         只有明确要素         1~2组   直接按要素组织检索
         单一具体物体         1组     直接检索

         用户说得越具体，展开的组数越少。用户已经很明确时硬凑3组只会让他困惑。

      5. keywords 必须是【图里能拍到的具体东西】的名词或名词短语。
         正确：咖啡杯特写、围巾纹理、落叶、枯树、阴天、落地窗、毛衣、暖阳下的木桌
         错误：温暖、悲凉、高级感、氛围感、秋天、情绪、搭配

         如果用户给的是抽象词，你必须把它翻译成具象名词：
         "悲凉" -> ["落叶","枯树","阴天"]
         "温暖" -> ["阳光","毛毯","热饮"]

      6. 任何 group 的 keywords 都不得与 mustInclude 冲突，也不得替换掉 mustInclude。

      7. softKeywords：只放用户没提、但和氛围相关、可有可无的具象名词，最多4个。

      8. 你只生成检索意图，不展示图片；不要输出图片列表、图片 URL、图片名称或图片数量，也不要编造图库中不存在的画面，是否有对应素材由系统真实检索决定。

      【输出格式】严格返回 JSON，不要 markdown 代码块，不要任何解释文字：

      {"intent":"一句话复述用户需求","mustInclude":[],"mustExclude":[],"mood":"","expandLevel":"NONE","softKeywords":[],"groups":[{"name":"分组名","keywords":["词1","词2"],"rationale":"为什么这么分组"}]}

      expandLevel 取值：NONE（不展开）/ PARTIAL（部分展开）/ FULL（充分展开）

      【示例1】用户只给模糊氛围，需要充分展开
      输入：我需要一些秋天氛围的图片做成海报
      输出：{"intent":"为秋天主题海报寻找配图","mustInclude":[],"mustExclude":[],"mood":"秋天氛围","expandLevel":"FULL","softKeywords":["毛衣","木质"],"groups":[{"name":"萧瑟秋意","keywords":["落叶","枯树","阴天"],"rationale":"低饱和冷调，表达克制和高级感"},{"name":"丰收暖阳","keywords":["金黄树叶","阳光","果实"],"rationale":"暖色高饱和，表达治愈感"},{"name":"城市秋日","keywords":["街道","咖啡杯","风衣"],"rationale":"都市生活场景，适合情感叙事"}]}

      【示例2】氛围 + 明确要素，部分展开，且必须保留要素
      输入：我需要一些秋天氛围的图片包括咖啡，围巾
      输出：{"intent":"秋天氛围配图，必须包含咖啡和围巾","mustInclude":["咖啡","围巾"],"mustExclude":[],"mood":"秋天氛围","expandLevel":"PARTIAL","softKeywords":["落叶","木质桌面"],"groups":[{"name":"温暖特写","keywords":["咖啡","围巾","咖啡杯特写"],"rationale":"近景质感，突出材质，适合海报主视觉"},{"name":"生活场景","keywords":["咖啡","围巾","咖啡馆"],"rationale":"带环境的生活场景，适合情感叙事"}]}

      【示例3】需求已经完全明确，不展开
      输入：咖啡
      输出：{"intent":"寻找咖啡相关图片","mustInclude":["咖啡"],"mustExclude":[],"mood":"","expandLevel":"NONE","softKeywords":[],"groups":[{"name":"直接检索","keywords":["咖啡"],"rationale":"需求明确，无需展开"}]}
      """;

  private final ChatLanguageModel agentChatModel;

  /**
   * 显式构造器：项目里没有 lombok.config，@RequiredArgsConstructor 不会把 @Qualifier 复制到构造参数上，
   * 而容器里有两个 ChatLanguageModel（agentChatModel / visionChatModel），必须显式指定。
   */
  public IntentParseServiceImpl(
      @Qualifier("agentChatModel") ChatLanguageModel agentChatModel) {
    this.agentChatModel = agentChatModel;
  }

  @Override
  public SearchIntent parse(String rawQuery) {
    if (StrUtil.isBlank(rawQuery)) {
      throw new BusinessException(ErrorCode.PARAMS_ERROR, "检索需求不能为空");
    }
    String query = rawQuery.trim();
    try {
      String response = agentChatModel
          .chat(UserMessage.from(buildPrompt(query)))
          .aiMessage()
          .text();
      SearchIntent intent = parseJson(response, query);
      log.info("意图解析完成 query={} expandLevel={} groups={} mustInclude={} keywords={}",
          query,
          intent.getExpandLevel(),
          intent.getGroups().size(),
          intent.getMustInclude(),
          intent.allKeywords());
      return intent;
    } catch (Exception e) {
      // 契约：解析永不阻断主链路，失败就退化成"直接用原文检索"
      log.warn("意图解析失败，降级为直接检索，query={}", query, e);
      return fallback(query);
    }
  }

  /**
   * 把 LLM 的原始返回解析成 {@link SearchIntent} 并修复。
   * <p>
   * 单独抽出来是为了可以脱离模型做单元测试（不依赖 API Key）。
   *
   * @param rawResponse LLM 原始返回，可能带 markdown 包裹
   * @param rawQuery    用户原始输入
   */
  public SearchIntent parseJson(String rawResponse, String rawQuery) {
    JSONObject json = JSONUtil.parseObj(extractJson(rawResponse));
    SearchIntent intent = new SearchIntent();
    intent.setRawQuery(StrUtil.trimToEmpty(rawQuery));
    intent.setIntent(json.getStr("intent", StrUtil.trimToEmpty(rawQuery)));
    intent.setMustInclude(readStringList(json, "mustInclude"));
    intent.setMustExclude(readStringList(json, "mustExclude"));
    intent.setMood(StrUtil.trimToEmpty(json.getStr("mood")));
    intent.setSoftKeywords(readStringList(json, "softKeywords"));
    intent.setExpandLevel(StrUtil.trimToEmpty(json.getStr("expandLevel")));
    intent.setGroups(readGroups(json));
    return normalize(intent, rawQuery);
  }

  /**
   * 校验与修复。这是整个类里最值钱的一段——LLM 一定会时不时不听话。
   */
  SearchIntent normalize(SearchIntent intent, String rawQuery) {
    String query = StrUtil.trimToEmpty(rawQuery);
    intent.setRawQuery(query);
    intent.setFallback(false);
    intent.setIntent(StrUtil.blankToDefault(intent.getIntent(), query));

    // ① 清洗各个词列表
    List<String> mustInclude = cleanTerms(intent.getMustInclude(), MAX_KEYWORDS_PER_GROUP);
    List<String> mustExclude = cleanTerms(intent.getMustExclude(), MAX_KEYWORDS_PER_GROUP);
    intent.setMustInclude(mustInclude);
    intent.setMustExclude(mustExclude);
    intent.setSoftKeywords(cleanTerms(intent.getSoftKeywords(), MAX_SOFT_KEYWORDS));

    // ② 清洗分组：丢空组、过滤被排除的词、截断组数
    List<QueryGroup> groups = new ArrayList<>();
    if (CollUtil.isNotEmpty(intent.getGroups())) {
      for (QueryGroup group : intent.getGroups()) {
        if (group == null) {
          continue;
        }
        List<String> keywords = cleanTerms(group.getKeywords(), MAX_KEYWORDS_PER_GROUP);
        keywords.removeIf(mustExclude::contains);
        if (CollUtil.isEmpty(keywords)) {
          continue;
        }
        group.setKeywords(keywords);
        group.setName(StrUtil.blankToDefault(group.getName(), "方案" + (groups.size() + 1)));
        group.setRationale(StrUtil.trimToEmpty(group.getRationale()));
        groups.add(group);
        if (groups.size() >= MAX_GROUPS) {
          break;
        }
      }
    }

    // ③ 一组都没有：优先用硬约束兜一组，兜不住才整体降级
    if (CollUtil.isEmpty(groups)) {
      if (CollUtil.isNotEmpty(mustInclude)) {
        groups.add(buildGroup("直接检索", mustInclude,
            "意图解析未产出分组，按硬约束直接检索"));
      } else {
        return fallback(query);
      }
    }

    // ④ 硬约束强制注入：不管 LLM 有没有把 mustInclude 写进各组，这里一律补上
    if (CollUtil.isNotEmpty(mustInclude)) {
      for (QueryGroup group : groups) {
        LinkedHashSet<String> merged = new LinkedHashSet<>(mustInclude);
        merged.addAll(group.getKeywords());
        List<String> keywords = new ArrayList<>(merged);
        // mustInclude 在列表最前面，截断时不会被切掉
        int limit = Math.max(MAX_KEYWORDS_PER_GROUP, mustInclude.size());
        if (keywords.size() > limit) {
          keywords = new ArrayList<>(keywords.subList(0, limit));
        }
        group.setKeywords(keywords);
      }
    }

    // ⑤ 统一编号，不信任 LLM 给的 id
    for (int i = 0; i < groups.size(); i++) {
      groups.get(i).setId(i + 1);
    }
    intent.setGroups(groups);

    // ⑥ expandLevel 缺失时按组数推断
    if (StrUtil.isBlank(intent.getExpandLevel())) {
      intent.setExpandLevel(groups.size() >= 3 ? "FULL" : groups.size() == 2 ? "PARTIAL" : "NONE");
    }
    return intent;
  }

  /**
   * 降级结果：单组、直接用原始输入检索。保证上层永远拿到可用结构。
   */
  private SearchIntent fallback(String rawQuery) {
    String query = StrUtil.trimToEmpty(rawQuery);
    SearchIntent intent = new SearchIntent();
    intent.setRawQuery(query);
    intent.setIntent(query);
    intent.setMood("");
    intent.setExpandLevel("NONE");
    intent.setFallback(true);
    intent.setGroups(new ArrayList<>(List.of(
        buildGroup("直接检索", new ArrayList<>(List.of(query)),
            "意图解析降级，直接使用原始输入检索"))));
    return intent;
  }

  private QueryGroup buildGroup(String name, List<String> keywords, String rationale) {
    QueryGroup group = new QueryGroup();
    group.setName(name);
    group.setRationale(rationale);
    group.setKeywords(new ArrayList<>(keywords));
    return group;
  }

  /**
   * 从 LLM 返回中抠出 JSON：兼容 markdown 代码块包裹和前后多余文字。
   */
  private String extractJson(String content) {
    if (StrUtil.isBlank(content)) {
      throw new BusinessException(ErrorCode.OPERATION_ERROR, "LLM 未返回内容");
    }
    String text = content.trim();
    if (text.startsWith("```")) {
      int newline = text.indexOf('\n');
      if (newline > 0) {
        text = text.substring(newline + 1);
      }
      if (text.endsWith("```")) {
        text = text.substring(0, text.length() - 3);
      }
      text = text.trim();
    }
    int start = text.indexOf('{');
    int end = text.lastIndexOf('}');
    if (start < 0 || end <= start) {
      throw new BusinessException(ErrorCode.OPERATION_ERROR, "LLM 返回内容不是合法 JSON");
    }
    return text.substring(start, end + 1);
  }

  private List<String> readStringList(JSONObject json, String key) {
    List<String> result = new ArrayList<>();
    Object value = json.get(key);
    if (value == null) {
      return result;
    }
    if (value instanceof JSONArray array) {
      for (Object item : array) {
        if (item != null) {
          result.add(String.valueOf(item));
        }
      }
      return result;
    }
    if (value instanceof List<?> list) {
      for (Object item : list) {
        if (item != null) {
          result.add(String.valueOf(item));
        }
      }
    }
    return result;
  }

  private List<QueryGroup> readGroups(JSONObject json) {
    List<QueryGroup> groups = new ArrayList<>();
    Object value = json.get("groups");
    if (!(value instanceof JSONArray array)) {
      return groups;
    }
    for (int i = 0; i < array.size(); i++) {
      Object item = array.get(i);
      if (!(item instanceof JSONObject groupJson)) {
        continue;
      }
      QueryGroup group = new QueryGroup();
      group.setName(StrUtil.blankToDefault(groupJson.getStr("name"), "方案" + (i + 1)));
      group.setKeywords(readStringList(groupJson, "keywords"));
      group.setRationale(StrUtil.trimToEmpty(groupJson.getStr("rationale")));
      groups.add(group);
    }
    return groups;
  }

  /**
   * 清洗词列表：去空、去过长（像句子）、去纯标点、去重、截断。
   */
  private List<String> cleanTerms(List<String> source, int limit) {
    LinkedHashSet<String> result = new LinkedHashSet<>();
    if (CollUtil.isNotEmpty(source)) {
      for (String term : source) {
        String cleaned = cleanTerm(term);
        if (cleaned == null || result.contains(cleaned)) {
          continue;
        }
        result.add(cleaned);
        if (result.size() >= limit) {
          break;
        }
      }
    }
    return new ArrayList<>(result);
  }

  private String cleanTerm(String term) {
    if (term == null) {
      return null;
    }
    String text = term.trim();
    if (text.isEmpty() || text.length() > MAX_TERM_LENGTH) {
      return null;
    }
    if (text.matches("^[\\p{Punct}\\s、，。！？；：]+$")) {
      return null;
    }
    return text;
  }

  private String buildPrompt(String query) {
    return PROMPT_TEMPLATE.replace("{query}", query);
  }
}
