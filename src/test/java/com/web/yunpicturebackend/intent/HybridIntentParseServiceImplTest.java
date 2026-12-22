package com.web.yunpicturebackend.intent;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicBoolean;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import com.web.yunpicturebackend.Service.IntentParseService;
import com.web.yunpicturebackend.Service.impl.HybridIntentParseServiceImpl;
import com.web.yunpicturebackend.Service.impl.HybridIntentParseServiceImpl.PlanSource;
import com.web.yunpicturebackend.agent.intent.MoodExpansionDictionary;
import com.web.yunpicturebackend.agent.jev.IntentJudge;
import com.web.yunpicturebackend.agent.jev.IntentJudgement;
import com.web.yunpicturebackend.agent.jev.IntentTaxonomy.MoodFamily;
import com.web.yunpicturebackend.agent.jev.IntentTaxonomy.Specificity;
import com.web.yunpicturebackend.agent.jev.IntentTaxonomy.Task;
import com.web.yunpicturebackend.agent.jev.JevException;
import com.web.yunpicturebackend.agent.jev.JevProperties;
import com.web.yunpicturebackend.exception.BusinessException;
import com.web.yunpicturebackend.model.dto.plan.QueryGroup;
import com.web.yunpicturebackend.model.dto.plan.SearchIntent;

/**
 * 混合意图解析的分支测试。
 * <p>
 * 刻意不启动 Spring、不连网络、不配 API Key：这套分支逻辑是改造里最容易出错的部分，
 * 必须能在任何机器上秒级跑完。判断器用 lambda 假实现，LLM 也用 lambda 假实现，
 * 断言的重点是「<b>有没有调用 LLM</b>」和「<b>降级链走没走通</b>」，而不是模型效果。
 */
class HybridIntentParseServiceImplTest {

  private final MoodExpansionDictionary dictionary = new MoodExpansionDictionary();

  private final AtomicBoolean llmCalled = new AtomicBoolean(false);

  /**
   * 假 LLM：记录是否被调用，并返回一个可识别的结果
   */
  private final IntentParseService fakeLlm = query -> {
    llmCalled.set(true);
    return llmResult(query);
  };

  @Test
  @DisplayName("纯氛围且词典命中：不调 LLM，直接词典直出")
  void dictionaryFastPath() {
    IntentJudgement judgement = judgement(Task.SEARCH, 0.95D, Specificity.VAGUE, 0.9D, MoodFamily.AUTUMN, 0.88D, false);
    SearchIntent intent = service(judgement).parse("我需要一些秋天氛围的图片做成海报");

    assertFalse(llmCalled.get(), "快路径不应该调用 LLM");
    assertEquals(PlanSource.JEV_DICTIONARY, intent.getPlanSource());
    assertEquals("SEARCH", intent.getTask());
    assertEquals(3, intent.getGroups().size());
    assertEquals("FULL", intent.getExpandLevel());
    assertTrue(intent.allKeywords().contains("落叶"));
  }

  @Test
  @DisplayName("非检索任务：直接给路由，不调 LLM")
  void routeNonSearchTask() {
    IntentJudgement judgement = judgement(Task.ARCHIVE, 0.93D, Specificity.CONCRETE, 0.8D, MoodFamily.OTHER, 0.2D, false);
    SearchIntent intent = service(judgement).parse("把这个空间的图片按题材归档");

    assertFalse(llmCalled.get(), "归档任务不应该走检索扩写");
    assertEquals(PlanSource.JEV_ROUTE, intent.getPlanSource());
    assertEquals("ARCHIVE", intent.getTask());
    assertEquals(1, intent.getGroups().size());
    assertFalse(intent.getFallback(), "路由成功不是降级");
  }

  @Test
  @DisplayName("判断置信度不足：回落 LLM，不拿低置信结果去猜")
  void lowConfidenceFallsBackToLlm() {
    IntentJudgement judgement = judgement(Task.SEARCH, 0.41D, Specificity.VAGUE, 0.5D, MoodFamily.AUTUMN, 0.4D, false);
    SearchIntent intent = service(judgement).parse("一些秋天氛围的图片");

    assertTrue(llmCalled.get());
    assertEquals(PlanSource.LLM, intent.getPlanSource());
    // 低置信的 task 依然被贴上来，但概率 < 阈值，上层可以据此要求澄清
    assertEquals(0.41D, intent.getTaskProbability(), 1e-9);
  }

