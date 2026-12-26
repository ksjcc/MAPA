package com.web.yunpicturebackend.agent.plan;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

import org.springframework.stereotype.Component;

import com.web.yunpicturebackend.agent.jev.IntentTaxonomy.MoodFamily;
import com.web.yunpicturebackend.agent.jev.IntentTaxonomy.Specificity;
import com.web.yunpicturebackend.model.dto.plan.QueryGroup;
import com.web.yunpicturebackend.model.dto.plan.SearchIntent;

import cn.hutool.core.collection.CollUtil;
import cn.hutool.core.util.StrUtil;
import lombok.extern.slf4j.Slf4j;

/**
 * 方案校验器：所有“必须成立”的规则都在这里由代码保证，而不是依赖 prompt。
 */
@Slf4j
@Component
public class PlanValidator {

  private static final int MAX_GROUPS = 4;

  private static final int MAX_KEYWORDS_PER_GROUP = 6;

  private static final int MAX_TAGS_PER_GROUP = 8;

  private static final int MAX_CONSTRAINTS = 6;

  private static final int MAX_SOFT_KEYWORDS = 6;

  private static final String FALLBACK_GROUP_NAME = "语义检索";

  public SearchIntent build(String rawQuery, QuerySpec spec, String task,
      List<QueryGroup> baseline, TagPlanDraft draft, TagVocabulary vocabulary, String planSource) {
    String query = StrUtil.trimToEmpty(rawQuery);

    // 硬约束只由规则层识别；文本大模型提取的内容全部作为软关键词，不再进入 mustInclude / mustExclude
    List<String> mustInclude = cleanConstraintTerms(spec.mustInclude(), MAX_CONSTRAINTS);
    List<String> mustExclude = cleanConstraintTerms(spec.mustExclude(), MAX_CONSTRAINTS);
    mustExclude = removeContainedTerms(mustExclude);
    final List<String> excludeTerms = mustExclude;
    mustInclude.removeIf(term -> PlanTextUtils.containsAny(term, excludeTerms));
    mustInclude = removeContainedTerms(mustInclude);

    String mood = StrUtil.trimToEmpty(spec.mood());
    if (StrUtil.isBlank(mood) && draft != null) {
      mood = StrUtil.trimToEmpty(draft.mood());
    }
    if (PlanTextUtils.isPlaceholder(mood)) {
      mood = "";
    }
    mood = PlanTextUtils.truncate(mood, 60);

    String semanticQuery = draft == null ? "" : StrUtil.trimToEmpty(draft.semanticQuery());
    if (PlanTextUtils.isPlaceholder(semanticQuery)) {
      semanticQuery = "";
    }
    semanticQuery = PlanTextUtils.truncate(semanticQuery, 200);
    if (StrUtil.isBlank(semanticQuery)) {
      semanticQuery = query;
    }

    List<String> softKeywords = PlanTextUtils.cleanTerms(
        draft == null ? null : draft.softKeywords(), MAX_SOFT_KEYWORDS);
    softKeywords.removeIf(term -> PlanTextUtils.containsAny(term, excludeTerms));

    boolean hasInclude = !mustInclude.isEmpty();
    // 具体度和组数只由规则/Jev 决定；文本模型给出的 mood 仅用于展示与标签补充，不能反过来改分组数量
    boolean hasMood = StrUtil.isNotBlank(spec.mood())
        || (spec.moodFamily() != null && spec.moodFamily() != MoodFamily.OTHER);
    Specificity specificity = hasInclude
        ? (hasMood ? Specificity.MIXED : Specificity.CONCRETE)
        : Specificity.VAGUE;
    int desiredGroupCount = specificity == Specificity.CONCRETE
        ? 1
        : specificity == Specificity.MIXED ? 2 : 3;

    List<QueryGroup> groups = new ArrayList<>();
    boolean baselineAvailable = CollUtil.isNotEmpty(baseline);
    if (baselineAvailable) {
      for (QueryGroup group : baseline) {
        if (group != null) {
          groups.add(copyGroup(group));
        }
      }
      mergeDraftIntoGroups(groups, draft, desiredGroupCount);
    } else if (draft != null && CollUtil.isNotEmpty(draft.groups())) {
      for (TagPlanDraft.GroupDraft groupDraft : draft.groups()) {
        if (groupDraft != null) {
          groups.add(toGroup(groupDraft));
        }
      }
    }

    if (groups.size() > desiredGroupCount) {
      groups = new ArrayList<>(groups.subList(0, desiredGroupCount));
    }
    if (groups.size() > MAX_GROUPS) {
      groups = new ArrayList<>(groups.subList(0, MAX_GROUPS));
    }

    boolean fallback = false;
    if (groups.isEmpty()) {
      groups.add(fallbackGroup());
      fallback = true;
    }

    List<QueryGroup> normalizedGroups = new ArrayList<>();
    for (int i = 0; i < groups.size(); i++) {
      normalizedGroups.add(normalizeGroup(groups.get(i), i + 1, query,
          mustInclude, mustExclude, vocabulary));
    }
    normalizedGroups = dedupeGroups(normalizedGroups);
    if (normalizedGroups.isEmpty()) {
      normalizedGroups.add(fallbackGroup());
      fallback = true;
    }
    // 大模型失败/只返回 semanticQuery 时，用规则拆词兜底，保证关键词召回不会为空
    fillFallbackKeywords(normalizedGroups, query, mustExclude);
    for (int i = 0; i < normalizedGroups.size(); i++) {
      normalizedGroups.get(i).setId(i + 1);
    }

    SearchIntent intent = new SearchIntent();
    intent.setRawQuery(query);
    String restatement = draft == null ? "" : StrUtil.trimToEmpty(draft.intent());
    if (StrUtil.isBlank(restatement)) {
      restatement = StrUtil.isNotBlank(mood) ? mood + "配图方案" : query;
    }
    intent.setIntent(restatement);
    intent.setMustInclude(mustInclude);
    intent.setMustExclude(mustExclude);
    intent.setMood(mood);
    intent.setSemanticQuery(semanticQuery);
    intent.setSoftKeywords(softKeywords);
    intent.setGroups(normalizedGroups);
    intent.setExpandLevel(expandLevel(normalizedGroups.size()));
    intent.setFallback(fallback);
    intent.setTask(task);
    intent.setTaskProbability(spec.taskProbability());
    CurationBrief curation = draft == null ? null : draft.curation();
    if (curation == null || curation.isEmpty()) {
      curation = ImageCurationSkill.fallbackBrief(query, spec, mustInclude, mustExclude, softKeywords);
    } else {
      curation = new CurationBrief(
          StrUtil.blankToDefault(curation.theme(), StrUtil.isNotBlank(mood) ? mood : query),
          StrUtil.blankToDefault(curation.intent(), restatement),
          StrUtil.blankToDefault(curation.mood(), mood),
          curation.visualStyles(),
          curation.positiveCues(),
          curation.negativeCues(),
          StrUtil.blankToDefault(curation.usage(), "通用配图"));
    }
    intent.setCuration(curation);
    intent.setPlanSource(fallback
        ? PlanSources.FALLBACK
        : StrUtil.blankToDefault(planSource, PlanSources.LLM_TAG_PLAN));
    log.info("[方案校验] 最终 mustInclude={} mustExclude={} mood={} theme={} semanticQuery={} specificity={} task={} planSource={} groups={} fallback={}",
        mustInclude, mustExclude, mood, curation.theme(), StrUtil.maxLength(semanticQuery, 200), specificity, task,
        intent.getPlanSource(), normalizedGroups.size(), fallback);
    for (int i = 0; i < normalizedGroups.size(); i++) {
      QueryGroup group = normalizedGroups.get(i);
      log.info("[方案校验] 方向[{}] name={} keywords={} tags={} rationale={}",
          i + 1, group.getName(), group.getKeywords(), group.getTags(), group.getRationale());
    }
    return intent;
  }

