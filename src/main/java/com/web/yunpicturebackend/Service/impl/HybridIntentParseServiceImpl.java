package com.web.yunpicturebackend.Service.impl;

import java.util.ArrayList;
import java.util.List;

import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Primary;
import org.springframework.stereotype.Service;

import com.web.yunpicturebackend.Service.IntentParseService;
import com.web.yunpicturebackend.agent.intent.MoodExpansionDictionary;
import com.web.yunpicturebackend.agent.intent.MoodExpansionDictionary.KeywordGroup;
import com.web.yunpicturebackend.agent.intent.MoodExpansionDictionary.MoodExpansion;
import com.web.yunpicturebackend.agent.jev.IntentJudge;
import com.web.yunpicturebackend.agent.jev.IntentJudgement;
import com.web.yunpicturebackend.agent.jev.IntentTaxonomy.Task;
import com.web.yunpicturebackend.agent.jev.JevProperties;
import com.web.yunpicturebackend.exception.BusinessException;
import com.web.yunpicturebackend.exception.ErrorCode;
import com.web.yunpicturebackend.model.dto.plan.QueryGroup;
import com.web.yunpicturebackend.model.dto.plan.SearchIntent;

import cn.hutool.core.util.StrUtil;
import lombok.extern.slf4j.Slf4j;

/**
 * 混合意图解析：<b>判断归判断，生成归生成</b>。
 * <p>
 * 原来是一条路：所有输入都丢给 LLM，让它既判断「要干嘛」又生成「关键词」。
 * 这条路的毛病是每句话都要付一次大模型的延迟和费用，而且输出的 JSON 还得靠修复。
 * <p>
 * 现在拆成三段，每次请求只走其中一段：
 * <pre>
 *   ┌─ Jev 判断（~100ms，带概率） ─┬─ 高置信 + 纯氛围 + 词典命中 → 词典直出，不调 LLM
 *   │                              ├─ 非检索任务               → 直接给路由，不调 LLM
 *   │                              └─ 其余（含低置信）        → 交给 LLM 扩写
 *   └─ Jev 不可用 ─────────────────────────────────────────── → 交给 LLM 扩写（与改造前完全一致）
 * </pre>
 * 关键设计：<b>默认不启用</b>。{@code intent.provider=llm} 时这个 Bean 根本不会被创建，
 * 线上行为和改造前 100% 相同，可以放心先合代码再灰度。
 * <p>
 * 为什么不让 Jev 直接输出 keywords：它不能。System One 模型只回答固定选项里的判断题，
 * 不生成文本。这不是它的缺陷，而是它的定位——正因如此它的输出才不需要解析、才带概率。
 * 想把「氛围 → 具象名词」这一步也交给模型，那是 LLM 的活，得留着。
 */
@Slf4j
@Primary
@Service
@ConditionalOnProperty(prefix = "intent", name = "provider", havingValue = "hybrid")
public class HybridIntentParseServiceImpl implements IntentParseService {

  private final IntentJudge intentJudge;

  private final MoodExpansionDictionary dictionary;

  private final IntentParseService llmIntentParseService;

  private final JevProperties jevProperties;

  /**
   * 必须显式 @Qualifier：容器里有两个 {@link IntentParseService}，
   * 一个是被 {@link Primary} 标注的自己，一个是纯 LLM 实现。
   */
  public HybridIntentParseServiceImpl(
      IntentJudge intentJudge,
      MoodExpansionDictionary dictionary,
      @Qualifier("llmIntentParseService") IntentParseService llmIntentParseService,
      JevProperties jevProperties) {
    this.intentJudge = intentJudge;
    this.dictionary = dictionary;
    this.llmIntentParseService = llmIntentParseService;
    this.jevProperties = jevProperties;
  }

  @Override
  public SearchIntent parse(String rawQuery) {
    if (StrUtil.isBlank(rawQuery)) {
      throw new BusinessException(ErrorCode.PARAMS_ERROR, "检索需求不能为空");
    }
    String query = rawQuery.trim();

    IntentJudgement judgement = judgeSafely(query);
    if (judgement == null) {
      // 判断层不可用（未启用 / 网络失败 / 限流）：这条路必须永远能走通
      return llmIntentParseService.parse(query);
    }

    // 连「要干什么」都不确定，就不要拿低置信的路由去猜，交给 LLM
    if (!judgement.isTaskConfident()) {
      log.info("意图判断置信度不足 task={} p={}，回落到 LLM，query={}",
          judgement.task(), judgement.taskProbability(), query);
      return attach(llmIntentParseService.parse(query), judgement, PlanSource.LLM);
    }

    // 非检索任务不该走检索管线，也不该花一次 LLM 调用。
    // 产品语义里 ANALYZE 同样是「根据描述找图给配图方案」，FIND 是直接找图，均走检索意图扩写。
    if (judgement.task() != Task.SEARCH && judgement.task() != Task.ANALYZE
        && judgement.task() != Task.FIND) {
      return routeIntent(query, judgement);
    }

    // 快路径：纯氛围 + 受控词表命中，词典直出
    if (judgement.canExpandWithoutLlm()) {
      return dictionaryIntent(query, judgement);
    }

    return attach(llmIntentParseService.parse(query), judgement, PlanSource.LLM);
  }

