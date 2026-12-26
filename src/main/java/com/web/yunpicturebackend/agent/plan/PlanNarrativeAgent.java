package com.web.yunpicturebackend.agent.plan;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.stereotype.Component;

import com.web.yunpicturebackend.model.dto.plan.SearchIntent;
import com.web.yunpicturebackend.model.vo.PictureVO;
import com.web.yunpicturebackend.model.vo.assistant.AssistantPlanGroup;

import cn.hutool.core.collection.CollUtil;
import cn.hutool.core.util.StrUtil;
import cn.hutool.json.JSONArray;
import cn.hutool.json.JSONObject;
import cn.hutool.json.JSONUtil;
import dev.langchain4j.data.message.UserMessage;
import dev.langchain4j.model.chat.ChatLanguageModel;
import lombok.extern.slf4j.Slf4j;

/**
 * 配图方案作品化文案 Agent。
 * <p>
 * 在每组图片选定之后，为这一组配图拟定一个作品标题，并写一段艺术作品简介式的叙述：
 * 从主题意象、具体画面细节、色彩光线与组内关系展开，而不是复述检索标签或选图理由。
 * 模型不可用或返回非法 JSON 时退回到分组名 + 选图理由，不阻断配图主链路。
 */
@Slf4j
@Component
public class PlanNarrativeAgent {

  private static final int PROMPT_PICTURE_DESCRIPTION_LIMIT = 160;

  private static final int MAX_TITLE_LENGTH = 40;

  private static final int MAX_NARRATIVE_LENGTH = 600;

  private final ChatLanguageModel chatLanguageModel;

  public PlanNarrativeAgent(@Qualifier("agentChatModel") ChatLanguageModel chatLanguageModel) {
    this.chatLanguageModel = chatLanguageModel;
  }

  /**
   * 为已选图的方案分组补全 title / narrative。
   * 失败的组会使用兜底文案，保证前端始终有标题和叙述可展示。
   */
  public void enrich(SearchIntent intent, List<AssistantPlanGroup> groups) {
    if (CollUtil.isEmpty(groups)) {
      return;
    }
    List<AssistantPlanGroup> targets = new ArrayList<>();
    for (AssistantPlanGroup group : groups) {
      if (group != null && CollUtil.isNotEmpty(group.getPictures())) {
        targets.add(group);
      }
    }
    if (targets.isEmpty()) {
      return;
    }
    try {
      String prompt = buildPrompt(intent, targets);
      log.info("[作品文案] 开始生成 groups={} promptLength={}", targets.size(), prompt.length());
      String response = chatLanguageModel.chat(UserMessage.from(prompt)).aiMessage().text();
      Map<Integer, Narrative> narratives = parseNarratives(response, targets.size());
      for (int i = 0; i < targets.size(); i++) {
        Narrative narrative = narratives.get(i + 1);
        if (narrative == null) {
          continue;
        }
        AssistantPlanGroup group = targets.get(i);
        if (StrUtil.isNotBlank(narrative.title())) {
          group.setTitle(cleanTitle(narrative.title()));
        }
        if (StrUtil.isNotBlank(narrative.narrative())) {
          group.setNarrative(truncate(narrative.narrative().trim(), MAX_NARRATIVE_LENGTH));
        }
      }
      log.info("[作品文案] 生成完成 groups={} parsed={}", targets.size(), narratives.size());
    } catch (Exception e) {
      log.warn("[作品文案] 生成失败，使用兜底文案 groups={} error={}", targets.size(), e.getMessage());
    }
    for (AssistantPlanGroup group : targets) {
      applyFallback(group);
    }
  }