  @Test
  @DisplayName("氛围+明确要素：交给 LLM 扩写，但复用判断结果")
  void mixedSpecificityUsesLlm() {
    IntentJudgement judgement = judgement(Task.SEARCH, 0.9D, Specificity.MIXED, 0.85D, MoodFamily.AUTUMN, 0.7D, true);
    SearchIntent intent = service(judgement).parse("秋天氛围的图片，要包括咖啡和围巾");

    assertTrue(llmCalled.get());
    assertEquals(PlanSource.LLM, intent.getPlanSource());
    assertEquals("SEARCH", intent.getTask());
    assertEquals(0.9D, intent.getTaskProbability(), 1e-9);
  }

  @Test
  @DisplayName("直接找图 FIND 与配图方案同为检索任务，不进入非检索路由")
  void findTaskUsesSearchPipeline() {
    IntentJudgement judgement = judgement(Task.FIND, 0.95D, Specificity.CONCRETE, 0.9D,
        MoodFamily.OTHER, 0.2D, true);
    SearchIntent intent = service(judgement).parse("帮我找一张苹果的图片");

    assertTrue(llmCalled.get());
    assertEquals("FIND", intent.getTask());
  }

  @Test
  @DisplayName("判断层抛异常：静默降级到 LLM，不影响主链路")
  void judgeFailureDegradesSilently() {
    IntentJudge broken = query -> {
      throw new JevException("System One 调用失败，status=451 body=not available in your region");
    };
    SearchIntent intent = service(broken).parse("秋天氛围");

    assertTrue(llmCalled.get());
    assertEquals(PlanSource.LLM, intent.getPlanSource());
    assertNotNull(intent.getGroups());
  }

  @Test
  @DisplayName("LLM 自身降级时，planSource 记为 FALLBACK，不掩盖真实原因")
  void fallbackIsNotMasked() {
    IntentJudgement judgement = judgement(Task.SEARCH, 0.9D, Specificity.MIXED, 0.9D, MoodFamily.AUTUMN, 0.7D, true);
    IntentParseService failingLlm = query -> {
      SearchIntent fallback = llmResult(query);
      fallback.setFallback(true);
      return fallback;
    };
    SearchIntent intent = new HybridIntentParseServiceImpl(
        query -> judgement, dictionary, failingLlm, enabledProperties()).parse("秋天氛围，要咖啡");

    assertEquals(PlanSource.FALLBACK, intent.getPlanSource());
  }

  @Test
  @DisplayName("空输入直接报参数错误，不触发任何模型调用")
  void blankQueryRejected() {
    HybridIntentParseServiceImpl service = service(
        judgement(Task.SEARCH, 0.9D, Specificity.VAGUE, 0.9D, MoodFamily.AUTUMN, 0.9D, false));

    assertThrows(BusinessException.class, () -> service.parse("   "));
    assertFalse(llmCalled.get(), "参数校验失败时不应该调用任何模型");
  }

  // ------------------------------------------------------------------
  // 测试脚手架
  // ------------------------------------------------------------------

  private HybridIntentParseServiceImpl service(IntentJudgement judgement) {
    return service(query -> judgement);
  }

  private HybridIntentParseServiceImpl service(IntentJudge judge) {
    return new HybridIntentParseServiceImpl(judge, dictionary, fakeLlm, enabledProperties());
  }

  private JevProperties enabledProperties() {
    JevProperties properties = new JevProperties();
    properties.setEnabled(true);
    properties.setApiKey("test-key");
    return properties;
  }

  private IntentJudgement judgement(Task task, double taskProbability, Specificity specificity,
      double specificityProbability, MoodFamily mood, double moodProbability, boolean mentionsObject) {
    return new IntentJudgement(task, taskProbability, specificity, specificityProbability,
        mood, moodProbability, mentionsObject, "jev-test", 12L);
  }

  /**
   * 假的 LLM 产物：结构上必须和真实产物一致，否则测试掩盖不了契约问题
   */
  private SearchIntent llmResult(String query) {
    SearchIntent intent = new SearchIntent();
    intent.setRawQuery(query);
    intent.setIntent(query);
    intent.setExpandLevel("NONE");
    intent.setFallback(false);
    QueryGroup group = new QueryGroup();
    group.setId(1);
    group.setName("直接检索");
    group.setKeywords(new ArrayList<>(List.of(query)));
    group.setRationale("测试用");
    intent.setGroups(new ArrayList<>(List.of(group)));
    return intent;
  }
}
