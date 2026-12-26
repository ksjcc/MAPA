package com.web.yunpicturebackend.agent.plan;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Date;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.web.yunpicturebackend.Service.PictureService;
import com.web.yunpicturebackend.model.dto.plan.QueryGroup;
import com.web.yunpicturebackend.model.dto.plan.SearchIntent;
import com.web.yunpicturebackend.model.entity.Picture;
import com.web.yunpicturebackend.model.vo.PictureVO;
import com.web.yunpicturebackend.model.vo.assistant.AssistantPlanGroup;

import cn.hutool.core.collection.CollUtil;
import cn.hutool.core.util.StrUtil;
import cn.hutool.json.JSONUtil;
import lombok.extern.slf4j.Slf4j;

/**
 * 配图方案执行器：标签初筛 + 向量/全文兜底 + 已有 AI 字段排序 + 审美策展复评。
 * <p>
 * 不用视觉大模型逐张看图；多模态证据来自图片上传时已经生成的 AI 分析字段。
 * 每组最多展示 4 张；某个方向素材不足 4 张时，先把相近方向合并成更宽的分组再展示，
 * 避免出现一堆每组只有 1~2 张的碎片方向。整个方案最多展示 20 张。
 */
@Slf4j
@Component
public class PlanExecutor {

  private static final int GROUP_DISPLAY_LIMIT = 4;

  /**
   * 整个方案最多展示的图片数。需要保证每组最多 4 张，不能把多组的图片挤到每组不足 4 张。
   */
  private static final int PLAN_DISPLAY_LIMIT = 20;

  /**
   * 直接找图任务：返回所有分组召回结果里得分最高的 3 张。
   */
  private static final int FIND_DISPLAY_LIMIT = 3;

  /**
   * 审美策展 Agent 每组最多评审的候选数，控制大模型调用成本与延迟。
   */
  private static final int CURATION_CANDIDATE_LIMIT = 16;

  private static final int RECALL_TOP_N = 30;

  private static final int TAG_FILTER_LIMIT = 80;

  private static final int KEYWORD_FILTER_LIMIT = 80;

  private static final int MAX_QUERIES_PER_GROUP = 8;

  private static final int RRF_K = 60;

  /**
   * 尾部截断比例：加权覆盖率低于最高覆盖率 80% 的弱匹配不再展示。
   */
  private static final double TAIL_COVERAGE_RATIO = 0.8D;

  private final PictureService pictureService;

  private final CurationJudgeAgent curationJudgeAgent;

  @Autowired
  public PlanExecutor(PictureService pictureService, CurationJudgeAgent curationJudgeAgent) {
    this.pictureService = pictureService;
    this.curationJudgeAgent = curationJudgeAgent;
  }

  /**
   * 供不启动 Spring 的单元测试使用：不启用审美策展评审。
   */
  public PlanExecutor(PictureService pictureService) {
    this(pictureService, null);
  }

  public List<AssistantPlanGroup> execute(SearchIntent intent, PlanScope scope) {
    if (intent == null || CollUtil.isEmpty(intent.getGroups())) {
      log.info("[方案检索] 方案没有分组，跳过检索");
      return Collections.emptyList();
    }
    log.info("[方案检索] 开始执行分组检索 groups={} scope={}",
        intent.getGroups().size(), scope == null || scope.spaceId() == null
            ? "PUBLIC" : "SPACE(" + scope.spaceId() + ")");
    SearchContext context = new SearchContext();
    List<GroupResult> results = new ArrayList<>();
    for (QueryGroup group : intent.getGroups()) {
      if (group == null) {
        continue;
      }
      results.add(retrieveGroup(group, intent, scope, context));
    }
    if (results.isEmpty()) {
      return Collections.emptyList();
    }

    boolean directFind = "FIND".equalsIgnoreCase(StrUtil.trimToEmpty(intent.getTask()));
    if (!directFind) {
      // 素材不够支撑多个方向时，把相近方向合并成更宽的分组，保证每个展示的分组都尽量满 4 张
      results = consolidateGroups(results, intent);
    }
    if (results.isEmpty()) {
      return Collections.emptyList();
    }

    // 每张图只归属得分最高的一个分组，避免跨组重复展示
    List<List<Candidate>> assignedLists = assignOwners(results);

    // 配图方案：每组最多 4 张，按分组轮询分配，保证每个方向都有足够内容
    // 直接找图（FIND）：保留多组召回，但最终只返回所有候选中召回得分最高的 3 张
    List<List<Candidate>> selectedLists = new ArrayList<>();
    for (int i = 0; i < results.size(); i++) {
      selectedLists.add(new ArrayList<>());
    }
    int totalSelected = 0;
    if (directFind) {
      List<RankedCandidate> ranked = new ArrayList<>();
      for (int i = 0; i < assignedLists.size(); i++) {
        for (Candidate candidate : assignedLists.get(i)) {
          ranked.add(new RankedCandidate(i, candidate));
        }
      }
      ranked.sort((left, right) -> compareCandidates(left.candidate(), right.candidate()));
      for (int i = 0; i < Math.min(FIND_DISPLAY_LIMIT, ranked.size()); i++) {
        RankedCandidate item = ranked.get(i);
        selectedLists.get(item.groupIndex()).add(item.candidate());
        totalSelected++;
      }
      log.info("[方案检索] 直接找图按召回得分取 top{}，实际选中={} 张（候选={}）",
          FIND_DISPLAY_LIMIT, totalSelected, ranked.size());
    } else {
      Selection selection = selectRoundRobin(assignedLists);
      selectedLists = selection.selectedLists();
      totalSelected = selection.totalSelected();
    }

    List<Picture> selectedPictures = new ArrayList<>();
    for (List<Candidate> selected : selectedLists) {
      for (Candidate candidate : selected) {
        selectedPictures.add(candidate.picture);
      }
    }
    Map<Long, PictureVO> pictureVOMap = toPictureVOMap(selectedPictures);

    List<AssistantPlanGroup> planGroups = new ArrayList<>();
    for (int i = 0; i < results.size(); i++) {
      QueryGroup queryGroup = results.get(i).group;
      List<Candidate> selected = selectedLists.get(i);
      List<PictureVO> pictures = new ArrayList<>();
      List<Long> pictureIds = new ArrayList<>();
      for (Candidate candidate : selected) {
        log.info("[方案检索] 方向[{}] 选中图片 id={} name={} score={} reason={}",
            i + 1, candidate.picture.getId(), candidate.picture.getName(),
            String.format("%.2f", candidate.score), candidate.matchReason);
        PictureVO pictureVO = pictureVOMap.get(candidate.picture.getId());
        if (pictureVO == null) {
          continue;
        }
        pictureVO.setMatchReason(candidate.matchReason);
        pictures.add(pictureVO);
        pictureIds.add(candidate.picture.getId());
      }
      queryGroup.setPictureIds(pictureIds);
      queryGroup.setCoverage(coverageOf(selected.size(), assignedLists.get(i).size()));

      AssistantPlanGroup planGroup = new AssistantPlanGroup();
      planGroup.setId(queryGroup.getId());
      planGroup.setName(StrUtil.blankToDefault(queryGroup.getName(), "配图方向"));
      planGroup.setRationale(StrUtil.trimToEmpty(queryGroup.getRationale()));
      planGroup.setKeywords(queryGroup.getKeywords() == null
          ? new ArrayList<>()
          : new ArrayList<>(queryGroup.getKeywords()));
      planGroup.setTags(queryGroup.getTags() == null
          ? new ArrayList<>()
          : new ArrayList<>(queryGroup.getTags()));
      planGroup.setCoverage(queryGroup.getCoverage());
      planGroup.setPictures(pictures);
      if (pictures.isEmpty()) {
        // 没有真实图片的方向不返回给前端，避免展示图库里不存在的“虚假配图方向”
        log.info("[方案检索] 方向[{}] name={} 无真实图片，隐藏该方向",
            i + 1, planGroup.getName());
        continue;
      }
      planGroups.add(planGroup);
      log.info("[方案检索] 方向[{}] name={} 归属候选={} 最终选中={} coverage={} pictureIds={}",
          i + 1, planGroup.getName(), assignedLists.get(i).size(),
          pictures.size(), planGroup.getCoverage(), pictureIds);
    }
    log.info("[方案检索] 分组检索完成 groups={} totalSelected={}", planGroups.size(), totalSelected);
    return planGroups;
  }

