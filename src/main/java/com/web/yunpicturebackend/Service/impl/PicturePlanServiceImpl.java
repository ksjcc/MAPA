package com.web.yunpicturebackend.Service.impl;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import org.springframework.stereotype.Service;

import com.web.yunpicturebackend.Service.PicturePlanService;
import com.web.yunpicturebackend.Service.SpaceService;
import com.web.yunpicturebackend.agent.intent.MoodExpansionDictionary;
import com.web.yunpicturebackend.agent.intent.MoodExpansionDictionary.KeywordGroup;
import com.web.yunpicturebackend.agent.intent.MoodExpansionDictionary.MoodExpansion;
import com.web.yunpicturebackend.agent.jev.IntentJudge;
import com.web.yunpicturebackend.agent.jev.IntentJudgement;
import com.web.yunpicturebackend.agent.jev.IntentTaxonomy.Specificity;
import com.web.yunpicturebackend.agent.jev.JevProperties;
import com.web.yunpicturebackend.agent.plan.LibraryVocabularyService;
import com.web.yunpicturebackend.agent.plan.PlanExecutor;
import com.web.yunpicturebackend.agent.plan.PlanNarrativeAgent;
import com.web.yunpicturebackend.agent.plan.PlanScope;
import com.web.yunpicturebackend.agent.plan.PlanSources;
import com.web.yunpicturebackend.agent.plan.PlanValidator;
import com.web.yunpicturebackend.agent.plan.QueryRuleExtractor;
import com.web.yunpicturebackend.agent.plan.QuerySpec;
import com.web.yunpicturebackend.agent.plan.TagPlanAgent;
import com.web.yunpicturebackend.agent.plan.TagPlanDraft;
import com.web.yunpicturebackend.agent.plan.TagVocabulary;
import com.web.yunpicturebackend.exception.BusinessException;
import com.web.yunpicturebackend.exception.ErrorCode;
import com.web.yunpicturebackend.exception.ThrowUtils;
import com.web.yunpicturebackend.manager.auth.SpaceUserAuthManager;
import com.web.yunpicturebackend.manager.auth.model.SpaceUserPermissionConstant;
import com.web.yunpicturebackend.model.dto.plan.PlanSearchRequest;
import com.web.yunpicturebackend.model.dto.plan.QueryGroup;
import com.web.yunpicturebackend.model.dto.plan.SearchIntent;
import com.web.yunpicturebackend.model.entity.Space;
import com.web.yunpicturebackend.model.entity.User;
import com.web.yunpicturebackend.model.vo.assistant.AssistantPlanGroup;
import com.web.yunpicturebackend.model.vo.plan.PlanSearchResponse;

import cn.hutool.core.collection.CollUtil;
import cn.hutool.core.util.StrUtil;
import lombok.extern.slf4j.Slf4j;

/**
 * 配图方案统一引擎实现。
 */
@Slf4j
@Service
public class PicturePlanServiceImpl implements PicturePlanService {

  private final IntentJudge intentJudge;

  private final JevProperties jevProperties;

  private final MoodExpansionDictionary dictionary;

  private final QueryRuleExtractor ruleExtractor;

  private final LibraryVocabularyService vocabularyService;

  private final TagPlanAgent tagPlanAgent;

  private final PlanValidator planValidator;

  private final PlanExecutor planExecutor;

  private final PlanNarrativeAgent planNarrativeAgent;

  private final SpaceService spaceService;

  private final SpaceUserAuthManager spaceUserAuthManager;

  public PicturePlanServiceImpl(
      IntentJudge intentJudge,
      JevProperties jevProperties,
      MoodExpansionDictionary dictionary,
      QueryRuleExtractor ruleExtractor,
      LibraryVocabularyService vocabularyService,
      TagPlanAgent tagPlanAgent,
      PlanValidator planValidator,
      PlanExecutor planExecutor,
      PlanNarrativeAgent planNarrativeAgent,
      SpaceService spaceService,
      SpaceUserAuthManager spaceUserAuthManager) {
    this.intentJudge = intentJudge;
    this.jevProperties = jevProperties;
    this.dictionary = dictionary;
    this.ruleExtractor = ruleExtractor;
    this.vocabularyService = vocabularyService;
    this.tagPlanAgent = tagPlanAgent;
    this.planValidator = planValidator;
    this.planExecutor = planExecutor;
    this.planNarrativeAgent = planNarrativeAgent;
    this.spaceService = spaceService;
    this.spaceUserAuthManager = spaceUserAuthManager;
  }

