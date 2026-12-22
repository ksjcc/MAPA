package com.web.yunpicturebackend.agent.archive;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.stereotype.Component;

import com.web.yunpicturebackend.exception.BusinessException;
import com.web.yunpicturebackend.exception.ErrorCode;
import com.web.yunpicturebackend.model.entity.Picture;

import cn.hutool.core.collection.CollUtil;
import cn.hutool.core.util.StrUtil;
import cn.hutool.json.JSONArray;
import cn.hutool.json.JSONObject;
import cn.hutool.json.JSONUtil;
import dev.langchain4j.data.message.UserMessage;
import dev.langchain4j.model.chat.ChatLanguageModel;
import lombok.extern.slf4j.Slf4j;

/**
 * 依据图片现有标签生成「整理方案」。
 * <p>
 * 两步都交给 LLM，但输出都被代码校验：
 * <ol>
 *   <li>先把用户要求转成分类标准（维度 + 分类名）；用户明确给了分类名时必须原样使用，</li>
 *   <li>再让 LLM 依据每张图片的 tags / aiTags 归入其中一个分类。</li>
 * </ol>
 * 这里只生成方案，不改数据库；确认执行由上层在用户点击确认后完成。
 */
@Slf4j
@Component
public class ArchiveClassificationAgent {

  private static final int MAX_CATEGORIES = 12;

  private static final int MAX_TAG_VOCAB = 80;

  private static final int MAX_TAGS_PER_PICTURE = 20;

  private static final int BATCH_SIZE = 40;

  private static final String STRATEGY_PROMPT = """
      你是一名图片资产整理助手。用户希望对当前工作区里的图片进行分类整理。

      【用户要求】
      {requirement}

      【当前图片的标签词表（按出现次数从高到低）】
      {tagVocabulary}

      【当前图片已有的分类】
      {existingCategories}

      请确定本次整理采用的分类标准，严格返回 JSON（不要 markdown 代码块，不要任何解释）：
      {"categoryDimension":"分类维度，例如 颜色 / 主题 / 场景","categories":["分类名1","分类名2"]}

      规则：
      1. 如果用户在要求里明确列出了分类名，必须原样使用这些分类名，不得增删改。
      2. 如果用户只给了分类维度（如“按颜色分类”）或描述比较模糊，请结合上面的标签词表归纳 3~6 个互斥、尽量覆盖当前图片的分类名。
      3. 分类名要简短（2~8 个字），可以直接写入图片分类字段。
      4. 不要编造当前标签词表和用户要求里都没有依据的分类。
      """;

  private static final String CLASSIFY_PROMPT = """
      你是一名图片分类器。请按指定分类标准，仅根据每张图片现有的标签给图片分类。

      【分类维度】
      {dimension}

      【分类标准（只能从这些分类中选择）】
      {categories}

      【用户原始要求】
      {requirement}

      【图片列表（JSON）】
      {pictures}

      要求：
      1. 主要依据 tags 和 aiTags 判断每张图片属于哪个分类，不要臆测图片画面。
      2. 每张图片最多选择一个分类；如果标签信息不足或无法判断，targetCategory 返回空字符串。
      3. 只能使用分类标准里出现的分类名，不能新造分类名。
      4. 必须覆盖输入里的所有 pictureId。
      5. 严格返回 JSON（不要 markdown，不要解释）：
      {"assignments":[{"pictureId":123,"targetCategory":"分类名"},{"pictureId":456,"targetCategory":""}]}
      """;

  private final ChatLanguageModel chatLanguageModel;

  public ArchiveClassificationAgent(
      @Qualifier("agentChatModel") ChatLanguageModel chatLanguageModel) {
    this.chatLanguageModel = chatLanguageModel;
  }