  /**
   * 多组素材不足时的兜底：把归属素材不足 4 张的分组并入最相近的分组，
   * 直到每个分组都拥有至少 4 张候选，或只剩一个分组。
   * 宁可让分组更宽、更少，也不展示一堆每组只有 1~2 张的碎片方向。
   */
  private List<GroupResult> consolidateGroups(List<GroupResult> results, SearchIntent intent) {
    List<GroupResult> current = new ArrayList<>();
    for (GroupResult result : results) {
      if (result != null && result.group != null && CollUtil.isNotEmpty(result.candidates)) {
        current.add(result);
      }
    }
    if (current.size() <= 1) {
      return current;
    }
    while (current.size() > 1) {
      List<List<Candidate>> assignedLists = assignOwners(current);
      int thinIndex = findUnderfilledGroup(assignedLists);
      if (thinIndex < 0) {
        break;
      }
      int partnerIndex = findMergePartner(current, thinIndex);
      GroupResult merged = mergeGroup(current.get(partnerIndex), current.get(thinIndex), intent);
      log.info("[方案检索] 方向素材不足，合并分组 [{}] {} 张 <- [{}] {} 张 => [{}] {} 张",
          StrUtil.blankToDefault(current.get(partnerIndex).group.getName(), "配图方向"),
          current.get(partnerIndex).candidates.size(),
          StrUtil.blankToDefault(current.get(thinIndex).group.getName(), "配图方向"),
          current.get(thinIndex).candidates.size(),
          StrUtil.blankToDefault(merged.group.getName(), "配图方向"),
          merged.candidates.size());
      List<GroupResult> next = new ArrayList<>();
      for (int i = 0; i < current.size(); i++) {
        if (i == thinIndex) {
          continue;
        }
        next.add(i == partnerIndex ? merged : current.get(i));
      }
      current = next;
    }
    return current;
  }

  /**
   * 每张图只归属得分最高的一个分组，避免跨组重复展示。
   */
  private List<List<Candidate>> assignOwners(List<GroupResult> results) {
    Map<Long, Integer> owner = new HashMap<>();
    Map<Long, Double> bestScores = new HashMap<>();
    for (int i = 0; i < results.size(); i++) {
      for (Candidate candidate : results.get(i).candidates) {
        Long id = candidate.picture.getId();
        if (id == null) {
          continue;
        }
        Double oldScore = bestScores.get(id);
        if (oldScore == null || candidate.score > oldScore) {
          bestScores.put(id, candidate.score);
          owner.put(id, i);
        }
      }
    }
    List<List<Candidate>> assignedLists = new ArrayList<>();
    for (int i = 0; i < results.size(); i++) {
      List<Candidate> assigned = new ArrayList<>();
      for (Candidate candidate : results.get(i).candidates) {
        Long id = candidate.picture.getId();
        if (id != null && Objects.equals(owner.get(id), i)) {
          assigned.add(candidate);
        }
      }
      assigned.sort(PlanExecutor::compareCandidates);
      assignedLists.add(assigned);
    }
    return assignedLists;
  }

  /**
   * 按分组轮询选取：每组最多 4 张，整个方案最多 20 张。
   */
  private Selection selectRoundRobin(List<List<Candidate>> assignedLists) {
    List<List<Candidate>> selectedLists = new ArrayList<>();
    for (int i = 0; i < assignedLists.size(); i++) {
      selectedLists.add(new ArrayList<>());
    }
    int totalSelected = 0;
    for (int round = 0; round < GROUP_DISPLAY_LIMIT && totalSelected < PLAN_DISPLAY_LIMIT; round++) {
      boolean added = false;
      for (int i = 0; i < assignedLists.size() && totalSelected < PLAN_DISPLAY_LIMIT; i++) {
        List<Candidate> assigned = assignedLists.get(i);
        if (round >= assigned.size()) {
          continue;
        }
        selectedLists.get(i).add(assigned.get(round));
        totalSelected++;
        added = true;
      }
      if (!added) {
        break;
      }
    }
    return new Selection(selectedLists, totalSelected);
  }

