package com.web.yunpicturebackend.plan;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import com.web.yunpicturebackend.agent.intent.MoodExpansionDictionary;
import com.web.yunpicturebackend.agent.jev.IntentJudgement;
import com.web.yunpicturebackend.agent.jev.IntentTaxonomy.MoodFamily;
import com.web.yunpicturebackend.agent.jev.IntentTaxonomy.Specificity;
import com.web.yunpicturebackend.agent.jev.IntentTaxonomy.Task;
import com.web.yunpicturebackend.agent.plan.QueryRuleExtractor;
import com.web.yunpicturebackend.agent.plan.QuerySpec;

/**
 * 「找 / 搜 / 查」这类直接找图表达的规则识别。
 */
class QueryRuleExtractorTest {

  private final QueryRuleExtractor extractor = new QueryRuleExtractor(new MoodExpansionDictionary());

  @Test
  @DisplayName("「找一张苹果的图片」识别为直接找图，不强制压成单组")
  void directFind() {
    QuerySpec spec = extractor.extract("帮我找一张苹果的图片", null);

    assertEquals("FIND", spec.task());
    assertTrue(spec.desiredGroupCount() >= 1, "直接找图不应被硬编码为 1 组");
  }

  @Test
  @DisplayName("Jev 把找图判成配图方案时，明确的「找/搜」仍强化为 FIND")
  void overrideJevSearchToFind() {
    IntentJudgement judgement = new IntentJudgement(Task.SEARCH, 0.95D, Specificity.VAGUE, 0.9D,
        MoodFamily.OTHER, 0.2D, true, "test", 1L);

    QuerySpec spec = extractor.extract("帮我搜几张猫的图片", judgement);

    assertEquals("FIND", spec.task());
  }

  @Test
  @DisplayName("「找配图方案 / 配图方向 / 灵感」仍走配图方案")
  void planHintsStaySearch() {
    assertEquals("SEARCH", extractor.extract("帮我找秋天氛围的配图方案", null).task());
    assertEquals("SEARCH", extractor.extract("寻找一些秋天配图灵感", null).task());
    assertEquals("SEARCH", extractor.extract("给我几个秋天氛围的配图方向", null).task());
  }

  @Test
  @DisplayName("识别/分析已有图片不会被当成直接找图")
  void analyzeHintNotFind() {
    IntentJudgement judgement = new IntentJudgement(Task.ANALYZE, 0.95D, Specificity.CONCRETE, 0.9D,
        MoodFamily.OTHER, 0.2D, false, "test", 1L);

    QuerySpec spec = extractor.extract("帮我找一下这张图片里有什么", judgement);

    assertEquals("ANALYZE", spec.task());
  }
}