  /**
   * 生成整理方案草稿（不修改任何数据）。
   */
  public ArchiveProposalDraft propose(String requirement, List<Picture> pictures) {
    if (StrUtil.isBlank(requirement)) {
      throw new BusinessException(ErrorCode.PARAMS_ERROR, "整理要求不能为空");
    }
    if (CollUtil.isEmpty(pictures)) {
      throw new BusinessException(ErrorCode.OPERATION_ERROR, "当前工作区还没有图片，先上传一些图片再整理吧");
    }

    List<String> vocabulary = collectTagVocabulary(pictures);
    List<String> existingCategories = pictures.stream()
        .map(Picture::getCategory)
        .filter(category -> StrUtil.isNotBlank(category))
        .map(String::trim)
        .distinct()
        .limit(20)
        .toList();

    Strategy strategy = planStrategy(requirement.trim(), vocabulary, existingCategories);
    Map<Long, String> assignments = classify(requirement.trim(), strategy, pictures);
    return new ArchiveProposalDraft(strategy.dimension(), strategy.categories(), assignments);
  }

  private Strategy planStrategy(String requirement, List<String> vocabulary, List<String> existingCategories) {
    String prompt = STRATEGY_PROMPT
        .replace("{requirement}", requirement)
        .replace("{tagVocabulary}", vocabulary.isEmpty() ? "（当前图片暂无标签）" : String.join("、", vocabulary))
        .replace("{existingCategories}", existingCategories.isEmpty() ? "（暂无）" : String.join("、", existingCategories));

    try {
      String content = chat(UserMessage.from(prompt));
      JSONObject json = JSONUtil.parseObj(extractJson(content));
      String dimension = StrUtil.blankToDefault(StrUtil.trim(json.getStr("categoryDimension")), "综合分类");
      List<String> categories = readCategories(json);
      if (categories.isEmpty() && CollUtil.isNotEmpty(existingCategories)) {
        categories = existingCategories;
      }
      if (categories.isEmpty()) {
        throw new BusinessException(ErrorCode.OPERATION_ERROR,
            "没有识别到分类标准，请告诉我要按什么标准分类，例如：按颜色分为暖色、冷色、中性色");
      }
      return new Strategy(dimension, categories);
    } catch (BusinessException e) {
      throw e;
    } catch (Exception e) {
      log.warn("整理分类标准解析失败，requirement={}", requirement, e);
      throw new BusinessException(ErrorCode.OPERATION_ERROR, "整理分类标准解析失败，请稍后重试");
    }
  }

  private Map<Long, String> classify(String requirement, Strategy strategy, List<Picture> pictures) {
    Map<Long, String> assignments = new LinkedHashMap<>();
    Set<String> allowed = new LinkedHashSet<>(strategy.categories());
    String categoriesJson = JSONUtil.toJsonStr(strategy.categories());

    int totalBatches = 0;
    int failedBatches = 0;
    for (int from = 0; from < pictures.size(); from += BATCH_SIZE) {
      totalBatches++;
      List<Picture> batch = pictures.subList(from, Math.min(from + BATCH_SIZE, pictures.size()));
      String picturesJson = JSONUtil.toJsonStr(buildPicturePayload(batch));
      String prompt = CLASSIFY_PROMPT
          .replace("{dimension}", StrUtil.blankToDefault(strategy.dimension(), "综合分类"))
          .replace("{categories}", categoriesJson)
          .replace("{requirement}", requirement)
          .replace("{pictures}", picturesJson);
      try {
        String content = chat(UserMessage.from(prompt));
        assignments.putAll(parseAssignments(content, allowed));
      } catch (Exception e) {
        failedBatches++;
        log.warn("归档分类批次失败 from={} size={}", from, batch.size(), e);
      }
    }

    if (totalBatches > 0 && failedBatches == totalBatches) {
      throw new BusinessException(ErrorCode.OPERATION_ERROR, "图片分类失败，请稍后重试");
    }
    return assignments;
  }

  private String chat(UserMessage message) {
    String response = chatLanguageModel.chat(message).aiMessage().text();
    if (StrUtil.isBlank(response)) {
      throw new BusinessException(ErrorCode.OPERATION_ERROR, "模型未返回分类结果");
    }
    return response;
  }

