package com.web.yunpicturebackend.plan;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import com.web.yunpicturebackend.agent.jev.IntentTaxonomy.MoodFamily;
import com.web.yunpicturebackend.agent.jev.IntentTaxonomy.Specificity;
import com.web.yunpicturebackend.agent.plan.CurationBrief;
import com.web.yunpicturebackend.agent.plan.ImageCurationSkill;
import com.web.yunpicturebackend.agent.plan.QuerySpec;

/**
 * 图片审美搭配 Skill：主题 Brief 兜底与无素材占位分组识别。
 */
class ImageCurationSkillTest {

  @Test
  @DisplayName("宽泛主题走 fallback Brief：保留氛围主题与使用场景")
  void fallbackBriefKeepsThemeAndUsage() {
    QuerySpec spec = new QuerySpec("帮我做一张秋天氛围海报", "SEARCH", null,
        List.of(), List.of(), "秋天氛围", MoodFamily.AUTUMN, Specificity.VAGUE, 3);

    CurationBrief brief = ImageCurationSkill.fallbackBrief(
        "帮我做一张秋天氛围海报", spec, List.of(), List.of("人物"), List.of("落叶"));

    assertEquals("秋天氛围", brief.theme());
    assertTrue(brief.usage().contains("海报"));
    assertTrue(brief.positiveCues().contains("落叶"));
    assertTrue(brief.negativeCues().contains("人物"));
  }

  @Test
  @DisplayName("识别「无交叉样本 / 故不设此组」的占位分组")
  void unsupportedRationaleDetected() {
    assertTrue(ImageCurationSkill.isUnsupportedRationale(
        "图库中无儿童与动物同框的真实素材，故不设此组"));
    assertFalse(ImageCurationSkill.isUnsupportedRationale(
        "真实素材中存在儿童抱着泰迪熊的画面"));
  }
}