  @Override
  public SearchIntent plan(String rawQuery, PlanScope scope, User loginUser) {
    return doPlan(rawQuery, scope, loginUser, false);
  }

  @Override
  public List<AssistantPlanGroup> execute(SearchIntent intent, PlanScope scope, User loginUser) {
    checkScopePermission(scope, loginUser);
    int groupCount = intent == null || intent.getGroups() == null ? 0 : intent.getGroups().size();
    log.info("[配图方案] 开始执行检索 scope={} groups={}", scopeLog(scope), groupCount);
    List<AssistantPlanGroup> groups = planExecutor.execute(intent, scope);
    enrichNarratives(intent, groups);
    log.info("[配图方案] 检索执行完成 scope={} groups={} totalPictures={}",
        scopeLog(scope), groups.size(), countPictures(groups));
    return groups;
  }

  @Override
  public PlanSearchResponse search(PlanSearchRequest request, User loginUser) {
    ThrowUtils.throwIf(request == null || StrUtil.isBlank(request.getQuery()),
        ErrorCode.PARAMS_ERROR, "检索需求不能为空");
    PlanScope scope = new PlanScope(request.getSpaceId(), request.getFolderIds(), request.isNullFolderId());
    log.info("[配图方案] /plan/search 请求 query={} scope={}",
        StrUtil.maxLength(request.getQuery(), 200), scopeLog(scope));
    SearchIntent intent = doPlan(request.getQuery(), scope, loginUser, true);
    List<AssistantPlanGroup> groups = planExecutor.execute(intent, scope);
    enrichNarratives(intent, groups);
    log.info("[配图方案] /plan/search 完成 query={} groups={} totalPictures={}",
        StrUtil.maxLength(request.getQuery(), 200), groups.size(), countPictures(groups));
    PlanSearchResponse response = new PlanSearchResponse();
    response.setIntent(intent);
    response.setGroups(groups);
    return response;
  }

