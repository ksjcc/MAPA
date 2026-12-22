package com.web.yunpicturebackend.agent.plan;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import cn.hutool.core.util.StrUtil;

/**
 * 当前检索范围（空间/目录/公开图库）内真实存在的标签词表。
 * <p>
 * 文本大模型生成的 tags 必须落在这张词表里，标签初筛才有意义；
 * 匹配不上的概念会退回 keywords，走向量/全文召回，不会导致整组失效。
 */
public class TagVocabulary {

  private static final int PROMPT_TAG_LIMIT = 80;

  private static final int PROMPT_OTHER_LIMIT = 20;

  private final List<String> tags;

  private final List<String> scenes;

  private final List<String> themes;

  private final List<String> categories;

  /**
   * 当前范围内真实图片的摘要（只含真实存在的素材，用来约束大模型不要编造方向）。
   */
  private final List<String> samples;

  private final Map<String, String> normalizedLookup;

  public TagVocabulary(List<String> tags, List<String> scenes, List<String> themes, List<String> categories) {
    this(tags, scenes, themes, categories, Collections.emptyList());
  }

  public TagVocabulary(List<String> tags, List<String> scenes, List<String> themes,
      List<String> categories, List<String> samples) {
    this.tags = tags == null ? Collections.emptyList() : tags;
    this.scenes = scenes == null ? Collections.emptyList() : scenes;
    this.themes = themes == null ? Collections.emptyList() : themes;
    this.categories = categories == null ? Collections.emptyList() : categories;
    this.samples = samples == null ? Collections.emptyList() : samples;
    this.normalizedLookup = buildLookup();
  }

  public List<String> getTags() {
    return tags;
  }

  public List<String> getSamples() {
    return samples;
  }

  public boolean isEmpty() {
    return tags.isEmpty() && scenes.isEmpty() && themes.isEmpty() && categories.isEmpty()
        && samples.isEmpty();
  }

  public String summary() {
    return "tags=" + tags.size() + ", scenes=" + scenes.size()
        + ", themes=" + themes.size() + ", categories=" + categories.size()
        + ", samples=" + samples.size();
  }

  /**
   * 把模型给出的标签映射回词表里的原词；精确匹配优先，其次唯一子串匹配。
   */
  public String resolve(String candidate) {
    String normalized = PlanTextUtils.normalize(candidate);
    if (normalized.isEmpty()) {
      return null;
    }
    String exact = normalizedLookup.get(normalized);
    if (exact != null) {
      return exact;
    }
    Set<String> fuzzy = new LinkedHashSet<>();
    for (Map.Entry<String, String> entry : normalizedLookup.entrySet()) {
      String key = entry.getKey();
      if (key.contains(normalized) || normalized.contains(key)) {
        fuzzy.add(entry.getValue());
      }
    }
    return fuzzy.size() == 1 ? fuzzy.iterator().next() : null;
  }

  /**
   * 给文本大模型的词表文本，控制长度避免 prompt 过长。
   */
  public String promptText() {
    if (isEmpty()) {
      return "（当前范围暂无可用标签词表）";
    }
    StringBuilder text = new StringBuilder();
    text.append("标签：").append(joinLimited(tags, PROMPT_TAG_LIMIT)).append('\n');
    text.append("场景：").append(joinLimited(scenes, PROMPT_OTHER_LIMIT)).append('\n');
    text.append("主题：").append(joinLimited(themes, PROMPT_OTHER_LIMIT)).append('\n');
    text.append("分类：").append(joinLimited(categories, PROMPT_OTHER_LIMIT));
    return text.toString();
  }

  private String joinLimited(List<String> values, int limit) {
    if (values.isEmpty()) {
      return "（无）";
    }
    return String.join("、", values.subList(0, Math.min(limit, values.size())));
  }

  private Map<String, String> buildLookup() {
    Map<String, String> lookup = new LinkedHashMap<>();
    for (List<String> values : List.of(tags, scenes, themes, categories)) {
      for (String value : values) {
        if (StrUtil.isBlank(value)) {
          continue;
        }
        lookup.putIfAbsent(PlanTextUtils.normalize(value), value.trim());
      }
    }
    return Collections.unmodifiableMap(lookup);
  }

  public static TagVocabulary empty() {
    return new TagVocabulary(Collections.emptyList(), Collections.emptyList(),
        Collections.emptyList(), Collections.emptyList());
  }
}
