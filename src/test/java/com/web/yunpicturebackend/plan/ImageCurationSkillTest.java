package com.web.yunpicturebackend.plan;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import com.web.yunpicturebackend.agent.plan.ImageCurationSkill;

/**
 * 图片审美搭配 Skill：主体组合锚点与无素材占位分组识别。
 */
class ImageCurationSkillTest {

  @Test
  @DisplayName("「儿童与动物共处」从组名和关键词中提取全部主体锚点")
  void deriveAnchorsForConjunctionGroup() {
    List<String> anchors = ImageCurationSkill.deriveAnchors(
        "儿童与动物共处", List.of("儿童", "动物", "室内"), List.of());

    assertEquals(List.of("儿童", "动物"), anchors);
  }

  @Test
  @DisplayName("「儿童与玩具互动」只提取真实词表中存在的儿童主体，避免拿环境词凑数")
  void deriveAnchorsUsesVocabulary() {
    List<String> anchors = ImageCurationSkill.deriveAnchors(
        "儿童与玩具互动", List.of("儿童", "泰迪熊", "室内", "红色"), List.of());

    assertEquals(List.of("儿童"), anchors);
  }

  @Test
  @DisplayName("主体锚点必须全部命中同一张图片")
  void anchorsRequireAllTerms() {
    assertTrue(ImageCurationSkill.matchesAllAnchors("一个孩子抱着泰迪熊", List.of("儿童", "泰迪熊")));
    assertFalse(ImageCurationSkill.matchesAllAnchors("一个孩子坐在椅子上", List.of("儿童", "泰迪熊")));
    assertTrue(ImageCurationSkill.matchesAllAnchors("一只小狗", List.of()));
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