  private int findUnderfilledGroup(List<List<Candidate>> assignedLists) {
    int thinIndex = -1;
    int smallest = Integer.MAX_VALUE;
    for (int i = 0; i < assignedLists.size(); i++) {
      int size = assignedLists.get(i).size();
      if (size < GROUP_DISPLAY_LIMIT && size < smallest) {
        smallest = size;
        thinIndex = i;
      }
    }
    return thinIndex;
  }

  private int findMergePartner(List<GroupResult> groups, int thinIndex) {
    GroupResult thin = groups.get(thinIndex);
    Set<String> thinTerms = collectGroupTerms(thin.group);
    Set<Long> thinIds = collectCandidateIds(thin);
    int partnerIndex = -1;
    double bestScore = -1D;
    for (int i = 0; i < groups.size(); i++) {
      if (i == thinIndex) {
        continue;
      }
      GroupResult other = groups.get(i);
      Set<String> otherTerms = collectGroupTerms(other.group);
      double termOverlap = thinTerms.stream().filter(otherTerms::contains).count();
      Set<Long> otherIds = collectCandidateIds(other);
      double candidateOverlap = thinIds.stream().filter(otherIds::contains).count();
      double score = termOverlap * 3.0D + candidateOverlap * 2.0D
          + Math.min(GROUP_DISPLAY_LIMIT, other.candidates.size()) * 0.1D;
      if (score > bestScore) {
        bestScore = score;
        partnerIndex = i;
      }
    }
    return partnerIndex;
  }

  private Set<String> collectGroupTerms(QueryGroup group) {
    Set<String> terms = new LinkedHashSet<>();
    if (group == null) {
      return terms;
    }
    addNormalizedTerms(terms, group.getTags());
    addNormalizedTerms(terms, group.getKeywords());
    return terms;
  }

  private void addNormalizedTerms(Set<String> target, List<String> terms) {
    if (terms == null) {
      return;
    }
    for (String term : terms) {
      String normalized = PlanTextUtils.normalize(term);
      if (!normalized.isEmpty()) {
        target.add(normalized);
      }
    }
  }

  private Set<Long> collectCandidateIds(GroupResult result) {
    Set<Long> ids = new LinkedHashSet<>();
    for (Candidate candidate : result.candidates) {
      if (candidate.picture.getId() != null) {
        ids.add(candidate.picture.getId());
      }
    }
    return ids;
  }

  private GroupResult mergeGroup(GroupResult primary, GroupResult secondary, SearchIntent intent) {
    Map<Long, Candidate> mergedById = new LinkedHashMap<>();
    for (Candidate candidate : primary.candidates) {
      mergedById.put(candidate.picture.getId(), candidate);
    }
    for (Candidate candidate : secondary.candidates) {
      Long id = candidate.picture.getId();
      Candidate existing = mergedById.get(id);
      if (existing == null || candidate.score > existing.score) {
        mergedById.put(id, candidate);
      }
    }
    List<Candidate> mergedCandidates = new ArrayList<>(mergedById.values());
    mergedCandidates.sort(PlanExecutor::compareCandidates);

    QueryGroup group = new QueryGroup();
    group.setId(primary.group.getId() != null ? primary.group.getId() : secondary.group.getId());
    group.setName(mergedGroupName(intent, primary.group, secondary.group));
    group.setRationale(mergedGroupRationale(primary.group, secondary.group));
    group.setKeywords(mergeTerms(primary.group.getKeywords(), secondary.group.getKeywords(), 6));
    group.setTags(mergeTerms(primary.group.getTags(), secondary.group.getTags(), 8));
    return new GroupResult(group, mergedCandidates);
  }

  private String mergedGroupName(SearchIntent intent, QueryGroup primary, QueryGroup secondary) {
    String theme = intent == null || intent.getCuration() == null
        ? ""
        : StrUtil.trim(intent.getCuration().theme());
    if (StrUtil.isNotBlank(theme) && !PlanTextUtils.isPlaceholder(theme)) {
      return theme;
    }
    String rawQuery = intent == null ? "" : StrUtil.trim(intent.getRawQuery());
    if (StrUtil.isNotBlank(rawQuery) && rawQuery.length() <= 20) {
      return rawQuery;
    }
    return StrUtil.blankToDefault(primary.getName(),
        StrUtil.blankToDefault(secondary.getName(), "配图方向"));
  }

  private String mergedGroupRationale(QueryGroup primary, QueryGroup secondary) {
    LinkedHashSet<String> parts = new LinkedHashSet<>();
    if (StrUtil.isNotBlank(primary.getRationale())) {
      parts.add(primary.getRationale().trim());
    }
    if (StrUtil.isNotBlank(secondary.getRationale())) {
      parts.add(secondary.getRationale().trim());
    }
    String joined = String.join("；", parts);
    if (joined.isEmpty()) {
      joined = "图库中该方向的素材有限，已将相近方向合并展示";
    }
    return PlanTextUtils.truncate("已合并相近方向以保证素材充足：" + joined, 140);
  }

  private List<String> mergeTerms(List<String> primary, List<String> secondary, int limit) {
    LinkedHashSet<String> merged = new LinkedHashSet<>();
    addTermValues(merged, primary);
    addTermValues(merged, secondary);
    return PlanTextUtils.cleanTerms(new ArrayList<>(merged), limit);
  }

  private void addTermValues(Set<String> target, List<String> terms) {
    if (terms == null) {
      return;
    }
    for (String term : terms) {
      if (StrUtil.isNotBlank(term)) {
        target.add(term.trim());
      }
    }
  }

