package com.web.yunpicturebackend.Service.impl;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Objects;

import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.context.annotation.Lazy;
import org.springframework.stereotype.Service;

import com.web.yunpicturebackend.Service.PictureAnalysisService;
import com.web.yunpicturebackend.agent.coordinator.CoordinatorAgent;
import com.web.yunpicturebackend.agent.dto.AnalysisResult;
import com.web.yunpicturebackend.exception.BusinessException;
import com.web.yunpicturebackend.exception.ErrorCode;
import com.web.yunpicturebackend.model.entity.Picture;

import cn.hutool.core.util.StrUtil;
import cn.hutool.json.JSONArray;
import cn.hutool.json.JSONObject;
import cn.hutool.json.JSONUtil;
import dev.langchain4j.data.message.ImageContent;
import dev.langchain4j.data.message.TextContent;
import dev.langchain4j.data.message.UserMessage;
import dev.langchain4j.model.chat.ChatLanguageModel;
import dev.langchain4j.model.chat.response.ChatResponse;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

@Service
@Slf4j
public class PictureAnalysisSerivceImpl implements PictureAnalysisService {
  private static final String ANALYSIS_PROMPT = """
      请分析这张图片，并严格返回 JSON 对象，不要输出 Markdown，不要补充解释。
      JSON 字段要求：
      {
        "description": "对图片内容的一句话描述",
        "tags": ["标签1", "标签2", "标签3"],
        "scene": "场景",
        "theme": "主题",
        "colors": ["主色1", "主色2", "主色3"],
        "ocrText": "图片中识别出的文字"
      }
      要求：
      1. description 简洁准确
      2. tags 和 colors 返回数组
      3. ocrText 返回图片中的主要文字，没有则返回空字符串
      4. 如果无法判断，返回空字符串或空数组
      """;

  private static final String ANALYSIS_AGENT_PROMPT = """
      请分析这张图片：%s

      要求：
      1. 必须调用图片分析工具，不要直接臆测结果
      2. 只返回 JSON 对象，不要输出 Markdown，不要补充解释
      3. JSON 字段必须包含 description、tags、scene、theme、colors、ocrText
      """;

  private final CoordinatorAgent coordinatorAgent;
  private final ChatLanguageModel visionChatLanguageModel;
  private final com.web.yunpicturebackend.Service.PictureService pictureService;

  public PictureAnalysisSerivceImpl(
      @Lazy CoordinatorAgent coordinatorAgent,
      @Qualifier("visionChatModel") ChatLanguageModel visionChatLanguageModel,
      @Lazy com.web.yunpicturebackend.Service.PictureService pictureService) {
    this.coordinatorAgent = coordinatorAgent;
    this.visionChatLanguageModel = visionChatLanguageModel;
    this.pictureService = pictureService;
  }

  @Override
  public AnalysisResult analysis(String imageUrl) {
    if (StrUtil.isBlank(imageUrl)) {
      throw new BusinessException(ErrorCode.PARAMS_ERROR, "图片地址不能为空");
    }
    try {
      String content = coordinatorAgent.chat(ANALYSIS_AGENT_PROMPT.formatted(imageUrl));
      return buildAnalysisResult(content);
    } catch (BusinessException e) {
      throw e;
    } catch (Exception e) {
      log.error("图片分析失败，imageUrl={}", imageUrl, e);
      throw new BusinessException(ErrorCode.OPERATION_ERROR, "图片分析失败");
    }
  }

  public AnalysisResult analyzePictureDirect(String imageUrl) {
    if (StrUtil.isBlank(imageUrl)) {
      throw new BusinessException(ErrorCode.PARAMS_ERROR, "图片地址不能为空");
    }
    try {
      ChatResponse response = visionChatLanguageModel.chat(
          UserMessage.from(List.of(
              TextContent.from(ANALYSIS_PROMPT),
              ImageContent.from(imageUrl))));
      return buildAnalysisResult(response.aiMessage().text());
    } catch (BusinessException e) {
      throw e;
    } catch (Exception e) {
      log.error("图片底层分析失败，imageUrl={}", imageUrl, e);
      throw new BusinessException(ErrorCode.OPERATION_ERROR, "图片分析失败");
    }
  }

  @Override
  public void analyzeAndSave(Long pictureId) {
    analyzeAndSave(pictureId, false);
  }