  private void mergeDraftIntoGroups(List<QueryGroup> groups, TagPlanDraft draft, int desiredGroupCount) {
    if (draft == null || CollUtil.isEmpty(draft.groups())) {
      return;
    }
    int overlap = Math.min(groups.size(), draft.groups().size());
    for (int i = 0; i < overlap; i++) {
      TagPlanDraft.GroupDraft groupDraft = draft.groups().get(i);
      if (groupDraft == null) {
        continue;
      }
      QueryGroup group = groups.get(i);
      if (group.getKeywords() == null) {
        group.setKeywords(new ArrayList<>());
      }
      if (group.getTags() == null) {
        group.setTags(new ArrayList<>());
      }
      if (groupDraft.keywords() != null) {
        group.getKeywords().addAll(groupDraft.keywords());
      }
      if (groupDraft.tags() != null) {
        group.getTags().addAll(groupDraft.tags());
      }
    }
    for (int i = groups.size(); i < Math.min(desiredGroupCount, draft.groups().size()); i++) {
      TagPlanDraft.GroupDraft groupDraft = draft.groups().get(i);
      if (groupDraft != null) {
        groups.add(toGroup(groupDraft));
      }
    }
  }

  private QueryGroup normalizeGroup(QueryGroup source, int index, String query,
      List<String> mustInclude, List<String> mustExclude, TagVocabulary vocabulary) {
    List<String> combined = new ArrayList<>(mustInclude);
    if (source.getKeywords() != null) {
      combined.addAll(source.getKeywords());
    }
    List<String> keywords = new ArrayList<>();
    for (String keyword : PlanTextUtils.cleanTerms(combined, 20)) {
      if (PlanTextUtils.isUsableSqlKeyword(keyword, query)) {
        keywords.add(keyword);
      }
      if (keywords.size() >= MAX_KEYWORDS_PER_GROUP) {
        break;
      }
    }
    keywords.removeIf(keyword -> PlanTextUtils.containsAny(keyword, mustExclude));

    LinkedHashSet<String> tags = new LinkedHashSet<>();
    if (source.getTags() != null) {
      for (String rawTag : source.getTags()) {
        String cleaned = PlanTextUtils.cleanTerm(rawTag);
        if (cleaned == null) {
          continue;
        }
        String resolved = vocabulary == null ? null : vocabulary.resolve(cleaned);
        if (resolved != null) {
          tags.add(resolved);
        } else if (!PlanTextUtils.containsAny(cleaned, mustExclude)
            && PlanTextUtils.isUsableSqlKeyword(cleaned, query)
            && keywords.size() < MAX_KEYWORDS_PER_GROUP
            && keywords.stream().noneMatch(keyword ->
            PlanTextUtils.normalize(keyword).equals(PlanTextUtils.normalize(cleaned)))) {
          keywords.add(cleaned);
        }
      }
    }
    for (String term : mustInclude) {
      String resolved = vocabulary == null ? null : vocabulary.resolve(term);
      if (resolved != null) {
        tags.add(resolved);
      }
    }
    tags.removeIf(tag -> PlanTextUtils.containsAny(tag, mustExclude));

    List<String> tagList = new ArrayList<>(tags);
    if (tagList.size() > MAX_TAGS_PER_GROUP) {
      tagList = new ArrayList<>(tagList.subList(0, MAX_TAGS_PER_GROUP));
    }

    if (keywords.isEmpty()) {
      if (!tagList.isEmpty()) {
        List<String> usableTags = new ArrayList<>();
        for (String tag : PlanTextUtils.cleanTerms(tagList, MAX_KEYWORDS_PER_GROUP)) {
          if (PlanTextUtils.isUsableSqlKeyword(tag, query)) {
            usableTags.add(tag);
          }
        }
        keywords = usableTags;
      } else if (!mustInclude.isEmpty()) {
        keywords = new ArrayList<>(mustInclude.subList(0, Math.min(MAX_KEYWORDS_PER_GROUP, mustInclude.size())));
      }
    }

    QueryGroup group = new QueryGroup();
    group.setName(StrUtil.blankToDefault(source.getName(), "配图方向 " + index));
    group.setRationale(StrUtil.trimToEmpty(source.getRationale()));
    group.setKeywords(new ArrayList<>(PlanTextUtils.cleanTerms(keywords, MAX_KEYWORDS_PER_GROUP)));
    group.setTags(tagList);
    return group;
  }