  private GroupResult retrieveGroup(QueryGroup group, SearchIntent intent, PlanScope scope,
      SearchContext context) {
    String groupLabel = "#" + group.getId() + " " + StrUtil.blankToDefault(group.getName(), "未命名方向");
    List<String> tags = PlanTextUtils.cleanTerms(group.getTags(), 8);
    List<String> keywords = PlanTextUtils.cleanTerms(group.getKeywords(), 6);
    String semanticQuery = StrUtil.blankToDefault(
        StrUtil.trim(intent.getSemanticQuery()), StrUtil.trim(intent.getRawQuery()));
    List<String> sqlKeywords = buildKeywordQueries(keywords, intent, semanticQuery);
    // 规则抽取的核心要素：中心名词必须命中，修饰语用于流行度加权的覆盖率排序
    List<QueryTermExtractor.QueryConcept> concepts =
        QueryTermExtractor.extractConcepts(intent.getRawQuery());
    log.info("[方案检索] 方向{} 关键词={} tags={} semanticQuery={} sqlKeywords={} concepts={}",
        groupLabel, keywords, tags, StrUtil.maxLength(semanticQuery, 200), sqlKeywords, concepts);

    LinkedHashSet<Long> candidateIds = new LinkedHashSet<>();

    // 路1：图库真实标签/场景/主题/分类
    List<Long> tagIds = Collections.emptyList();
    if (!tags.isEmpty() || CollUtil.isNotEmpty(intent.getMustInclude())) {
      tagIds = tagFilterIds(tags, intent, scope);
      candidateIds.addAll(tagIds);
      log.info("[方案检索] 方向{} 标签召回 tags={} mustInclude={} -> {} 张",
          groupLabel, tags, intent.getMustInclude(), tagIds.size());
    } else {
      log.info("[方案检索] 方向{} 无可用标签，跳过标签召回", groupLabel);
    }

    // 路2：自然语言语义查询 → 向量 + 全文（失败时自动降级，不用整句 LIKE 兜底）
    Map<Long, Double> recallScores = recallIds(
        StrUtil.isBlank(semanticQuery) ? Collections.emptyList()
            : Collections.singletonList(semanticQuery),
        scope, context);
    candidateIds.addAll(recallScores.keySet());
    log.info("[方案检索] 方向{} 向量/全文召回 semanticQuery={} semanticAvailable={} -> {} 张",
        groupLabel, StrUtil.maxLength(semanticQuery, 200), context.semanticAvailable, recallScores.size());

    // 路3：规则核心要素中心词 AND 召回，比 OR 关键词精确得多
    if (CollUtil.isNotEmpty(concepts)) {
      List<Long> conceptIds = conceptFilterIds(concepts, intent, scope);
      candidateIds.addAll(conceptIds);
      log.info("[方案检索] 方向{} 要素召回 concepts={} -> {} 张",
          groupLabel, concepts, conceptIds.size());
    }

    // 路4：LLM 提取的短关键词 → 多字段 OR 匹配（不再使用整句 LIKE）
    List<Long> keywordIds = keywordFilterIds(sqlKeywords, intent, scope);
    candidateIds.addAll(keywordIds);
    log.info("[方案检索] 方向{} 关键词召回 sqlKeywords={} -> {} 张",
        groupLabel, sqlKeywords, keywordIds.size());

    double maxRecall = 0D;
    for (Double score : recallScores.values()) {
      if (score != null && score > maxRecall) {
        maxRecall = score;
      }
    }

    List<Picture> pictures = loadByIds(candidateIds);
    List<Picture> gatedPictures = new ArrayList<>();
    int conceptFiltered = 0;
    int hardConstraintFiltered = 0;
    for (Picture picture : pictures) {
      if (!PlanScopeSupport.matches(picture, scope)) {
        continue;
      }
      if (!matchesConcepts(picture, concepts)) {
        conceptFiltered++;
        continue;
      }
      if (!matchesHardConstraints(picture, intent)) {
        hardConstraintFiltered++;
        continue;
      }
      gatedPictures.add(picture);
    }

    // 流行度加权：按候选池里的文档频率计算每个要素词的 IDF，高频通用词自动降权
    Map<String, Double> termWeights = computeTermWeights(gatedPictures, concepts);
    Map<Long, Double> coverageById = new HashMap<>();
    double maxCoverage = 0D;
    for (Picture picture : gatedPictures) {
      double coverage = conceptCoverage(picture, concepts, termWeights);
      coverageById.put(picture.getId(), coverage);
      if (coverage > maxCoverage) {
        maxCoverage = coverage;
      }
    }

    List<Candidate> candidates = new ArrayList<>();
    int tailFiltered = 0;
    double cutoff = maxCoverage * TAIL_COVERAGE_RATIO;
    for (Picture picture : gatedPictures) {
      double coverage = coverageById.getOrDefault(picture.getId(), 0D);
      // 尾部截断：只命中中心词、明显缺少修饰语的弱匹配不再展示
      if (CollUtil.isNotEmpty(concepts) && maxCoverage > 0D && coverage < cutoff) {
        tailFiltered++;
        continue;
      }
      double recallScore = maxRecall <= 0D
          ? 0D
          : recallScores.getOrDefault(picture.getId(), 0D) / maxRecall;
      candidates.add(scoreCandidate(picture, group, intent, recallScore, coverage));
    }
    candidates.sort(PlanExecutor::compareCandidates);
    candidates = curateCandidates(intent, group, candidates);
    log.info("[方案检索] 方向{} 候选加载={} 要素过滤掉={} 硬约束过滤掉={} 尾部截断={} 最终候选={} Top候选={}",
        groupLabel, pictures.size(), conceptFiltered, hardConstraintFiltered, tailFiltered,
        candidates.size(), briefCandidates(candidates, 3));
    return new GroupResult(group, candidates);
  }

  /**
   * 审美策展 Agent 复评：只评审当前规则得分最高的少量候选，
   * 主题契合度过低或 keep=false 的图片会被剔除；模型失败时回退原规则排序。
   */
  private List<Candidate> curateCandidates(SearchIntent intent, QueryGroup group,
      List<Candidate> candidates) {
    if (curationJudgeAgent == null || candidates == null || candidates.isEmpty()) {
      return candidates;
    }
    int limit = Math.min(CURATION_CANDIDATE_LIMIT, candidates.size());
    List<Candidate> shortlist = new ArrayList<>(candidates.subList(0, limit));
    List<CurationCandidate> payload = new ArrayList<>();
    for (Candidate candidate : shortlist) {
      Picture picture = candidate.picture;
      String description = StrUtil.blankToDefault(
          StrUtil.trim(picture.getAiDescription()), StrUtil.trim(picture.getIntroduction()));
      payload.add(new CurationCandidate(
          picture.getId(),
          picture.getName(),
          description,
          picture.getTags(),
          picture.getAiTags(),
          picture.getAiColors(),
          picture.getAiTheme(),
          picture.getAiScene(),
          picture.getPicColor(),
          candidate.matchReason));
    }
    Map<Long, CurationJudgeAgent.CurationVerdict> verdicts =
        curationJudgeAgent.judge(intent, group, payload);
    if (verdicts == null || verdicts.isEmpty()) {
      return candidates;
    }
    List<Candidate> curated = new ArrayList<>();
    for (Candidate candidate : shortlist) {
      Long id = candidate.picture.getId();
      CurationJudgeAgent.CurationVerdict verdict = id == null ? null : verdicts.get(id);
      // 模型漏评的候选不要直接丢弃：它仍按原规则分参与排序，保证每组能尽量凑齐 4 张
      if (verdict == null) {
        curated.add(candidate);
        continue;
      }
      // 以主题契合度作为硬淘汰条件；keep=false 但主题契合度 >=2 的图片只降权不丢弃，
      // 避免大模型过于保守导致每组只剩 1 张。
      if (verdict.themeFit() < 2) {
        continue;
      }
      double judgeScore = verdict.themeFit() * 10.0
          + verdict.aesthetic() * 6.0
          + verdict.groupFit() * 4.0;
      if (!verdict.keep()) {
        judgeScore -= 10.0;
      }
      String reason = candidate.matchReason;
      if (StrUtil.isNotBlank(verdict.reason())) {
        reason = PlanTextUtils.truncate(reason + "；审美策展：" + verdict.reason(), 120);
      }
      curated.add(new Candidate(candidate.picture, candidate.score + judgeScore * 2.0,
          candidate.recallScore, reason));
    }
    curated.sort(PlanExecutor::compareCandidates);
    log.info("[审美策展] group={} 短名单={} 评审={} 保留={}",
        group.getName(), shortlist.size(), verdicts.size(), curated.size());
    return curated;
  }

