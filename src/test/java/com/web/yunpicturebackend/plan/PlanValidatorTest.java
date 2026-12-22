package com.web.yunpicturebackend.plan;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Collections;
import java.util.List;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import com.web.yunpicturebackend.agent.jev.IntentTaxonomy.MoodFamily;
import com.web.yunpicturebackend.agent.jev.IntentTaxonomy.Specificity;
import com.web.yunpicturebackend.agent.plan.PlanSources;
import com.web.yunpicturebackend.agent.plan.PlanValidator;
import com.web.yunpicturebackend.agent.plan.QuerySpec;
import com.web.yunpicturebackend.agent.plan.TagPlanDraft;
import com.web.yunpicturebackend.agent.plan.TagVocabulary;
import com.web.yunpicturebackend.model.dto.plan.QueryGroup;
import com.web.yunpicturebackend.model.dto.plan.SearchIntent;

/**
 * 大模型方案为空时，PlanValidator 必须用规则拆词补齐关键词，不能让关键词召回空转。
 */
class PlanValidatorTest {

  private static final String QUERY = "找一个一只绿色羽毛、紫色眼圈的鸽子站在剥开的香蕉上";

  private final PlanValidator validator = new PlanValidator();

  @Test
  @DisplayName("规则骨架为空且无大模型方案：兜底分组也要有关键词，semanticQuery 保留原句")
  void fallbackGroupGetsRuleKeywords() {
    QuerySpec spec = new QuerySpec(QUERY, "SEARCH", null, List.of(), List.of(),
        "", MoodFamily.OTHER, Specificity.VAGUE, 3);

    SearchIntent intent = validator.build(QUERY, spec, "SEARCH", Collections.emptyList(),
        null, TagVocabulary.empty(), PlanSources.RULE_DICTIONARY);

    assertEquals(QUERY, intent.getSemanticQuery());
    assertEquals(1, intent.getGroups().size());
    QueryGroup group = intent.getGroups().get(0);
    assertFalse(group.getKeywords().isEmpty(), "兜底分组必须带规则拆出的关键词");
    assertTrue(group.getKeywords().contains("绿色羽毛"), group.getKeywords().toString());
    assertTrue(group.getKeywords().contains("紫色眼圈"), group.getKeywords().toString());
    assertTrue(group.getKeywords().contains("鸽子"), group.getKeywords().toString());
    assertTrue(group.getKeywords().contains("香蕉"), group.getKeywords().toString());
    assertTrue(intent.getFallback(), "没有模型方案仍然是降级方案");
  }

  @Test
  @DisplayName("大模型已给出的关键词不被规则拆词覆盖")
  void existingDraftKeywordsArePreserved() {
    QuerySpec spec = new QuerySpec("找一张海边的照片", "SEARCH", null, List.of(), List.of(),
        "", MoodFamily.OTHER, Specificity.VAGUE, 3);
    QueryGroup baseline = new QueryGroup();
    baseline.setName("直接匹配");
    baseline.setKeywords(new java.util.ArrayList<>(List.of("大海")));
    baseline.setTags(new java.util.ArrayList<>());
    TagPlanDraft draft = new TagPlanDraft("海边", "海边的照片", "", List.of(),
        List.of(new TagPlanDraft.GroupDraft("直接匹配", "test",
            List.of("海边"), List.of())));

    SearchIntent intent = validator.build("找一张海边的照片", spec, "SEARCH",
        List.of(baseline), draft, TagVocabulary.empty(), PlanSources.RULE_DICTIONARY_LLM);

    QueryGroup group = intent.getGroups().get(0);
    assertTrue(group.getKeywords().contains("大海"), group.getKeywords().toString());
    assertTrue(group.getKeywords().contains("海边"), group.getKeywords().toString());
  }

  @Test
  @DisplayName("直接找图任务不强制压成单组，多组召回结果保留")
  void findTaskKeepsMultipleGroups() {
    QuerySpec spec = new QuerySpec("找几张秋天氛围的图片", "FIND", null, List.of(), List.of(),
        "秋天氛围", MoodFamily.AUTUMN, Specificity.VAGUE, 3);
    QueryGroup autumn = new QueryGroup();
    autumn.setName("萧瑟秋意");
    autumn.setKeywords(new java.util.ArrayList<>(List.of("落叶")));
    QueryGroup warm = new QueryGroup();
    warm.setName("丰收暖阳");
    warm.setKeywords(new java.util.ArrayList<>(List.of("阳光")));

    SearchIntent intent = validator.build("找几张秋天氛围的图片", spec, "FIND",
        List.of(autumn, warm), null, TagVocabulary.empty(), PlanSources.RULE_DICTIONARY);

    assertEquals(2, intent.getGroups().size());
    assertEquals("FIND", intent.getTask());
  }
}