  private QueryGroup fallbackGroup() {
    QueryGroup group = new QueryGroup();
    group.setName(FALLBACK_GROUP_NAME);
    group.setRationale("未提取到可用关键词，使用语义/全文检索");
    group.setKeywords(new ArrayList<>());
    group.setTags(new ArrayList<>());
    return group;
  }

  /**
   * 没有任何 keywords/tags 的分组用规则拆词补上短关键词。
   * <p>
   * 只补空分组，不覆盖大模型已经给出的方案；拆出的词仍然要经过 SQL 关键词安全校验。
   */
  private void fillFallbackKeywords(List<QueryGroup> groups, String query, List<String> mustExclude) {
    List<String> autoKeywords = QueryTermExtractor.extract(query, MAX_KEYWORDS_PER_GROUP).stream()
        .filter(term -> !PlanTextUtils.containsAny(term, mustExclude))
        .filter(term -> PlanTextUtils.isUsableSqlKeyword(term, query))
        .toList();
    if (autoKeywords.isEmpty()) {
      return;
    }
    for (QueryGroup group : groups) {
      if (group == null || CollUtil.isNotEmpty(group.getKeywords())
          || CollUtil.isNotEmpty(group.getTags())) {
        continue;
      }
      group.setKeywords(new ArrayList<>(autoKeywords));
      if (FALLBACK_GROUP_NAME.equals(group.getName())) {
        group.setName("要素匹配");
        group.setRationale("按描述中的具象要素做关键词召回，语义/全文召回兜底");
      }
    }
  }