  /**
   * 通用要素门禁：每个要素的中心名词都必须出现在图片素材文本中。
   * <p>
   * 例如「绿色的篮子里面有苹果」要求同时出现 篮子、苹果；
   * 只命中「绿色」的绿色动物会在这一步被过滤掉。这里不枚举颜色或物体类别。
   */
  private boolean matchesConcepts(Picture picture, List<QueryTermExtractor.QueryConcept> concepts) {
    if (CollUtil.isEmpty(concepts)) {
      return true;
    }
    String material = buildMaterial(picture);
    for (QueryTermExtractor.QueryConcept concept : concepts) {
      if (!PlanTextUtils.contains(material, concept.head())) {
        return false;
      }
    }
    return true;
  }

  /**
   * 类型无关的流行度加权：候选池里出现越频繁的词权重越低（IDF），
   * 稀有词（区分性强的中心词/修饰语）权重更高。
   */
  private Map<String, Double> computeTermWeights(List<Picture> pictures,
      List<QueryTermExtractor.QueryConcept> concepts) {
    Map<String, Double> weights = new HashMap<>();
    if (CollUtil.isEmpty(pictures) || CollUtil.isEmpty(concepts)) {
      return weights;
    }
    Map<String, String> terms = new LinkedHashMap<>();
    for (QueryTermExtractor.QueryConcept concept : concepts) {
      String headKey = PlanTextUtils.normalize(concept.head());
      if (!headKey.isEmpty()) {
        terms.putIfAbsent(headKey, concept.head());
      }
      for (String modifier : concept.modifiers()) {
        String key = PlanTextUtils.normalize(modifier);
        if (!key.isEmpty()) {
          terms.putIfAbsent(key, modifier);
        }
      }
    }
    if (terms.isEmpty()) {
      return weights;
    }
    int documentCount = pictures.size();
    for (Map.Entry<String, String> entry : terms.entrySet()) {
      int documentFrequency = 0;
      for (Picture picture : pictures) {
        if (PlanTextUtils.contains(buildMaterial(picture), entry.getValue())) {
          documentFrequency++;
        }
      }
      double idf = Math.log((documentCount + 1.0D) / (documentFrequency + 1.0D)) + 1.0D;
      weights.put(entry.getKey(), idf);
    }
    return weights;
  }

  /**
   * 要素加权覆盖率 = 命中的要素词权重之和 / 全部要素词权重之和。
   * 权重来自候选池文档频率（IDF），与具体词义无关。
   */
  private double conceptCoverage(Picture picture, List<QueryTermExtractor.QueryConcept> concepts,
      Map<String, Double> termWeights) {
    if (CollUtil.isEmpty(concepts) || CollUtil.isEmpty(termWeights)) {
      return 0D;
    }
    String material = buildMaterial(picture);
    double total = 0D;
    double matched = 0D;
    Set<String> seen = new LinkedHashSet<>();
    for (QueryTermExtractor.QueryConcept concept : concepts) {
      String headKey = PlanTextUtils.normalize(concept.head());
      if (!headKey.isEmpty() && seen.add(headKey)) {
        double weight = termWeights.getOrDefault(headKey, 0D);
        total += weight;
        if (PlanTextUtils.contains(material, concept.head())) {
          matched += weight;
        }
      }
      for (String modifier : concept.modifiers()) {
        String key = PlanTextUtils.normalize(modifier);
        if (key.isEmpty() || !seen.add(key)) {
          continue;
        }
        double weight = termWeights.getOrDefault(key, 0D);
        total += weight;
        if (PlanTextUtils.contains(material, modifier)) {
          matched += weight;
        }
      }
    }
    return total <= 0D ? 0D : matched / total;
  }

  private List<Long> conceptFilterIds(List<QueryTermExtractor.QueryConcept> concepts,
      SearchIntent intent, PlanScope scope) {
    if (CollUtil.isEmpty(concepts)) {
      return Collections.emptyList();
    }
    try {
      LambdaQueryWrapper<Picture> wrapper = new LambdaQueryWrapper<>();
      wrapper.select(Picture::getId);
      PlanScopeSupport.applyScope(wrapper, scope);
      addMustIncludeConditions(wrapper, intent.getMustInclude());
      addMustExcludeConditions(wrapper, intent.getMustExclude());
      for (QueryTermExtractor.QueryConcept concept : concepts) {
        addMaterialContainsCondition(wrapper, concept.head());
      }
      wrapper.last("LIMIT " + KEYWORD_FILTER_LIMIT);
      return extractIds(pictureService.list(wrapper));
    } catch (Exception e) {
      log.warn("[方案检索] 要素召回失败 concepts={} error={}", concepts, e.getMessage());
      return Collections.emptyList();
    }
  }

