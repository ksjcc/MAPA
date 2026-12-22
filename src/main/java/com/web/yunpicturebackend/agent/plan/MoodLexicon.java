package com.web.yunpicturebackend.agent.plan;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import com.web.yunpicturebackend.agent.jev.IntentTaxonomy.MoodFamily;

/**
 * 规则层的氛围词典。
 * <p>
 * 只在 Jev 不可用或需要交叉验证时使用：通过受控词表把「秋天/治愈/极简…」映射到氛围族，
 * 让方案骨架不依赖模型也能稳定生成。
 */
public final class MoodLexicon {

  private static final Map<MoodFamily, List<String>> MOOD_WORDS = buildWords();

  private static final Set<String> MOOD_WORD_SET = buildWordSet();

  private static final List<String> ABSTRACT_SUFFIXES = List.of(
      "氛围", "风格", "感觉", "气息", "调调", "质感", "氛围感", "高级感");

  private MoodLexicon() {
  }

  public static MoodDetection detect(String query) {
    String normalized = PlanTextUtils.normalize(query);
    MoodFamily bestFamily = MoodFamily.OTHER;
    String bestWord = null;
    int bestScore = 0;
    for (Map.Entry<MoodFamily, List<String>> entry : MOOD_WORDS.entrySet()) {
      int score = 0;
      String matched = null;
      for (String word : entry.getValue()) {
        if (normalized.contains(PlanTextUtils.normalize(word))) {
          score++;
          if (matched == null) {
            matched = word;
          }
        }
      }
      if (score > bestScore) {
        bestScore = score;
        bestFamily = entry.getKey();
        bestWord = matched;
      }
    }
    return new MoodDetection(bestFamily, bestWord);
  }

  public static boolean isMoodWord(String term) {
    return MOOD_WORD_SET.contains(PlanTextUtils.normalize(term));
  }

  /**
   * 判断一个词是不是「氛围/风格」类抽象词。这类词不应进入 mustInclude 硬约束，
   * 而应该交给氛围族和词典展开。
   */
  public static boolean isAbstractMoodTerm(String term) {
    String normalized = PlanTextUtils.normalize(term);
    if (normalized.isEmpty()) {
      return false;
    }
    if (MOOD_WORD_SET.contains(normalized)) {
      return true;
    }
    if (normalized.endsWith("感")) {
      return true;
    }
    for (String suffix : ABSTRACT_SUFFIXES) {
      if (normalized.contains(suffix)) {
        return true;
      }
    }
    for (String word : MOOD_WORD_SET) {
      if (!normalized.startsWith(word) || normalized.length() <= word.length()) {
        continue;
      }
      String suffix = normalized.substring(word.length());
      if (List.of("风", "感", "调", "氛围", "风格", "气息", "调调").contains(suffix)) {
        return true;
      }
    }
    return false;
  }

  public static List<String> words(MoodFamily family) {
    return MOOD_WORDS.getOrDefault(family, Collections.emptyList());
  }

  private static Map<MoodFamily, List<String>> buildWords() {
    Map<MoodFamily, List<String>> words = new LinkedHashMap<>();
    words.put(MoodFamily.AUTUMN, List.of(
        "秋天", "秋日", "秋季", "金秋", "深秋", "初秋", "秋意", "丰收", "萧瑟"));
    words.put(MoodFamily.WARM, List.of(
        "温暖", "治愈", "温馨", "暖色", "暖阳", "阳光", "午后", "居家", "柔和", "安全感", "暖调", "舒适"));
    words.put(MoodFamily.COLD, List.of(
        "冷峻", "冷色", "冷调", "冷蓝", "疏离", "高级", "克制", "冰霜", "冷艳", "冷静"));
    words.put(MoodFamily.MINIMAL, List.of(
        "极简", "留白", "简洁", "简约", "干净", "性冷淡", "几何", "简单"));
    words.put(MoodFamily.NOSTALGIC, List.of(
        "复古", "怀旧", "年代感", "胶片", "老照片", "港风", "文艺", "旧物"));
    words.put(MoodFamily.ENERGETIC, List.of(
        "活力", "热烈", "动感", "运动", "派对", "青春", "高饱和", "撞色", "狂欢", "热闹"));
    words.put(MoodFamily.NATURE, List.of(
        "自然", "清新", "山野", "森林", "山川", "海浪", "花草", "田园", "户外", "云雾", "森系"));
    words.put(MoodFamily.URBAN, List.of(
        "都市", "城市", "通勤", "街头", "写字楼", "地铁", "商圈", "现代", "霓虹"));
    return Collections.unmodifiableMap(words);
  }

  private static Set<String> buildWordSet() {
    Set<String> set = new LinkedHashSet<>();
    for (List<String> words : MOOD_WORDS.values()) {
      for (String word : words) {
        set.add(PlanTextUtils.normalize(word));
      }
    }
    return Collections.unmodifiableSet(set);
  }

  public record MoodDetection(MoodFamily family, String matchedWord) {
  }
}