  private List<QueryGroup> dedupeGroups(List<QueryGroup> groups) {
    List<QueryGroup> result = new ArrayList<>();
    Set<String> signatures = new HashSet<>();
    for (QueryGroup group : groups) {
      List<String> terms = new ArrayList<>();
      if (CollUtil.isNotEmpty(group.getKeywords())) {
        terms.addAll(group.getKeywords());
      }
      if (CollUtil.isEmpty(terms) && CollUtil.isNotEmpty(group.getTags())) {
        terms.addAll(group.getTags());
      }
      String signature = terms.stream()
          .map(PlanTextUtils::normalize)
          .filter(term -> !term.isEmpty())
          .distinct()
          .sorted()
          .collect(Collectors.joining("|"));
      if (signature.isEmpty() || signatures.add(signature)) {
        result.add(group);
      }
    }
    return result;
  }

  private List<String> cleanConstraintTerms(List<String> source, int limit) {
    LinkedHashSet<String> result = new LinkedHashSet<>();
    Set<String> seen = new LinkedHashSet<>();
    if (source == null) {
      return new ArrayList<>();
    }
    for (String raw : source) {
      String cleaned = PlanTextUtils.cleanConstraintTerm(raw);
      if (cleaned == null) {
        continue;
      }
      if (seen.add(PlanTextUtils.normalize(cleaned))) {
        result.add(cleaned);
      }
      if (result.size() >= limit) {
        break;
      }
    }
    return new ArrayList<>(result);
  }

  /**
   * 去掉被更短约束包含的冗余词，例如保留「烟花」、去掉「烟花元素」。
   */
  private List<String> removeContainedTerms(List<String> terms) {
    List<String> result = new ArrayList<>();
    for (String term : terms) {
      String normalized = PlanTextUtils.normalize(term);
      boolean redundant = false;
      for (String other : terms) {
        if (other.equals(term)) {
          continue;
        }
        String otherNormalized = PlanTextUtils.normalize(other);
        if (normalized.length() > otherNormalized.length() && normalized.contains(otherNormalized)) {
          redundant = true;
          break;
        }
      }
      if (!redundant) {
        result.add(term);
      }
    }
    return result;
  }

  private QueryGroup copyGroup(QueryGroup source) {
    QueryGroup group = new QueryGroup();
    group.setName(source.getName());
    group.setRationale(source.getRationale());
    group.setKeywords(new ArrayList<>(source.getKeywords() == null ? Collections.emptyList() : source.getKeywords()));
    group.setTags(new ArrayList<>(source.getTags() == null ? Collections.emptyList() : source.getTags()));
    return group;
  }

  private QueryGroup toGroup(TagPlanDraft.GroupDraft draft) {
    QueryGroup group = new QueryGroup();
    group.setName(draft.name());
    group.setRationale(draft.rationale());
    group.setKeywords(draft.keywords() == null ? new ArrayList<>() : new ArrayList<>(draft.keywords()));
    group.setTags(draft.tags() == null ? new ArrayList<>() : new ArrayList<>(draft.tags()));
    return group;
  }

  private String expandLevel(int groupCount) {
    if (groupCount >= 3) {
      return "FULL";
    }
    return groupCount == 2 ? "PARTIAL" : "NONE";
  }
}