  private void addMaterialContainsCondition(LambdaQueryWrapper<Picture> wrapper, String term) {
    String value = StrUtil.trim(term);
    if (value.isEmpty()) {
      return;
    }
    wrapper.and(w -> w.like(Picture::getName, value)
        .or().like(Picture::getIntroduction, value)
        .or().like(Picture::getCategory, value)
        .or().like(Picture::getTags, value)
        .or().like(Picture::getAiTags, value)
        .or().like(Picture::getAiColors, value)
        .or().like(Picture::getAiDescription, value)
        .or().like(Picture::getAiTheme, value)
        .or().like(Picture::getAiScene, value)
        .or().like(Picture::getAiOcrText, value));
  }

  private String briefCandidates(List<Candidate> candidates, int limit) {
    StringBuilder brief = new StringBuilder();
    int count = 0;
    for (Candidate candidate : candidates) {
      if (count++ >= limit) {
        break;
      }
      if (brief.length() > 0) {
        brief.append(", ");
      }
      brief.append(candidate.picture.getId())
          .append("(score=").append(String.format("%.2f", candidate.score)).append(")");
    }
    return brief.toString();
  }

  private List<String> buildKeywordQueries(List<String> keywords, SearchIntent intent,
      String semanticQuery) {
    LinkedHashSet<String> terms = new LinkedHashSet<>();
    if (CollUtil.isNotEmpty(intent.getMustInclude())) {
      terms.addAll(intent.getMustInclude());
    }
    if (CollUtil.isNotEmpty(keywords)) {
      terms.addAll(keywords);
    }
    // 方案没有给出可用短词（模型失败/只返回 semanticQuery）时，规则拆词兜底
    terms.addAll(QueryTermExtractor.extract(semanticQuery));
    terms.addAll(QueryTermExtractor.extract(intent.getRawQuery()));
    // 整句自然语言只允许走 semanticQuery；SQL 关键词必须经过短词校验
    return terms.stream()
        .filter(term -> PlanTextUtils.isUsableSqlKeyword(term, intent.getRawQuery()))
        .map(String::trim)
        .filter(term -> !term.isEmpty())
        .distinct()
        .limit(MAX_QUERIES_PER_GROUP)
        .toList();
  }

  private List<Long> keywordFilterIds(List<String> keywords, SearchIntent intent, PlanScope scope) {
    if (CollUtil.isEmpty(keywords)) {
      return Collections.emptyList();
    }
    try {
      LambdaQueryWrapper<Picture> wrapper = new LambdaQueryWrapper<>();
      wrapper.select(Picture::getId);
      PlanScopeSupport.applyScope(wrapper, scope);
      addMustIncludeConditions(wrapper, intent.getMustInclude());
      addMustExcludeConditions(wrapper, intent.getMustExclude());
      addAnyKeywordCondition(wrapper, keywords);
      wrapper.last("LIMIT " + KEYWORD_FILTER_LIMIT);
      return extractIds(pictureService.list(wrapper));
    } catch (Exception e) {
      log.warn("[方案检索] 关键词召回失败 keywords={} error={}", keywords, e.getMessage());
      return Collections.emptyList();
    }
  }

  private void addAnyKeywordCondition(LambdaQueryWrapper<Picture> wrapper, List<String> keywords) {
    wrapper.and(w -> {
      for (int i = 0; i < keywords.size(); i++) {
        String keyword = keywords.get(i);
        if (i > 0) {
          w.or();
        }
        w.nested(q -> q.like(Picture::getName, keyword)
            .or().like(Picture::getIntroduction, keyword)
            .or().like(Picture::getCategory, keyword)
            .or().like(Picture::getTags, keyword)
            .or().like(Picture::getAiTags, keyword)
            .or().like(Picture::getAiColors, keyword)
            .or().like(Picture::getAiScene, keyword)
            .or().like(Picture::getAiTheme, keyword)
            .or().like(Picture::getAiDescription, keyword)
            .or().like(Picture::getAiOcrText, keyword));
      }
    });
  }

  private List<Long> tagFilterIds(List<String> tags, SearchIntent intent, PlanScope scope) {
    try {
      LambdaQueryWrapper<Picture> wrapper = new LambdaQueryWrapper<>();
      wrapper.select(Picture::getId);
      PlanScopeSupport.applyScope(wrapper, scope);
      addMustIncludeConditions(wrapper, intent.getMustInclude());
      addMustExcludeConditions(wrapper, intent.getMustExclude());
      if (CollUtil.isNotEmpty(tags)) {
        addAnyTagCondition(wrapper, tags);
      }
      wrapper.last("LIMIT " + TAG_FILTER_LIMIT);
      return extractIds(pictureService.list(wrapper));
    } catch (Exception e) {
      log.warn("标签初筛失败，改用向量/文本召回，tags={}", tags, e);
      return Collections.emptyList();
    }
  }

  private void addAnyTagCondition(LambdaQueryWrapper<Picture> wrapper, List<String> tags) {
    wrapper.and(w -> {
      for (int i = 0; i < tags.size(); i++) {
        String tag = tags.get(i);
        String quoted = JSONUtil.toJsonStr(tag);
        if (i > 0) {
          w.or();
        }
        w.nested(q -> q.like(Picture::getTags, quoted)
            .or().like(Picture::getAiTags, quoted)
            .or().like(Picture::getAiColors, quoted)
            .or().like(Picture::getAiScene, tag)
            .or().like(Picture::getAiTheme, tag)
            .or().like(Picture::getCategory, tag)
            .or().like(Picture::getAiDescription, tag)
            .or().like(Picture::getAiOcrText, tag)
            .or().like(Picture::getName, tag));
      }
    });
  }

  private void addMustIncludeConditions(LambdaQueryWrapper<Picture> wrapper, List<String> terms) {
    if (CollUtil.isEmpty(terms)) {
      return;
    }
    for (String term : terms) {
      if (StrUtil.isBlank(term)) {
        continue;
      }
      String value = term.trim();
      wrapper.and(w -> w.like(Picture::getName, value)
          .or().like(Picture::getIntroduction, value)
          .or().like(Picture::getCategory, value)
          .or().like(Picture::getTags, value)
          .or().like(Picture::getAiTags, value)
          .or().like(Picture::getAiDescription, value)
          .or().like(Picture::getAiTheme, value)
          .or().like(Picture::getAiScene, value)
          .or().like(Picture::getAiOcrText, value));
    }
  }

