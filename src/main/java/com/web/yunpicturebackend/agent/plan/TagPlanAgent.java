package com.web.yunpicturebackend.agent.plan;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.stereotype.Component;

import com.web.yunpicturebackend.exception.BusinessException;
import com.web.yunpicturebackend.exception.ErrorCode;
import com.web.yunpicturebackend.model.dto.plan.QueryGroup;

import cn.hutool.core.collection.CollUtil;
import cn.hutool.core.util.StrUtil;
import cn.hutool.json.JSONArray;
import cn.hutool.json.JSONObject;
import cn.hutool.json.JSONUtil;
import dev.langchain4j.data.message.UserMessage;
import dev.langchain4j.model.chat.ChatLanguageModel;
import lombok.extern.slf4j.Slf4j;

/**
 * 让文本大模型在规则/词典骨架上补充每一组的标签方案。
 * <p>
 * 模型只输出建议：tags 必须落在图库词表内、mustInclude/mustExclude 必须能在原话中找到，
 * 这些都由 {@link PlanValidator} 再校验一遍，模型不负责最终正确性。
 */
@Slf4j
@Component
public class TagPlanAgent {

  private static final String PROMPT = """
      你是云图库的配图标签规划器。你只负责生成检索方案，不负责展示图片；系统会根据方案从真实图库检索并返回图片。

      【最重要的约束】
      1. 你只能依据下面的【当前图库可用词表】和【当前图库真实素材样本】规划检索方向。
      2. 图库中不存在的图片、场景、物体、人物、动物、地点，一律不得出现在分组名、分组理由、keywords、tags 或 semanticQuery 中。
      3. 不要输出图片列表、图片 URL、图片文件名或图片数量；最终展示的图片只能来自系统对真实图库的检索结果。
      4. 如果真实素材中没有和用户需求匹配的方向，groups 直接返回空数组，不要为了凑“期望分组数”编造方向。
      5. 宁可少给方向或返回空数组，也不要编造一个图库里不存在的场景。

      【用户需求】
      %s

      【规则层已识别（硬约束只由规则层决定，不需要你改写）】
      任务：%s
      规则层必须包含：%s
      规则层必须排除：%s
      氛围：%s
      具体度：%s
      期望分组数：%d

      【当前图库可用词表】
      %s

      【当前图库真实素材样本】
      %s

      【规则/词典生成的方案骨架（JSON，可能为空数组）】
      %s

      严格返回 JSON，不要 markdown 代码块，不要任何解释文字：
      {"intent":"一句话复述用户需求","semanticQuery":"给向量检索用的自然语言描述","mood":"","softKeywords":[],"groups":[{"name":"分组名","rationale":"分组理由","anchors":["必须同时出现的主体词"],"keywords":["短关键词"],"tags":["图库标签"]}]}

      规则：
      1. 方案骨架非空时，必须保持骨架的分组数量、顺序和名称；只补充/修正每组的 keywords、tags 和 anchors，不要新增分组。若骨架中的某个方向在【真实素材样本】里找不到依据，把该组 tags 留空、keywords 只保留用户原话中的词，不要编造场景细节。
      2. 方案骨架为空时，最多按“期望分组数”生成分组，组间可以有一定视觉差异。但每个分组必须在【真实素材样本】里至少有一张支撑图片：该图片的标签、场景、主题或描述与分组方向一致。找不到支撑图片就删除该分组；真实素材不足时可以少于期望分组数；完全没有匹配时 groups 返回空数组。
      3. semanticQuery 用一句自然语言描述用户想要的画面，用于向量/全文语义召回；可以包含完整句意，但不要放进 keywords，也不能引入素材样本里不存在的物体或场景。
      4. keywords 必须是短关键词（每个不超过 8 个字），例如“绿色”“篮子”“苹果”“绿色篮子”；不要把整句用户需求、带“里面有/装着/放着/一个/的”的句子塞进 keywords；每组不超过 6 个。keywords 只能来自用户需求或真实素材样本。
      5. keywords 必须是图里能拍到的具体名词、属性或名词短语，不能是“氛围感、高级感、温暖、秋天”等抽象词。
      6. tags 只能从上面的【当前图库可用词表】中选择原词，严禁自造；词表里没有对应标签时不要为了凑数生成这个方向。
      7. softKeywords 也只能来自用户需求或真实素材样本，放用户没提但相关的具象短词，最多 4 个。
      8. 分组名和分组理由只能描述真实素材样本中存在的画面，不得写样本里没有的场景、地点或物体。
      9. 硬性包含/排除条件由规则层负责，JSON 中不需要输出 mustInclude / mustExclude。
      10. 只返回 JSON，不要输出其他内容。
      """;

  private final ChatLanguageModel chatLanguageModel;

  public TagPlanAgent(@Qualifier("agentChatModel") ChatLanguageModel chatLanguageModel) {
    this.chatLanguageModel = chatLanguageModel;
  }