  /**
   * 判断层调用。任何异常都只降级，不外抛——意图解析永不阻断主链路，这是一开始就定下的契约。
   */
  private IntentJudgement judgeSafely(String query) {
    // 未启用或未配置 key 时直接走 LLM：避免把「没配 key」当成每次请求的异常来打日志
    if (!jevProperties.isEnabled() || StrUtil.isBlank(jevProperties.getApiKey())) {
      log.debug("未启用 System One 或未配置 api-key，走纯 LLM 路径");
      return null;
    }
    try {
      return intentJudge.judge(query);
    } catch (Exception e) {
      log.warn("System One 意图判断失败，降级到 LLM，query={}", query, e);
      return null;
    }
  }

  /**
   * 词典直出。全程无模型调用，输出结构与 LLM 路径完全一致，下游不用区分。
   */
  private SearchIntent dictionaryIntent(String query, IntentJudgement judgement) {
    MoodExpansion expansion = dictionary.lookup(judgement.moodFamily());
    if (expansion == null) {
      // 理论上 canExpandWithoutLlm 已经保证命中，这里只是兜底，不让 NPE 冒出去
      return attach(llmIntentParseService.parse(query), judgement, PlanSource.LLM);
    }

    SearchIntent intent = new SearchIntent();
    intent.setRawQuery(query);
    intent.setIntent(expansion.mood() + "配图");
    intent.setMood(expansion.mood());
    intent.setExpandLevel("FULL");
    intent.setGroups(toGroups(expansion.groups()));
    intent.setFallback(false);
    intent.setTask(judgement.task().name());
    intent.setTaskProbability(judgement.taskProbability());
    intent.setPlanSource(PlanSource.JEV_DICTIONARY);

    log.info("词典直出 query={} mood={} groups={}", query, expansion.mood(), intent.getGroups().size());
    return intent;
  }

  /**
   * 非检索任务的返回。仍然给一个可执行的分组（原文直检），让所有调用方都不必判空；
   * 真正的分流由上层读 {@code task} 决定。
   */
  private SearchIntent routeIntent(String query, IntentJudgement judgement) {
    SearchIntent intent = new SearchIntent();
    intent.setRawQuery(query);
    intent.setIntent(query);
    intent.setMood("");
    intent.setExpandLevel("NONE");
    intent.setFallback(false);
    intent.setTask(judgement.task().name());
    intent.setTaskProbability(judgement.taskProbability());
    intent.setPlanSource(PlanSource.JEV_ROUTE);

    QueryGroup group = new QueryGroup();
    group.setId(1);
    group.setName("直接检索");
    group.setKeywords(new ArrayList<>(List.of(query)));
    group.setRationale("判断为非检索任务，原文直检仅作兜底");
    intent.setGroups(new ArrayList<>(List.of(group)));

    log.info("判断为非检索任务 task={} p={}，跳过检索扩写，query={}",
        judgement.task(), judgement.taskProbability(), query);
    return intent;
  }

  /**
   * 把判断结果贴到 LLM 的产物上。routing 信息由判断层提供，扩写内容由 LLM 提供，互不覆盖。
   */
  private SearchIntent attach(SearchIntent intent, IntentJudgement judgement, String planSource) {
    if (intent == null) {
      return null;
    }
    intent.setTask(judgement.task().name());
    intent.setTaskProbability(judgement.taskProbability());
    intent.setPlanSource(Boolean.TRUE.equals(intent.getFallback()) ? PlanSource.FALLBACK : planSource);
    return intent;
  }

  private List<QueryGroup> toGroups(List<KeywordGroup> source) {
    List<QueryGroup> groups = new ArrayList<>();
    for (int i = 0; i < source.size(); i++) {
      KeywordGroup item = source.get(i);
      QueryGroup group = new QueryGroup();
      group.setId(i + 1);
      group.setName(item.name());
      group.setKeywords(new ArrayList<>(item.keywords()));
      group.setRationale(item.rationale());
      groups.add(group);
    }
    return groups;
  }

  /**
   * planSource 取值。用常量而不是散落的字符串，方便前端和日志按值聚合。
   */
  public static final class PlanSource {

    public static final String JEV_DICTIONARY = "JEV_DICTIONARY";

    public static final String JEV_ROUTE = "JEV_ROUTE";

    public static final String LLM = "LLM";

    public static final String FALLBACK = "FALLBACK";

    private PlanSource() {
    }
  }
}