  private void addMustExcludeConditions(LambdaQueryWrapper<Picture> wrapper, List<String> terms) {
    if (CollUtil.isEmpty(terms)) {
      return;
    }
    for (String term : terms) {
      if (StrUtil.isBlank(term)) {
        continue;
      }
      String value = term.trim();
      wrapper.not(w -> w.like(Picture::getName, value)
          .or().like(Picture::getIntroduction, value)
          .or().like(Picture::getCategory, value)
          .or().like(Picture::getTags, value)
          .or().like(Picture::getAiTags, value)
          .or().like(Picture::getAiDescription, value)
          .or().like(Picture::getAiTheme, value)
          .or().like(Picture::getAiScene, value)
          .or().like(Picture::getAiOcrText, value)
          .or().like(Picture::getAiColors, value));
    }
  }

  /**
   * 复用现有「向量语义 + 全文」RRF 召回；任一环节不可用时静默停用语义路，
   * 本次请求剩余分组直接走标签/文本兜底。
   */
  private Map<Long, Double> recallIds(List<String> queries, PlanScope scope, SearchContext context) {
    if (!context.semanticAvailable || CollUtil.isEmpty(queries)) {
      log.debug("[方案检索] 跳过语义召回 semanticAvailable={} queries={}",
          context.semanticAvailable, queries);
      return Collections.emptyMap();
    }
    Map<Long, Double> scores = new HashMap<>();
    for (String query : queries) {
      List<Long> ids;
      try {
        ids = pictureService.searchIds(query, RECALL_TOP_N, scope);
      } catch (Exception e) {
        context.semanticAvailable = false;
        log.warn("[方案检索] 语义召回失败，query={}，本次改用标签/文本兜底: {}", query, e.getMessage());
        return scores;
      }
      log.debug("[方案检索] 语义召回 query={} -> {} 张", query, ids == null ? 0 : ids.size());
      if (CollUtil.isEmpty(ids)) {
        continue;
      }
      int rank = 1;
      for (Long id : new LinkedHashSet<>(ids)) {
        if (id == null) {
          continue;
        }
        scores.merge(id, 1.0 / (RRF_K + rank), Double::sum);
        rank++;
      }
    }
    return scores;
  }

  private List<Long> extractIds(List<Picture> pictures) {
    if (CollUtil.isEmpty(pictures)) {
      return Collections.emptyList();
    }
    List<Long> ids = new ArrayList<>();
    for (Picture picture : pictures) {
      if (picture != null && picture.getId() != null) {
        ids.add(picture.getId());
      }
    }
    return ids;
  }

  private List<Picture> loadByIds(Set<Long> ids) {
    if (CollUtil.isEmpty(ids)) {
      return Collections.emptyList();
    }
    List<Picture> pictures = pictureService.listByIds(ids);
    if (CollUtil.isEmpty(pictures)) {
      return Collections.emptyList();
    }
    Map<Long, Picture> pictureMap = new HashMap<>();
    for (Picture picture : pictures) {
      if (picture != null && picture.getId() != null) {
        pictureMap.put(picture.getId(), picture);
      }
    }
    List<Picture> ordered = new ArrayList<>();
    for (Long id : ids) {
      Picture picture = pictureMap.get(id);
      if (picture != null) {
        ordered.add(picture);
      }
    }
    return ordered;
  }

  private boolean matchesHardConstraints(Picture picture, SearchIntent intent) {
    String material = buildMaterial(picture);
    if (CollUtil.isNotEmpty(intent.getMustInclude())) {
      for (String term : intent.getMustInclude()) {
        if (StrUtil.isBlank(term)) {
          continue;
        }
        if (!PlanTextUtils.contains(material, term)) {
          return false;
        }
      }
    }
    if (CollUtil.isNotEmpty(intent.getMustExclude())) {
      for (String term : intent.getMustExclude()) {
        if (StrUtil.isBlank(term)) {
          continue;
        }
        if (PlanTextUtils.contains(material, term)) {
          return false;
        }
      }
    }
    return true;
  }

  private String buildMaterial(Picture picture) {
    return String.join(" ",
        StrUtil.nullToEmpty(picture.getName()),
        StrUtil.nullToEmpty(picture.getIntroduction()),
        StrUtil.nullToEmpty(picture.getCategory()),
        StrUtil.nullToEmpty(picture.getTags()),
        StrUtil.nullToEmpty(picture.getAiTags()),
        StrUtil.nullToEmpty(picture.getAiDescription()),
        StrUtil.nullToEmpty(picture.getAiTheme()),
        StrUtil.nullToEmpty(picture.getAiScene()),
        StrUtil.nullToEmpty(picture.getAiOcrText()),
        StrUtil.nullToEmpty(picture.getAiColors()));
  }

  private Candidate scoreCandidate(Picture picture, QueryGroup group, SearchIntent intent,
      double recallScore, double conceptCoverage) {
    TermMatch tagMatch = matchTerms(picture, group.getTags());
    TermMatch keywordMatch = matchTerms(picture, group.getKeywords());
    int mustIncludeHits = 0;
    String material = buildMaterial(picture);
    if (CollUtil.isNotEmpty(intent.getMustInclude())) {
      for (String term : intent.getMustInclude()) {
        if (PlanTextUtils.contains(material, term)) {
          mustIncludeHits++;
        }
      }
    }
    double score = tagMatch.strong.size() * 8.0
        + tagMatch.weak.size() * 3.0
        + keywordMatch.strong.size() * 5.0
        + keywordMatch.weak.size() * 1.5
        + mustIncludeHits * 12.0
        + recallScore * 6.0
        + conceptCoverage * 15.0
        + aiFieldBonus(picture);
    return new Candidate(picture, score, recallScore,
        buildReason(picture, group, tagMatch, keywordMatch));
  }