  private List<String> readCategories(JSONObject json) {
    JSONArray array = json.getJSONArray("categories");
    if (array == null) {
      return Collections.emptyList();
    }
    LinkedHashSet<String> result = new LinkedHashSet<>();
    for (Object item : array) {
      if (item == null) {
        continue;
      }
      String category = StrUtil.trim(String.valueOf(item));
      if (StrUtil.isBlank(category)) {
        continue;
      }
      result.add(category);
      if (result.size() >= MAX_CATEGORIES) {
        break;
      }
    }
    return new ArrayList<>(result);
  }

  private Map<Long, String> parseAssignments(String content, Set<String> allowed) {
    Map<Long, String> result = new LinkedHashMap<>();
    JSONObject json = JSONUtil.parseObj(extractJson(content));
    JSONArray array = json.getJSONArray("assignments");
    if (array == null) {
      return result;
    }
    for (Object item : array) {
      if (!(item instanceof JSONObject assignment)) {
        continue;
      }
      Long pictureId = assignment.getLong("pictureId");
      if (pictureId == null) {
        continue;
      }
      String target = StrUtil.trim(assignment.getStr("targetCategory"));
      if (StrUtil.isBlank(target) || !allowed.contains(target)) {
        continue;
      }
      result.put(pictureId, target);
    }
    return result;
  }

  private List<Map<String, Object>> buildPicturePayload(List<Picture> pictures) {
    List<Map<String, Object>> payload = new ArrayList<>();
    for (Picture picture : pictures) {
      Map<String, Object> item = new LinkedHashMap<>();
      item.put("pictureId", picture.getId());
      item.put("name", StrUtil.blankToDefault(picture.getName(), ""));
      item.put("tags", readTags(picture.getTags()));
      item.put("aiTags", readTags(picture.getAiTags()));
      item.put("currentCategory", StrUtil.blankToDefault(picture.getCategory(), ""));
      payload.add(item);
    }
    return payload;
  }

  /**
   * 汇总标签词表，按出现次数从高到低，供 LLM 归纳分类标准。
   */
  private List<String> collectTagVocabulary(List<Picture> pictures) {
    Map<String, Integer> counts = new LinkedHashMap<>();
    for (Picture picture : pictures) {
      for (String tag : readTags(picture.getTags())) {
        counts.merge(tag, 1, Integer::sum);
      }
      for (String tag : readTags(picture.getAiTags())) {
        counts.merge(tag, 1, Integer::sum);
      }
    }
    return counts.entrySet().stream()
        .sorted(Map.Entry.<String, Integer>comparingByValue(Comparator.reverseOrder()))
        .limit(MAX_TAG_VOCAB)
        .map(Map.Entry::getKey)
        .toList();
  }

  private List<String> readTags(String raw) {
    if (StrUtil.isBlank(raw)) {
      return Collections.emptyList();
    }
    LinkedHashSet<String> result = new LinkedHashSet<>();
    try {
      List<String> tags = JSONUtil.toList(raw, String.class);
      if (tags != null) {
        for (String tag : tags) {
          addTag(result, tag);
        }
      }
    } catch (Exception e) {
      // 兼容手动填写的逗号分隔标签
      for (String tag : Arrays.asList(raw.split("[,，]"))) {
        addTag(result, tag);
      }
    }
    return new ArrayList<>(result);
  }

  private void addTag(Set<String> result, String tag) {
    if (result.size() >= MAX_TAGS_PER_PICTURE) {
      return;
    }
    String cleaned = StrUtil.trim(tag);
    if (StrUtil.isNotBlank(cleaned)) {
      result.add(cleaned);
    }
  }

  private String extractJson(String content) {
    if (StrUtil.isBlank(content)) {
      throw new BusinessException(ErrorCode.OPERATION_ERROR, "模型未返回内容");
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
      throw new BusinessException(ErrorCode.OPERATION_ERROR, "模型返回内容不是合法 JSON");
    }
    return text.substring(start, end + 1);
  }

  private record Strategy(String dimension, List<String> categories) {
  }
}