  @Override
  public void analyzeAndSave(Long pictureId, boolean overwriteText) {
    if (pictureId == null || pictureId <= 0) {
      return;
    }
    Picture picture = pictureService.getById(pictureId);
    if (picture == null || StrUtil.isBlank(picture.getUrl())) {
      return;
    }
    String analyzedUrl = picture.getUrl();
    AnalysisResult result = analyzePictureDirect(analyzedUrl);
    // 识别耗时较长，期间图片可能又被裁剪/替换；只有 URL 仍一致时才回写，避免旧结果覆盖新图
    Picture latest = pictureService.getById(pictureId);
    if (latest == null || !Objects.equals(analyzedUrl, latest.getUrl())) {
      log.info("图片在识别期间已被替换，丢弃过期识别结果 pictureId={}", pictureId);
      return;
    }
    Picture update = new Picture();
    update.setId(pictureId);
    update.setAiDescription(StrUtil.sub(StrUtil.blankToDefault(result.getDescription(), ""), 0, 1024));
    update.setAiScene(StrUtil.sub(StrUtil.blankToDefault(result.getScene(), ""), 0, 255));
    update.setAiTheme(StrUtil.sub(StrUtil.blankToDefault(result.getTheme(), ""), 0, 255));
    update.setAiTags(buildJsonArray(result.getTags(), 1024));
    update.setAiColors(buildJsonArray(result.getColors(), 512));
    update.setAiOcrText(StrUtil.sub(StrUtil.blankToDefault(result.getOcrText(), ""), 0, 2048));
    if (overwriteText) {
      // 图片内容已变化（裁剪/扩图/替换），用新的识别结果重写简介和标签
      if (StrUtil.isNotBlank(result.getDescription())) {
        update.setIntroduction(StrUtil.sub(result.getDescription(), 0, 512));
      }
      if (hasNonBlankTag(result.getTags())) {
        update.setTags(buildJsonArray(result.getTags(), 512));
      }
    } else {
      // 自动回填简介和标签：仅在用户尚未填写时写入，避免覆盖用户手工编辑的内容
      if (StrUtil.isBlank(latest.getIntroduction()) && StrUtil.isNotBlank(result.getDescription())) {
        update.setIntroduction(StrUtil.sub(result.getDescription(), 0, 512));
      }
      if (isEmptyTags(latest.getTags()) && hasNonBlankTag(result.getTags())) {
        update.setTags(buildJsonArray(result.getTags(), 512));
      }
    }
    pictureService.updateById(update);
  }

  private boolean isEmptyTags(String tags) {
    if (StrUtil.isBlank(tags)) {
      return true;
    }
    try {
      return JSONUtil.parseArray(tags).isEmpty();
    } catch (Exception e) {
      return false;
    }
  }

  private boolean hasNonBlankTag(List<String> tags) {
    return tags != null && tags.stream().anyMatch(StrUtil::isNotBlank);
  }

  /**
   * 生成不超过指定长度的 JSON 数组字符串（tags 列为 varchar(512)，需要保证截断后仍是合法 JSON）
   */
  private String buildJsonArray(List<String> values, int maxLength) {
    if (values == null || values.isEmpty()) {
      return "[]";
    }
    List<String> cleaned = values.stream()
        .filter(StrUtil::isNotBlank)
        .map(value -> StrUtil.sub(value.trim(), 0, 64))
        .distinct()
        .collect(java.util.stream.Collectors.toList());
    if (cleaned.isEmpty()) {
      return "[]";
    }
    List<String> result = new ArrayList<>(cleaned);
    while (!result.isEmpty()) {
      String json = JSONUtil.toJsonStr(result);
      if (json.length() <= maxLength) {
        return json;
      }
      result.remove(result.size() - 1);
    }
    return "[]";
  }

  private AnalysisResult buildAnalysisResult(String content) {
    String jsonText = extractJson(content);
    JSONObject jsonObject = JSONUtil.parseObj(jsonText);
    return AnalysisResult.builder()
        .description(jsonObject.getStr("description", ""))
        .tags(toStringList(jsonObject.get("tags")))
        .scene(jsonObject.getStr("scene", ""))
        .theme(jsonObject.getStr("theme", ""))
        .colors(toStringList(jsonObject.get("colors")))
        .ocrText(jsonObject.getStr("ocrText", ""))
        .build();
  }

  private String extractJson(String content) {
    if (StrUtil.isBlank(content)) {
      throw new BusinessException(ErrorCode.OPERATION_ERROR, "AI 未返回分析结果");
    }
    String trimmedContent = content.trim();
    int start = trimmedContent.indexOf('{');
    int end = trimmedContent.lastIndexOf('}');
    if (start < 0 || end <= start) {
      throw new BusinessException(ErrorCode.OPERATION_ERROR, "AI 返回结果格式错误");
    }
    return trimmedContent.substring(start, end + 1);
  }

  private List<String> toStringList(Object value) {
    if (value == null) {
      return Collections.emptyList();
    }
    if (value instanceof JSONArray jsonArray) {
      return jsonArray.toList(String.class);
    }
    if (value instanceof List<?> list) {
      return list.stream()
          .map(String::valueOf)
          .toList();
    }
    String text = String.valueOf(value);
    if (StrUtil.isBlank(text)) {
      return Collections.emptyList();
    }
    return StrUtil.splitTrim(text, ',');
  }
}