  private TermMatch matchTerms(Picture picture, List<String> terms) {
    List<String> strong = new ArrayList<>();
    List<String> weak = new ArrayList<>();
    if (CollUtil.isEmpty(terms)) {
      return new TermMatch(strong, weak);
    }
    Set<String> tagSet = new LinkedHashSet<>();
    for (String tag : PlanTextUtils.parseTags(picture.getTags())) {
      tagSet.add(PlanTextUtils.normalize(tag));
    }
    for (String tag : PlanTextUtils.parseTags(picture.getAiTags())) {
      tagSet.add(PlanTextUtils.normalize(tag));
    }
    for (String color : PlanTextUtils.parseTags(picture.getAiColors())) {
      tagSet.add(PlanTextUtils.normalize(color));
    }
    String structured = PlanTextUtils.normalize(String.join(" ",
        StrUtil.nullToEmpty(picture.getAiScene()),
        StrUtil.nullToEmpty(picture.getAiTheme()),
        StrUtil.nullToEmpty(picture.getCategory())));
    String descriptive = PlanTextUtils.normalize(String.join(" ",
        StrUtil.nullToEmpty(picture.getAiDescription()),
        StrUtil.nullToEmpty(picture.getAiOcrText()),
        StrUtil.nullToEmpty(picture.getName()),
        StrUtil.nullToEmpty(picture.getIntroduction())));

    Set<String> seen = new LinkedHashSet<>();
    for (String term : terms) {
      String cleaned = PlanTextUtils.cleanTerm(term);
      if (cleaned == null) {
        continue;
      }
      String normalized = PlanTextUtils.normalize(cleaned);
      if (!seen.add(normalized)) {
        continue;
      }
      boolean strongMatch = tagSet.stream()
          .anyMatch(tag -> !tag.isEmpty()
              && (tag.equals(normalized) || tag.contains(normalized) || normalized.contains(tag)));
      if (!strongMatch) {
        strongMatch = structured.contains(normalized);
      }
      if (strongMatch) {
        strong.add(cleaned);
      } else if (descriptive.contains(normalized)) {
        weak.add(cleaned);
      }
    }
    return new TermMatch(strong, weak);
  }

  private String buildReason(Picture picture, QueryGroup group, TermMatch tagMatch, TermMatch keywordMatch) {
    LinkedHashSet<String> matched = new LinkedHashSet<>();
    matched.addAll(tagMatch.strong);
    matched.addAll(keywordMatch.strong);
    matched.addAll(tagMatch.weak);
    matched.addAll(keywordMatch.weak);

    List<String> parts = new ArrayList<>();
    if (!matched.isEmpty()) {
      parts.add("命中：" + String.join("、", matched.stream().limit(4).toList()));
    }
    String aiDescription = StrUtil.trim(picture.getAiDescription());
    if (StrUtil.isNotBlank(aiDescription)) {
      parts.add("AI 识别：" + PlanTextUtils.truncate(aiDescription, 36));
    } else {
      String sceneTheme = StrUtil.blankToDefault(
          StrUtil.trim(picture.getAiScene()), StrUtil.trim(picture.getAiTheme()));
      if (StrUtil.isNotBlank(sceneTheme)) {
        parts.add("AI 识别：" + PlanTextUtils.truncate(sceneTheme, 36));
      }
    }
    if (parts.isEmpty()) {
      return "与「" + StrUtil.blankToDefault(group.getName(), "当前方向") + "」方向相关";
    }
    return PlanTextUtils.truncate(String.join("；", parts), 90);
  }

  private double aiFieldBonus(Picture picture) {
    double bonus = 0D;
    if (StrUtil.isNotBlank(picture.getAiDescription())) {
      bonus += 0.5D;
    }
    if (CollUtil.isNotEmpty(PlanTextUtils.parseTags(picture.getAiTags()))) {
      bonus += 0.5D;
    }
    if (StrUtil.isNotBlank(picture.getAiScene()) || StrUtil.isNotBlank(picture.getAiTheme())) {
      bonus += 0.5D;
    }
    if (StrUtil.isNotBlank(picture.getAiOcrText())) {
      bonus += 0.25D;
    }
    return bonus;
  }

  private String coverageOf(int selectedCount, int availableCount) {
    if (selectedCount == 0) {
      return "未找到匹配素材";
    }
    return availableCount >= GROUP_DISPLAY_LIMIT ? "素材充足" : "素材较少，已展示全部可用结果";
  }

  private Map<Long, PictureVO> toPictureVOMap(List<Picture> pictures) {
    Map<Long, PictureVO> result = new HashMap<>();
    if (CollUtil.isEmpty(pictures)) {
      return result;
    }
    List<Picture> distinct = new ArrayList<>();
    Set<Long> seen = new LinkedHashSet<>();
    for (Picture picture : pictures) {
      if (picture != null && picture.getId() != null && seen.add(picture.getId())) {
        distinct.add(picture);
      }
    }
    Page<Picture> picturePage = new Page<>(1, distinct.size(), distinct.size());
    picturePage.setRecords(distinct);
    Page<PictureVO> voPage = pictureService.getPictureVOPage(picturePage, null);
    if (voPage != null && voPage.getRecords() != null) {
      for (PictureVO pictureVO : voPage.getRecords()) {
        if (pictureVO != null && pictureVO.getId() != null) {
          result.put(pictureVO.getId(), pictureVO);
        }
      }
    }
    return result;
  }

  private static int compareCandidates(Candidate left, Candidate right) {
    int compare = Double.compare(right.score, left.score);
    if (compare != 0) {
      return compare;
    }
    compare = Double.compare(right.recallScore, left.recallScore);
    if (compare != 0) {
      return compare;
    }
    Date leftTime = left.picture.getCreateTime();
    Date rightTime = right.picture.getCreateTime();
    if (leftTime != null && rightTime != null) {
      compare = rightTime.compareTo(leftTime);
      if (compare != 0) {
        return compare;
      }
    } else if (leftTime != null) {
      return -1;
    } else if (rightTime != null) {
      return 1;
    }
    Long leftId = left.picture.getId();
    Long rightId = right.picture.getId();
    return Long.compare(rightId == null ? 0L : rightId, leftId == null ? 0L : leftId);
  }

  private record RankedCandidate(int groupIndex, Candidate candidate) {
  }

  private record Selection(List<List<Candidate>> selectedLists, int totalSelected) {
  }

  private static final class SearchContext {
    private boolean semanticAvailable = true;
  }

  private static final class GroupResult {
    private final QueryGroup group;
    private final List<Candidate> candidates;

    private GroupResult(QueryGroup group, List<Candidate> candidates) {
      this.group = group;
      this.candidates = candidates;
    }
  }

  private static final class Candidate {
    private final Picture picture;
    private final double score;
    private final double recallScore;
    private final String matchReason;

    private Candidate(Picture picture, double score, double recallScore, String matchReason) {
      this.picture = picture;
      this.score = score;
      this.recallScore = recallScore;
      this.matchReason = matchReason;
    }
  }

  private record TermMatch(List<String> strong, List<String> weak) {
  }
}