  public TagPlanDraft plan(String query, QuerySpec spec, List<QueryGroup> baseline, TagVocabulary vocabulary) {
    String prompt = buildPrompt(query, spec, baseline, vocabulary);
    log.info("[文本标签方案] 调用模型开始 query={} baselineGroups={} vocabulary={} promptLength={}",
        StrUtil.maxLength(query, 200), baseline == null ? 0 : baseline.size(),
        vocabulary == null ? "null" : vocabulary.summary(), prompt.length());
    if (log.isDebugEnabled()) {
      log.debug("[文本标签方案] prompt={}", prompt);
    }
    String response = chatLanguageModel.chat(UserMessage.from(prompt)).aiMessage().text();
    if (StrUtil.isBlank(response)) {
      throw new BusinessException(ErrorCode.OPERATION_ERROR, "标签方案生成失败");
    }
    if (log.isDebugEnabled()) {
      log.debug("[文本标签方案] rawResponse={}", response);
    }
    TagPlanDraft draft = parse(response);
    log.info("[文本标签方案] 模型返回 responseLength={} intent={} semanticQuery={} mood={} groups={}",
        response.length(), StrUtil.maxLength(draft.intent(), 100),
        StrUtil.maxLength(draft.semanticQuery(), 200), draft.mood(),
        draft.groups() == null ? 0 : draft.groups().size());
    if (draft.groups() != null) {
      for (int i = 0; i < draft.groups().size(); i++) {
        TagPlanDraft.GroupDraft group = draft.groups().get(i);
        if (group == null) {
          continue;
        }
        log.info("[文本标签方案] 方向[{}] name={} keywords={} tags={} rationale={}",
            i + 1, group.name(), group.keywords(), group.tags(), group.rationale());
      }
    }
    return draft;
  }

  private String buildPrompt(String query, QuerySpec spec, List<QueryGroup> baseline, TagVocabulary vocabulary) {
    String baselineJson = JSONUtil.toJsonStr(buildBaselinePayload(baseline));
    String vocabularyText = vocabulary == null ? "（当前范围暂无可用标签词表）" : vocabulary.promptText();
    String samplesText = vocabulary == null || CollUtil.isEmpty(vocabulary.getSamples())
        ? "（当前范围没有真实素材样本）"
        : String.join("\n", vocabulary.getSamples());
    String taskText = StrUtil.blankToDefault(spec.task(), "SEARCH");
    String basePrompt = PROMPT.formatted(
        query,
        taskText,
        CollUtil.isEmpty(spec.mustInclude()) ? "（无）" : String.join("、", spec.mustInclude()),
        CollUtil.isEmpty(spec.mustExclude()) ? "（无）" : String.join("、", spec.mustExclude()),
        StrUtil.blankToDefault(spec.mood(), "（无）"),
        spec.specificity() == null ? "VAGUE" : spec.specificity().name(),
        spec.desiredGroupCount(),
        vocabularyText,
        samplesText,
        baselineJson);
    int jsonIndex = basePrompt.indexOf("严格返回 JSON");
    if (jsonIndex < 0) {
      return basePrompt + "\n" + ImageCurationSkill.PROMPT_RULES;
    }
    return basePrompt.substring(0, jsonIndex)
        + ImageCurationSkill.PROMPT_RULES
        + "\n"
        + basePrompt.substring(jsonIndex);
  }

  private List<Map<String, Object>> buildBaselinePayload(List<QueryGroup> baseline) {
    List<Map<String, Object>> payload = new ArrayList<>();
    if (CollUtil.isEmpty(baseline)) {
      return payload;
    }
    for (QueryGroup group : baseline) {
      if (group == null) {
        continue;
      }
      Map<String, Object> item = new LinkedHashMap<>();
      item.put("name", StrUtil.blankToDefault(group.getName(), ""));
      item.put("rationale", StrUtil.blankToDefault(group.getRationale(), ""));
      item.put("anchors", group.getAnchors() == null ? Collections.emptyList() : group.getAnchors());
      item.put("keywords", group.getKeywords() == null ? Collections.emptyList() : group.getKeywords());
      item.put("tags", group.getTags() == null ? Collections.emptyList() : group.getTags());
      payload.add(item);
    }
    return payload;
  }

  private TagPlanDraft parse(String content) {
    JSONObject json = JSONUtil.parseObj(extractJson(content));
    return new TagPlanDraft(
        StrUtil.trimToEmpty(json.getStr("intent")),
        StrUtil.trimToEmpty(json.getStr("semanticQuery")),
        StrUtil.trimToEmpty(json.getStr("mood")),
        readStringList(json, "softKeywords"),
        readGroups(json));
  }

  private List<TagPlanDraft.GroupDraft> readGroups(JSONObject json) {
    Object value = json.get("groups");
    if (!(value instanceof JSONArray array)) {
      return Collections.emptyList();
    }
    List<TagPlanDraft.GroupDraft> groups = new ArrayList<>();
    for (Object item : array) {
      if (!(item instanceof JSONObject groupJson)) {
        continue;
      }
      String name = StrUtil.trimToEmpty(groupJson.getStr("name"));
      String rationale = StrUtil.trimToEmpty(groupJson.getStr("rationale"));
      if (ImageCurationSkill.isUnsupportedRationale(rationale)) {
        log.info("[文本标签方案] 丢弃无真实素材支撑的占位分组 name={} rationale={}",
            name, StrUtil.maxLength(rationale, 80));
        continue;
      }
      groups.add(new TagPlanDraft.GroupDraft(
          name,
          rationale,
          readStringList(groupJson, "keywords"),
          readStringList(groupJson, "tags"),
          readStringList(groupJson, "anchors")));
    }
    return groups;
  }

  private List<String> readStringList(JSONObject json, String key) {
    Object value = json.get(key);
    if (value == null) {
      return Collections.emptyList();
    }
    List<String> result = new ArrayList<>();
    if (value instanceof JSONArray array) {
      for (Object item : array) {
        if (item != null) {
          result.add(String.valueOf(item));
        }
      }
    } else if (value instanceof List<?> list) {
      for (Object item : list) {
        if (item != null) {
          result.add(String.valueOf(item));
        }
      }
    }
    return result;
  }

  private String extractJson(String content) {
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
      throw new BusinessException(ErrorCode.OPERATION_ERROR, "标签方案不是合法 JSON");
    }
    return text.substring(start, end + 1);
  }
}