  private SearchIntent doPlan(String rawQuery, PlanScope scope, User loginUser, boolean forceSearch) {
    ThrowUtils.throwIf(StrUtil.isBlank(rawQuery), ErrorCode.PARAMS_ERROR, "检索需求不能为空");
    String query = rawQuery.trim();
    checkScopePermission(scope, loginUser);
    log.info("[配图方案] 开始生成方案 query={} scope={} forceSearch={}",
        StrUtil.maxLength(query, 200), scopeLog(scope), forceSearch);

    IntentJudgement judgement = judgeSafely(query);
    if (judgement == null) {
      log.info("[配图方案] Jev 判断结果：无（未启用/未配置 key/调用失败），使用规则层");
    } else {
      log.info("[配图方案] Jev 判断结果 task={}({}) specificity={}({}) mood={}({}) mentionsObject={} model={} cost={}ms",
          judgement.task(), String.format("%.2f", judgement.taskProbability()),
          judgement.specificity(), String.format("%.2f", judgement.specificityProbability()),
          judgement.moodFamily(), String.format("%.2f", judgement.moodProbability()),
          judgement.mentionsExplicitObject(), judgement.model(), judgement.latencyMs());
    }

    QuerySpec spec = ruleExtractor.extract(query, judgement);
    log.info("[配图方案] 规则层解析 task={} mustInclude={} mustExclude={} mood={}({}) specificity={} desiredGroups={}",
        spec.task(), spec.mustInclude(), spec.mustExclude(), spec.mood(), spec.moodFamily(),
        spec.specificity(), spec.desiredGroupCount());
    String task = spec.task();
    if (!forceSearch && !"SEARCH".equals(task) && !"ANALYZE".equals(task) && !"FIND".equals(task)) {
      log.info("[配图方案] 非检索任务 task={}，跳过标签方案生成，返回路由结果", task);
      return routeIntent(query, spec);
    }
    // FIND（直接找图）与 SEARCH 共用检索执行链路，但保留 FIND 语义：多组召回后返回 top3、回复不带“方案”字样
    if (forceSearch && !"SEARCH".equals(task) && !"FIND".equals(task)) {
      log.info("[配图方案] 搜索入口强制按 SEARCH 执行，原任务={}", task);
      task = "SEARCH";
    }

    MoodExpansion expansion = dictionary.lookup(spec.moodFamily());
    List<QueryGroup> baseline = buildBaselineGroups(spec, expansion);
    log.info("[配图方案] 规则/词典骨架 groups={} names={}",
        baseline.size(), baseline.stream().map(QueryGroup::getName).toList());

    TagVocabulary vocabulary = vocabularyService.getVocabulary(scope, query);
    log.info("[配图方案] 当前范围词表 {}", vocabulary.summary());

    TagPlanDraft draft = null;
    log.info("[配图方案] 开始调用文本大模型补充标签方案 query={} baselineGroups={} desiredGroups={}",
        StrUtil.maxLength(query, 200), baseline.size(), spec.desiredGroupCount());
    try {
      draft = tagPlanAgent.plan(query, spec, baseline, vocabulary);
      log.info("[配图方案] 文本标签方案返回 intent={} semanticQuery={} mood={} groups={}",
          StrUtil.maxLength(draft.intent(), 100),
          StrUtil.maxLength(draft.semanticQuery(), 200),
          draft.mood(), draft.groups() == null ? 0 : draft.groups().size());
    } catch (Exception e) {
      log.warn("[配图方案] 文本标签方案生成失败，使用规则/词典骨架，query={} error={}",
          query, e.getMessage(), e);
    }

    String planSource = determinePlanSource(baseline, draft);
    log.info("[配图方案] 方案来源 planSource={}", planSource);
    SearchIntent intent = planValidator.build(query, spec, task, baseline, draft, vocabulary, planSource);
    log.info("[配图方案] 方案校验完成 task={} planSource={} groups={} expandLevel={} fallback={}",
        task, intent.getPlanSource(), intent.getGroups().size(),
        intent.getExpandLevel(), intent.getFallback());
    return intent;
  }

  private IntentJudgement judgeSafely(String query) {
    if (!jevProperties.isEnabled() || StrUtil.isBlank(jevProperties.getApiKey())) {
      log.info("[配图方案] Jev 未启用或 api-key 为空，跳过 Jev 意图判断");
      return null;
    }
    log.info("[配图方案] 调用 Jev 进行意图判断 query={}", StrUtil.maxLength(query, 200));
    try {
      return intentJudge.judge(query);
    } catch (Exception e) {
      log.warn("[配图方案] Jev 意图判断失败，降级到规则层，query={} error={}",
          query, e.getMessage(), e);
      return null;
    }
  }

  private String scopeLog(PlanScope scope) {
    if (scope == null || scope.spaceId() == null) {
      return "PUBLIC";
    }
    return "SPACE(spaceId=" + scope.spaceId()
        + ", folderIds=" + scope.folderIds()
        + ", nullFolderId=" + scope.nullFolderId() + ")";
  }

  private long countPictures(List<AssistantPlanGroup> groups) {
    return groups.stream()
        .mapToLong(group -> group.getPictures() == null ? 0 : group.getPictures().size())
        .sum();
  }

  /**
   * 为每组方案生成作品标题与艺术作品简介式叙述；直接找图（FIND）不是方案形态，跳过。
   */
  private void enrichNarratives(SearchIntent intent, List<AssistantPlanGroup> groups) {
    if (CollUtil.isEmpty(groups) || planNarrativeAgent == null) {
      return;
    }
    if (intent != null && "FIND".equalsIgnoreCase(StrUtil.trimToEmpty(intent.getTask()))) {
      return;
    }
    long start = System.currentTimeMillis();
    planNarrativeAgent.enrich(intent, groups);
    log.info("[配图方案] 作品文案生成完成 groups={} cost={}ms",
        groups.size(), System.currentTimeMillis() - start);
  }

