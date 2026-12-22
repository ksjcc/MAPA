package com.web.yunpicturebackend.agent.plan;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

import cn.hutool.core.util.StrUtil;
import cn.hutool.json.JSONUtil;

/**
 * 配图方案链路里共用的文本/标签处理工具。
 */
public final class PlanTextUtils {

  private static final int MAX_TERM_LENGTH = 20;

  private PlanTextUtils() {
  }

  /**
   * 比较用的归一化：去首尾空白、转小写、去掉空白字符。
   */
  public static String normalize(String value) {
    if (value == null) {
      return "";
    }
    return value.trim().toLowerCase().replaceAll("\\s+", "");
  }

  /**
   * source 是否包含 term（双方归一化后）。用于硬约束校验。
   */
  public static boolean contains(String source, String term) {
    String normalizedTerm = normalize(term);
    return !normalizedTerm.isEmpty() && normalize(source).contains(normalizedTerm);
  }

  /**
   * value 是否包含 terms 中任意一项（用于排除词清洗）。
   */
  public static boolean containsAny(String value, List<String> terms) {
    String normalizedValue = normalize(value);
    if (normalizedValue.isEmpty() || terms == null) {
      return false;
    }
    for (String term : terms) {
      String normalizedTerm = normalize(term);
      if (!normalizedTerm.isEmpty() && normalizedValue.contains(normalizedTerm)) {
        return true;
      }
    }
    return false;
  }

  /**
   * 解析图片的 JSON 标签数组；兼容手动填写的逗号分隔文本。
   */
  public static List<String> parseTags(String raw) {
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
      for (String tag : raw.split("[,，]")) {
        addTag(result, tag);
      }
    }
    return new ArrayList<>(result);
  }

  private static void addTag(Set<String> target, String tag) {
    String cleaned = cleanTerm(tag);
    if (cleaned != null) {
      target.add(cleaned);
    }
  }

  public static String cleanTerm(String raw) {
    if (raw == null) {
      return null;
    }
    String text = raw.trim();
    if (text.isEmpty() || text.length() > MAX_TERM_LENGTH) {
      return null;
    }
    if (text.matches("^[\\p{Punct}\\s、，。！？；：]+$")) {
      return null;
    }
    return text;
  }

  /**
   * 硬约束词清洗：去掉「烟花元素」「人物的照片」这类描述后缀，只保留可匹配的实体词。
   */
  public static String cleanConstraintTerm(String raw) {
    String text = cleanTerm(raw);
    if (text == null) {
      return null;
    }
    text = text.replaceFirst("(?:的)?(?:元素|画面|场景|风格|氛围|感觉|照片|图片|素材)$", "").trim();
    return cleanTerm(text);
  }

  public static List<String> cleanTerms(List<String> source, int limit) {
    if (source == null) {
      return Collections.emptyList();
    }
    LinkedHashSet<String> result = new LinkedHashSet<>();
    Set<String> seen = new LinkedHashSet<>();
    for (String raw : source) {
      String cleaned = cleanTerm(raw);
      if (cleaned == null) {
        continue;
      }
      if (seen.add(normalize(cleaned))) {
        result.add(cleaned);
      }
      if (result.size() >= limit) {
        break;
      }
    }
    return new ArrayList<>(result);
  }

  public static String truncate(String value, int maxLength) {
    if (value == null) {
      return "";
    }
    String text = value.trim();
    if (maxLength <= 0 || text.length() <= maxLength) {
      return text;
    }
    return text.substring(0, maxLength) + "…";
  }

  /**
   * 判断一个词是否适合进入 SQL 关键词召回。
   * <p>
   * 整句自然语言只能走 semanticQuery 的向量/全文渠道，绝不能作为 SQL LIKE 的关键词。
   */
  public static boolean isUsableSqlKeyword(String term, String rawQuery) {
    String cleaned = cleanConstraintTerm(term);
    if (cleaned == null) {
      return false;
    }
    String normalized = normalize(cleaned);
    if (normalized.length() > 12) {
      return false;
    }
    for (String marker : List.of("里面有", "里面", "装着", "放着", "拿着", "穿着", "坐着", "站在", "躺在", "一个", "一些")) {
      if (normalized.contains(marker)) {
        return false;
      }
    }
    if (normalized.length() > 6) {
      for (String marker : List.of("的", "有", "是", "在", "把", "被", "和", "与", "及")) {
        if (normalized.contains(marker)) {
          return false;
        }
      }
    }
    String normalizedRaw = normalize(rawQuery);
    return normalizedRaw.isEmpty()
        || !normalized.equals(normalizedRaw)
        || normalized.length() <= 6;
  }

  /**
   * 模型常用「无 / none / null」表示空值，这里统一当空处理。
   */
  public static boolean isPlaceholder(String value) {
    if (StrUtil.isBlank(value)) {
      return true;
    }
    String normalized = normalize(value).replace("。", "").replace(".", "");
    return List.of("无", "none", "null", "n/a", "na", "没有", "无要求", "暂无").contains(normalized);
  }
}