  public String buildPrompt(SearchIntent intent, List<AssistantPlanGroup> groups) {
    CurationBrief brief = intent == null || intent.getCuration() == null
        ? CurationBrief.empty()
        : intent.getCuration();
    List<Map<String, Object>> payload = new ArrayList<>();
    for (int i = 0; i < groups.size(); i++) {
      AssistantPlanGroup group = groups.get(i);
      Map<String, Object> item = new LinkedHashMap<>();
      item.put("index", i + 1);
      item.put("name", StrUtil.blankToDefault(group.getName(), ""));
      item.put("rationale", StrUtil.blankToDefault(group.getRationale(), ""));
      item.put("keywords", group.getKeywords());
      item.put("tags", group.getTags());
      List<Map<String, Object>> pictures = new ArrayList<>();
      if (group.getPictures() != null) {
        for (PictureVO picture : group.getPictures()) {
          if (picture == null) {
            continue;
          }
          Map<String, Object> pictureJson = new LinkedHashMap<>();
          pictureJson.put("name", StrUtil.blankToDefault(picture.getName(), ""));
          pictureJson.put("description", truncate(StrUtil.blankToDefault(
              StrUtil.trim(picture.getAiDescription()), StrUtil.trim(picture.getIntroduction())),
              PROMPT_PICTURE_DESCRIPTION_LIMIT));
          pictureJson.put("tags", picture.getTags());
          pictureJson.put("aiTags", picture.getAiTags());
          pictureJson.put("scene", StrUtil.blankToDefault(picture.getAiScene(), ""));
          pictureJson.put("theme", StrUtil.blankToDefault(picture.getAiTheme(), ""));
          pictureJson.put("colors", StrUtil.blankToDefault(picture.getAiColors(), ""));
          pictures.add(pictureJson);
        }
      }
      item.put("pictures", pictures);
      payload.add(item);
    }
    return """
        你是云图库的视觉策展人与艺术评论撰稿人。系统已经为每组配图选定了真实图片，请为每组撰写作品标题与艺术作品简介式的文字说明。

        【写作要求】
        1. title：6~18 字的中文作品标题，有画面感与主题气质，可带冒号或副标题；不要加书名号《》、引号或“标题：”前缀。
        2. narrative：120~220 字的连贯中文段落，2~4 句。像展览或画册里的作品简介：从这组画面的主题意象、代表作品中的具体细节（主体、场景、光线、色彩、氛围）、组内图片之间的联系与策展意图展开；克制、有画面感、可读，不要写成标签罗列或检索理由。
        3. 只能依据提供的真实选图信息与分组方向来写，不得编造图片里没有的物体、人物、地点、事件或情绪原因。
        4. 不要出现图片文件名、图片 id、URL、“素材X”、“AI 标签”、“检索”、“模型”、“分组”等技术与系统词汇；可以用“作品”“画面”“图景”“影像”等词。
        5. 每组只使用该组自己的选图信息，不得混用其他组的内容；不同组之间的标题与叙述要有区分度。
        6. 每组恰好返回一条，index 与输入一致，不能遗漏或编造。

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

        【分组与已选图片】
        %s

        请严格返回 JSON，不要 markdown 代码块，不要任何解释文字：
        {"items":[{"index":1,"title":"...","narrative":"..."}]}
        """.formatted(
        StrUtil.blankToDefault(intent == null ? null : intent.getRawQuery(), ""),
        brief.theme(),
        brief.intent(),
        brief.mood(),
        brief.visualStyles(),
        brief.positiveCues(),
        brief.negativeCues(),
        brief.usage(),
        JSONUtil.toJsonStr(payload));
  }

  /**
   * 解析生成结果：只接受 1~groupCount 范围内的 index，越界与缺字段的条目忽略。
   */
  public static Map<Integer, Narrative> parseNarratives(String response, int groupCount) {
    if (StrUtil.isBlank(response) || groupCount <= 0) {
      return Collections.emptyMap();
    }
    Map<Integer, Narrative> result = new LinkedHashMap<>();
    try {
      String json = extractJson(response);
      JSONArray items = null;
      if (json.startsWith("[")) {
        items = PlanJsonUtils.parseArray(json);
      } else {
        JSONObject object = PlanJsonUtils.parseObject(json);
        Object value = object.get("items");
        if (value == null) {
          value = object.get("groups");
        }
        if (value instanceof JSONArray array) {
          items = array;
        }
      }
      if (items == null) {
        return result;
      }
      for (Object item : items) {
        if (!(item instanceof JSONObject itemJson)) {
          continue;
        }
        Integer index = itemJson.getInt("index");
        if (index == null || index < 1 || index > groupCount) {
          continue;
        }
        String title = cleanTitle(itemJson.getStr("title"));
        String narrative = StrUtil.trimToEmpty(itemJson.getStr("narrative"));
        if (StrUtil.isBlank(title) && StrUtil.isBlank(narrative)) {
          continue;
        }
        result.put(index, new Narrative(title, narrative));
      }
    } catch (Exception e) {
      log.warn("[作品文案] 解析生成结果失败 error={}", e.getMessage());
    }
    return result;
  }

  static void applyFallback(AssistantPlanGroup group) {
    if (group == null) {
      return;
    }
    String name = StrUtil.blankToDefault(group.getName(), "配图方向");
    if (StrUtil.isBlank(group.getTitle())) {
      group.setTitle(name);
    }
    if (StrUtil.isBlank(group.getNarrative())) {
      String rationale = StrUtil.trim(group.getRationale());
      if (StrUtil.isNotBlank(rationale)) {
        group.setNarrative(rationale);
      } else {
        int count = group.getPictures() == null ? 0 : group.getPictures().size();
        group.setNarrative("本组围绕「" + name + "」精选 " + count + " 张作品，以统一的视觉气质串联画面中的细节与氛围。");
      }
    }
  }

  private static String cleanTitle(String raw) {
    String title = StrUtil.trimToEmpty(raw);
    title = title.replaceFirst("^(?:标题|作品标题|title)\\s*[:：]\\s*", "");
    title = title.replaceAll("^[《》\"'“”]+", "").replaceAll("[《》\"'“”]+$", "");
    return truncate(title.trim(), MAX_TITLE_LENGTH);
  }

  private static String truncate(String value, int maxLength) {
    if (value == null || maxLength <= 0 || value.length() <= maxLength) {
      return value;
    }
    return value.substring(0, maxLength);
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
    int objectStart = text.indexOf('{');
    int arrayStart = text.indexOf('[');
    int start;
    if (objectStart < 0) {
      start = arrayStart;
    } else if (arrayStart < 0) {
      start = objectStart;
    } else {
      start = Math.min(objectStart, arrayStart);
    }
    if (start < 0) {
      return text;
    }
    int objectEnd = text.lastIndexOf('}');
    int arrayEnd = text.lastIndexOf(']');
    int end = Math.max(objectEnd, arrayEnd);
    if (end <= start) {
      return text;
    }
    return text.substring(start, end + 1);
  }

  public record Narrative(String title, String narrative) implements java.io.Serializable {

    private static final long serialVersionUID = 1L;
  }
}