  /**
   * 规则/词典先出骨架：已知氛围直接复用词典分组，具体要素直接生成一组。
   */
  private List<QueryGroup> buildBaselineGroups(QuerySpec spec, MoodExpansion expansion) {
    if (spec.specificity() == Specificity.CONCRETE) {
      QueryGroup group = new QueryGroup();
      group.setId(1);
      group.setName("直接匹配");
      group.setRationale("按你明确点名的要素直接匹配");
      group.setKeywords(new ArrayList<>(spec.mustInclude()));
      group.setTags(new ArrayList<>(spec.mustInclude()));
      return new ArrayList<>(Collections.singletonList(group));
    }
    if (expansion == null || CollUtil.isEmpty(expansion.groups())) {
      return Collections.emptyList();
    }
    List<QueryGroup> groups = new ArrayList<>();
    int limit = Math.min(spec.desiredGroupCount(), expansion.groups().size());
    for (int i = 0; i < limit; i++) {
      KeywordGroup item = expansion.groups().get(i);
      QueryGroup group = new QueryGroup();
      group.setId(i + 1);
      group.setName(item.name());
      group.setRationale(item.rationale());
      List<String> keywords = new ArrayList<>();
      keywords.addAll(spec.mustInclude());
      keywords.addAll(item.keywords());
      group.setKeywords(keywords);
      group.setTags(new ArrayList<>(item.keywords()));
      groups.add(group);
    }
    return groups;
  }

  private String determinePlanSource(List<QueryGroup> baseline, TagPlanDraft draft) {
    boolean hasBaseline = CollUtil.isNotEmpty(baseline);
    if (draft != null) {
      return hasBaseline ? PlanSources.RULE_DICTIONARY_LLM : PlanSources.LLM_TAG_PLAN;
    }
    return hasBaseline ? PlanSources.RULE_DICTIONARY : PlanSources.FALLBACK;
  }

  private SearchIntent routeIntent(String query, QuerySpec spec) {
    SearchIntent intent = new SearchIntent();
    intent.setRawQuery(query);
    intent.setIntent(query);
    intent.setMood("");
    intent.setSemanticQuery(query);
    intent.setExpandLevel("NONE");
    intent.setFallback(false);
    intent.setTask(spec.task());
    intent.setTaskProbability(spec.taskProbability());
    intent.setPlanSource(PlanSources.ROUTE);

    QueryGroup group = new QueryGroup();
    group.setId(1);
    group.setName("直接检索");
    group.setKeywords(new ArrayList<>(Collections.singletonList(query)));
    group.setRationale("判断为非检索任务，原文直检仅作兜底");
    intent.setGroups(new ArrayList<>(Collections.singletonList(group)));
    log.info("[配图方案] 返回非检索路由 task={} planSource={}", spec.task(), PlanSources.ROUTE);
    return intent;
  }

  private void checkScopePermission(PlanScope scope, User loginUser) {
    if (scope == null || scope.spaceId() == null) {
      return;
    }
    ThrowUtils.throwIf(scope.spaceId() <= 0, ErrorCode.PARAMS_ERROR, "工作区 id 非法");
    if (loginUser == null) {
      throw new BusinessException(ErrorCode.NOT_LOGIN_ERROR, "请先登录后再检索工作区内的图片");
    }
    Space space = spaceService.getById(scope.spaceId());
    ThrowUtils.throwIf(space == null, ErrorCode.NOT_FOUND_ERROR, "工作区不存在");
    List<String> permissions = spaceUserAuthManager.getPermissionList(space, loginUser);
    ThrowUtils.throwIf(!permissions.contains(SpaceUserPermissionConstant.PICTURE_VIEW),
        ErrorCode.NO_AUTH_ERROR, "没有该工作区的查看权限");
  }
}
