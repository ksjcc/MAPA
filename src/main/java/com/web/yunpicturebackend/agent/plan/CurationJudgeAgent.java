package com.web.yunpicturebackend.agent.plan;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.stereotype.Component;

import com.web.yunpicturebackend.model.dto.plan.QueryGroup;
import com.web.yunpicturebackend.model.dto.plan.SearchIntent;

import cn.hutool.core.util.StrUtil;
import cn.hutool.json.JSONArray;
import cn.hutool.json.JSONObject;
import cn.hutool.json.JSONUtil;
import dev.langchain4j.data.message.UserMessage;
import dev.langchain4j.model.chat.ChatLanguageModel;
import lombok.extern.slf4j.Slf4j;

/**
 * 图片审美策展 Agent：让大模型基于 Theme Brief 判断候选图片是否契合主题、审美是否达标、组内是否协调。
 * <p>
 * 模型只负责打分与建议，不负责决定图片是否存在；返回的 id 必须落在传入候选中，否则丢弃。
 * 模型不可用或返回非法 JSON 时返回空结果，调用方回退到原有规则排序。
 */
@Slf4j
@Component
public class CurationJudgeAgent {

  private static final int MAX_SCORE = 5;

  private final ChatLanguageModel chatLanguageModel;

  public CurationJudgeAgent(@Qualifier("agentChatModel") ChatLanguageModel chatLanguageModel) {
    this.chatLanguageModel = chatLanguageModel;
  }

  /**
   * 对一组候选图片做审美策展评审。
   *
   * @return 图片 id -> 评审结果；失败时返回空 map
   */
  public Map<Long, CurationVerdict> judge(SearchIntent intent, QueryGroup group,
      List<CurationCandidate> candidates) {
    if (candidates == null || candidates.isEmpty()) {
      return Collections.emptyMap();
    }
    try {
      String prompt = buildPrompt(intent, group, candidates);
      String response = chatLanguageModel
          .chat(UserMessage.from(prompt))
          .aiMessage()
          .text();
      Set<Long> validIds = new LinkedHashSet<>();
      for (CurationCandidate candidate : candidates) {
        if (candidate.id() != null) {
          validIds.add(candidate.id());
        }
      }
      Map<Long, CurationVerdict> verdicts = parseJudgements(response, validIds);
      long kept = verdicts.values().stream().filter(CurationVerdict::keep).count();
      log.info("[审美策展] 评审完成 group={} candidates={} scored={} kept={}",
          group == null ? "" : group.getName(), candidates.size(), verdicts.size(), kept);
      return verdicts;
    } catch (Exception e) {
      log.warn("[审美策展] 评审失败，回退规则排序 group={} candidates={} error={}",
          group == null ? "" : group.getName(), candidates.size(), e.getMessage());
      return Collections.emptyMap();
    }
  }

  String buildPrompt(SearchIntent intent, QueryGroup group, List<CurationCandidate> candidates) {
    CurationBrief brief = intent == null || intent.getCuration() == null
        ? CurationBrief.empty()
        : intent.getCuration();
    List<Map<String, Object>> payload = new ArrayList<>();
    for (CurationCandidate candidate : candidates) {
      Map<String, Object> item = new LinkedHashMap<>();
      item.put("id", candidate.id());
      item.put("name", candidate.name());
      item.put("description", candidate.description());
      item.put("tags", candidate.tags());
      item.put("aiTags", candidate.aiTags());
      item.put("aiColors", candidate.aiColors());
      item.put("aiTheme", candidate.aiTheme());
      item.put("aiScene", candidate.aiScene());
      item.put("picColor", candidate.picColor());
      item.put("matchReason", candidate.matchReason());
      payload.add(item);
    }
    return """
        你是云图库的资深视觉艺术指导与图片策展 Agent。
        %s

        【用户原始需求】
        %s

        【主题 Brief】
        theme=%s
        intent=%s
        mood=%s
        visualStyles=%s
        positiveCues=%s
        negativeCues=%s
        usage=%s
        explicitMustInclude=%s
        explicitMustExclude=%s

        【当前分组】
        name=%s
        rationale=%s
        keywords=%s
        tags=%s

        【候选图片（只允许评审这些 id，不得编造）】
        %s

        请严格返回 JSON，不要 markdown 代码块，不要解释文字：
        {"scores":[{"id":123,"themeFit":4,"aesthetic":4,"groupFit":4,"keep":true,"reason":"一句简短理由"}]}
        """.formatted(
        ImageCurationSkill.JUDGE_PROMPT_RULES,
        StrUtil.blankToDefault(intent == null ? null : intent.getRawQuery(), ""),
        brief.theme(),
        brief.intent(),
        brief.mood(),
        brief.visualStyles(),
        brief.positiveCues(),
        brief.negativeCues(),
        brief.usage(),
        intent == null ? List.of() : intent.getMustInclude(),
        intent == null ? List.of() : intent.getMustExclude(),
        group == null ? "" : StrUtil.blankToDefault(group.getName(), ""),
        group == null ? "" : StrUtil.blankToDefault(group.getRationale(), ""),
        group == null ? List.of() : group.getKeywords(),
        group == null ? List.of() : group.getTags(),
        JSONUtil.toJsonStr(payload));
  }

  /**
   * 解析评审 JSON。只接受 validIds 里的候选 id，防止模型编造图片。
   */
  public static Map<Long, CurationVerdict> parseJudgements(String response, Set<Long> validIds) {
    if (StrUtil.isBlank(response)) {
      return Collections.emptyMap();
    }
    Map<Long, CurationVerdict> result = new LinkedHashMap<>();
    try {
      JSONObject json = PlanJsonUtils.parseObject(extractJson(response));
      Object value = json.get("scores");
      if (!(value instanceof JSONArray array)) {
        return result;
      }
      Set<Long> allowed = validIds == null ? null : validIds;
      for (Object item : array) {
        if (!(item instanceof JSONObject scoreJson)) {
          continue;
        }
        Long id = scoreJson.getLong("id");
        if (id == null || (allowed != null && !allowed.isEmpty() && !allowed.contains(id))) {
          continue;
        }
        int themeFit = clamp(scoreJson.getInt("themeFit", 0));
        int aesthetic = clamp(scoreJson.getInt("aesthetic", 0));
        int groupFit = clamp(scoreJson.getInt("groupFit", 0));
        boolean keep = scoreJson.getBool("keep", themeFit >= 2);
        String reason = StrUtil.trimToEmpty(scoreJson.getStr("reason"));
        result.put(id, new CurationVerdict(themeFit, aesthetic, groupFit, keep, reason));
      }
    } catch (Exception e) {
      log.warn("[审美策展] 解析评审结果失败 error={}", e.getMessage());
    }
    return result;
  }

  private static int clamp(int value) {
    return Math.max(0, Math.min(MAX_SCORE, value));
  }

  private static String extractJson(String content) {
    String text = content == null ? "" : content.trim();
    if (text.startsWith("```")) {
      int newline = text.indexOf('\n');
      if (newline >= 0) {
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
      return text;
    }
    return text.substring(start, end + 1);
  }

  public record CurationVerdict(
      int themeFit,
      int aesthetic,
      int groupFit,
      boolean keep,
      String reason) implements java.io.Serializable {

    private static final long serialVersionUID = 1L;
  }
}
