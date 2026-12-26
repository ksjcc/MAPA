package com.web.yunpicturebackend.Service.impl;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import javax.servlet.http.HttpServletRequest;

import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.web.yunpicturebackend.Service.ArchiveExecutorService;
import com.web.yunpicturebackend.Service.AssistantService;
import com.web.yunpicturebackend.Service.PicturePlanService;
import com.web.yunpicturebackend.Service.PictureService;
import com.web.yunpicturebackend.Service.SpaceService;
import com.web.yunpicturebackend.Service.UserService;
import com.web.yunpicturebackend.agent.archive.ArchiveClassificationAgent;
import com.web.yunpicturebackend.agent.archive.ArchiveProposalDraft;
import com.web.yunpicturebackend.agent.archive.ArchiveProposalStore;
import com.web.yunpicturebackend.agent.jev.IntentTaxonomy;
import com.web.yunpicturebackend.agent.plan.PlanScope;
import com.web.yunpicturebackend.exception.BusinessException;
import com.web.yunpicturebackend.exception.ErrorCode;
import com.web.yunpicturebackend.exception.ThrowUtils;
import com.web.yunpicturebackend.manager.auth.SpaceUserAuthManager;
import com.web.yunpicturebackend.manager.auth.model.SpaceUserPermissionConstant;
import com.web.yunpicturebackend.model.dto.archive.ArchiveExecutionResult;
import com.web.yunpicturebackend.model.dto.archive.ArchivePictureRecord;
import com.web.yunpicturebackend.model.dto.archive.ArchiveResult;
import com.web.yunpicturebackend.model.dto.archive.PictureArchiveCandidate;
import com.web.yunpicturebackend.model.dto.assistant.ArchiveConfirmRequest;
import com.web.yunpicturebackend.model.dto.assistant.AssistantChatRequest;
import com.web.yunpicturebackend.model.dto.plan.SearchIntent;
import com.web.yunpicturebackend.model.entity.Picture;
import com.web.yunpicturebackend.model.entity.Space;
import com.web.yunpicturebackend.model.entity.User;
import com.web.yunpicturebackend.model.vo.assistant.ArchiveProposalItemVO;
import com.web.yunpicturebackend.model.vo.assistant.ArchiveProposalVO;
import com.web.yunpicturebackend.model.vo.assistant.AssistantChatResponse;
import com.web.yunpicturebackend.model.vo.assistant.AssistantPlanGroup;

import cn.hutool.core.collection.CollUtil;
import cn.hutool.core.util.StrUtil;
import cn.hutool.json.JSONUtil;
import dev.langchain4j.data.message.UserMessage;
import dev.langchain4j.model.chat.ChatLanguageModel;
import lombok.extern.slf4j.Slf4j;

/**
 * 配图灵感助手统一实现。
 * <p>
 * 找图配方案委托给 {@link PicturePlanService}（规则/词典骨架 + 文本标签方案 + 标签初筛 +
 * 向量兜底 + 已有 AI 字段排序）；本类负责任务路由、整理方案确认流和闲聊。
 */
@Slf4j
@Service
public class AssistantServiceImpl implements AssistantService {

  /**
   * 归档方案有效期：30 分钟
   */
  private static final long ARCHIVE_PROPOSAL_TTL_MS = 30 * 60 * 1000L;

  private final PicturePlanService picturePlanService;

  private final PictureService pictureService;

  private final UserService userService;

  private final SpaceService spaceService;

  private final SpaceUserAuthManager spaceUserAuthManager;

  private final ArchiveClassificationAgent archiveClassificationAgent;

  private final ArchiveProposalStore archiveProposalStore;

  private final ArchiveExecutorService archiveExecutorService;

  private final ChatLanguageModel chatLanguageModel;

  public AssistantServiceImpl(
      PicturePlanService picturePlanService,
      PictureService pictureService,
      UserService userService,
      SpaceService spaceService,
      SpaceUserAuthManager spaceUserAuthManager,
      ArchiveClassificationAgent archiveClassificationAgent,
      ArchiveProposalStore archiveProposalStore,
      ArchiveExecutorService archiveExecutorService,
      @Qualifier("agentChatModel") ChatLanguageModel chatLanguageModel) {
    this.picturePlanService = picturePlanService;
    this.pictureService = pictureService;
    this.userService = userService;
    this.spaceService = spaceService;
    this.spaceUserAuthManager = spaceUserAuthManager;
    this.archiveClassificationAgent = archiveClassificationAgent;
    this.archiveProposalStore = archiveProposalStore;
    this.archiveExecutorService = archiveExecutorService;
    this.chatLanguageModel = chatLanguageModel;
  }

  @Override
  public AssistantChatResponse chat(AssistantChatRequest request, HttpServletRequest httpRequest) {
    ThrowUtils.throwIf(request == null || StrUtil.isBlank(request.getQuery()),
        ErrorCode.PARAMS_ERROR, "请先描述你的需求");
    String query = request.getQuery().trim();
    User loginUser = tryGetLoginUser(httpRequest);
    Long spaceId = request.getSpaceId();
    PlanScope scope = spaceId == null ? PlanScope.publicScope() : PlanScope.ofSpace(spaceId);
    log.info("[助手] 收到消息 query={} spaceId={} userId={}",
        StrUtil.maxLength(query, 200), spaceId, loginUser == null ? null : loginUser.getId());

    SearchIntent intent = picturePlanService.plan(query, scope, loginUser);
    String task = resolveTask(intent);
    // 终端日志明确输出意图识别分类，便于观察助手把这句话判成了什么
    log.info("[意图识别] 分类={}({}) 原始判定={}({}) 置信度={} 方案来源={} 消息={}",
        taskLabel(task), task,
        taskLabel(intent.getTask()), intent.getTask(),
        intent.getTaskProbability(), intent.getPlanSource(),
        StrUtil.maxLength(query, 200));
    log.info("[助手] 方案路由 task={} planSource={} groups={} mustInclude={} mustExclude={}",
        task, intent.getPlanSource(),
        intent.getGroups() == null ? 0 : intent.getGroups().size(),
        intent.getMustInclude(), intent.getMustExclude());

    AssistantChatResponse response = new AssistantChatResponse();
    response.setTask(task);
    response.setTaskProbability(intent.getTaskProbability());
    response.setPlanSource(intent.getPlanSource());
    response.setIntent(intent);

    if ("ARCHIVE".equals(task)) {
      handleArchive(query, spaceId, loginUser, response);
    } else if ("CHITCHAT".equals(task)) {
      handleChitchat(query, response);
    } else {
      List<AssistantPlanGroup> groups = picturePlanService.execute(intent, scope, loginUser);
      response.setGroups(groups);
      response.setReply(buildSearchReply(intent, groups));
      log.info("[助手] 找图完成 groups={} totalPictures={}", groups.size(),
          groups.stream().mapToLong(group -> group.getPictures() == null ? 0 : group.getPictures().size()).sum());
    }
    log.info("[助手] 处理完成 task={} reply={}", task,
        StrUtil.maxLength(StrUtil.blankToDefault(response.getReply(), ""), 200));
    return response;
  }

  /**
   * 任务分类的中文展示名，仅用于终端日志。
   */
  private String taskLabel(String task) {
    if (StrUtil.isBlank(task)) {
      return "未知";
    }
    switch (task.trim().toUpperCase()) {
      case "FIND":
        return "直接找图";
      case "SEARCH":
        return "配图方案";
      case "ANALYZE":
        return "按描述找图配方案";
      case "ARCHIVE":
        return "整理图片";
      case "CHITCHAT":
        return "闲聊";
      default:
        return task;
    }
  }

  /**
   * 任务路由。Jev 判断置信度不足时不猜，统一走主链路（配图方案）。
   * FIND 表示用户明确在「找一张/搜几张」图片，直接给图片结果，不生成多组配图方案。
   */
  private String resolveTask(SearchIntent intent) {
    String task = StrUtil.blankToDefault(intent.getTask(), "SEARCH").trim().toUpperCase();
    boolean lowConfidence = intent.getTaskProbability() != null
        && intent.getTaskProbability() < IntentTaxonomy.MIN_TASK_PROBABILITY;
    if ("FIND".equals(task)) {
      return lowConfidence ? "SEARCH" : "FIND";
    }
    if ("ARCHIVE".equals(task) || "CHITCHAT".equals(task)) {
      return lowConfidence ? "SEARCH" : task;
    }
    // 产品语义：分析即「根据用户描述提供配图方案和图片」，归入配图方案链路
    return "SEARCH";
  }

  private String buildSearchReply(SearchIntent intent, List<AssistantPlanGroup> groups) {
    long totalPictures = groups.stream()
        .mapToLong(group -> group.getPictures() == null ? 0 : group.getPictures().size())
        .sum();
    if ("FIND".equalsIgnoreCase(StrUtil.trimToEmpty(intent.getTask()))) {
      return buildFindReply(intent, totalPictures);
    }
    StringBuilder reply = new StringBuilder("我理解你的需求是「")
        .append(StrUtil.blankToDefault(intent.getIntent(), intent.getRawQuery()))
        .append("」。");
    if (CollUtil.isNotEmpty(intent.getMustInclude())) {
      reply.append("需要同时包含：").append(String.join("、", intent.getMustInclude())).append("。");
    }
    if (CollUtil.isNotEmpty(intent.getMustExclude())) {
      reply.append("已排除：").append(String.join("、", intent.getMustExclude())).append("。");
    }
    if (totalPictures == 0) {
      reply.append("但当前图库里暂时没有找到匹配的素材。可以换个描述，或切换工作区后再试。");
      return reply.toString();
    }
    // 配图方案请求：回复以「多组方案 + 每组文字说明」的形式呈现，前端再配合图片卡片展示
    if (groups.size() > 1) {
      reply.append("我在图库里找到了 ").append(totalPictures).append(" 张匹配的素材，为你整理了 ")
          .append(groups.size()).append(" 组配图方案：");
    } else {
      reply.append("我在图库里找到了 ").append(totalPictures).append(" 张匹配的素材，为你整理了 1 组配图方案：");
    }
    int index = 1;
    for (AssistantPlanGroup group : groups) {
      int pictureCount = group.getPictures() == null ? 0 : group.getPictures().size();
      reply.append("\n").append(index).append(". ");
      if (StrUtil.isNotBlank(group.getTitle())) {
        reply.append("《").append(group.getTitle().trim()).append("》· ");
      }
      reply.append(StrUtil.blankToDefault(group.getName(), "配图方向 " + index))
          .append("（").append(pictureCount).append(" 张）");
      if (StrUtil.isNotBlank(group.getNarrative())) {
        reply.append("：").append(group.getNarrative());
      } else if (StrUtil.isNotBlank(group.getRationale())) {
        reply.append("：").append(group.getRationale());
      }
      if (pictureCount == 0 && StrUtil.isNotBlank(group.getCoverage())) {
        reply.append("。").append(group.getCoverage());
      }
      index++;
    }
    reply.append("\n觉得合适的话，可以点击下方「保存方案」将整套方案存入设计方案库。");
    return reply.toString();
  }

  /**
   * 直接找图回复：不出现「配图方案」「N 组方案」等措辞，只告知找到了多少张相关图片。
   */
  private String buildFindReply(SearchIntent intent, long totalPictures) {
    String rawQuery = StrUtil.blankToDefault(intent.getRawQuery(), intent.getIntent());
    if (totalPictures == 0) {
      return "暂时没有找到与「" + rawQuery + "」相关的图片。可以换个关键词，或切换工作区后再试。";
    }
    return "已为你找到与「" + rawQuery + "」最相关的 " + totalPictures + " 张图片：";
  }

  // ------------------------------------------------------------------
  // 整理：生成方案 → 用户确认 → 执行
  // ------------------------------------------------------------------

  private void handleArchive(String query, Long spaceId, User loginUser, AssistantChatResponse response) {
    log.info("[助手] 进入整理方案链路 query={} spaceId={}", StrUtil.maxLength(query, 200), spaceId);
    if (loginUser == null) {
      throw new BusinessException(ErrorCode.NOT_LOGIN_ERROR, "请先登录后再使用整理功能");
    }
    if (spaceId == null) {
      response.setReply("整理需要对某个工作区内的图片进行分类，请先在输入框下方选择要整理的工作区，再重新发送。");
      return;
    }
    checkSpacePermission(spaceId, loginUser, SpaceUserPermissionConstant.PICTURE_EDIT);

    List<Picture> pictures = pictureService.lambdaQuery()
        .eq(Picture::getSpaceId, spaceId)
        .eq(Picture::getIsDelete, 0)
        .orderByDesc(Picture::getCreateTime)
        .list();
    if (CollUtil.isEmpty(pictures)) {
      response.setReply("当前工作区还没有图片，先上传一些图片再来整理吧。");
      return;
    }

    ArchiveProposalDraft draft;
    try {
      draft = archiveClassificationAgent.propose(query, pictures);
    } catch (BusinessException e) {
      response.setReply(e.getMessage());
      return;
    } catch (Exception e) {
      log.error("生成整理方案失败 spaceId={} query={}", spaceId, query, e);
      response.setReply("整理方案生成失败，请稍后再试。");
      return;
    }

    Map<String, Long> categorySummary = new LinkedHashMap<>();
    List<ArchiveProposalItemVO> items = new ArrayList<>();
    int unclassified = 0;
    for (Picture picture : pictures) {
      String targetCategory = StrUtil.trim(draft.assignments().get(picture.getId()));
      if (StrUtil.isBlank(targetCategory)) {
        unclassified++;
      } else {
        categorySummary.merge(targetCategory, 1L, Long::sum);
      }
      ArchiveProposalItemVO item = new ArchiveProposalItemVO();
      item.setPictureId(picture.getId());
      item.setPictureName(StrUtil.blankToDefault(picture.getName(), "未命名图片"));
      item.setPictureUrl(StrUtil.blankToDefault(picture.getThumbnailUrl(), picture.getUrl()));
      item.setTags(mergeTags(picture));
      item.setCurrentCategory(StrUtil.blankToDefault(picture.getCategory(), ""));
      item.setTargetCategory(StrUtil.blankToDefault(targetCategory, ""));
      items.add(item);
    }

    if (categorySummary.isEmpty()) {
      response.setReply("当前图片的标签信息不足，暂时无法按这个标准分类。可以补充图片标签，或换一个分类标准再试。");
      return;
    }

    ArchiveProposalVO proposal = new ArchiveProposalVO();
    proposal.setProposalId(UUID.randomUUID().toString().replace("-", ""));
    proposal.setSpaceId(spaceId);
    proposal.setUserRequirement(query);
    proposal.setCategoryDimension(draft.categoryDimension());
    proposal.setCategories(new ArrayList<>(draft.categories()));
    proposal.setTotalPictures(pictures.size());
    proposal.setCategorySummary(categorySummary);
    proposal.setItems(items);
    proposal.setExpireAt(System.currentTimeMillis() + ARCHIVE_PROPOSAL_TTL_MS);

    archiveProposalStore.put(loginUser.getId(), proposal);
    response.setArchiveProposal(proposal);
    response.setReply(buildArchiveReply(proposal, unclassified));
    log.info("[助手] 整理方案生成完成 proposalId={} spaceId={} totalPictures={} categories={} assignments={} unclassified={}",
        proposal.getProposalId(), spaceId, pictures.size(), proposal.getCategories(),
        categorySummary, unclassified);
  }

  private String buildArchiveReply(ArchiveProposalVO proposal, int unclassified) {
    StringBuilder reply = new StringBuilder();
    reply.append("我按「").append(proposal.getCategoryDimension()).append("」为你生成了整理方案，共 ")
        .append(proposal.getTotalPictures()).append(" 张图片。");
    if (CollUtil.isNotEmpty(proposal.getCategories())) {
      reply.append("分类标准：").append(String.join("、", proposal.getCategories())).append("。");
    }
    List<String> summaryParts = new ArrayList<>();
    proposal.getCategorySummary().forEach((category, count) ->
        summaryParts.add(category + " " + count + " 张"));
    if (!summaryParts.isEmpty()) {
      reply.append("分类预览：").append(String.join("、", summaryParts)).append("。");
    }
    if (unclassified > 0) {
      reply.append("其中 ").append(unclassified).append(" 张因标签信息不足暂不调整。");
    }
    reply.append("请核对下方结果，确认后再执行分类。");
    return reply.toString();
  }

  @Override
  @Transactional(rollbackFor = Exception.class)
  public ArchiveResult confirmArchive(ArchiveConfirmRequest request, HttpServletRequest httpRequest) {
    ThrowUtils.throwIf(request == null || StrUtil.isBlank(request.getProposalId()),
        ErrorCode.PARAMS_ERROR, "整理方案 id 不能为空");
    User loginUser = userService.getLoginUser(httpRequest);
    ArchiveProposalStore.Entry entry = archiveProposalStore.claim(request.getProposalId(), loginUser.getId());
    ThrowUtils.throwIf(entry == null, ErrorCode.PARAMS_ERROR, "整理方案不存在或已过期，请重新生成");

    ArchiveProposalVO proposal = entry.proposal();
    try {
      checkSpacePermission(proposal.getSpaceId(), loginUser, SpaceUserPermissionConstant.PICTURE_EDIT);
      List<PictureArchiveCandidate> candidates = proposal.getItems().stream()
          .filter(item -> item.getPictureId() != null && StrUtil.isNotBlank(item.getTargetCategory()))
          .map(item -> PictureArchiveCandidate.builder()
              .pictureId(item.getPictureId())
              .pictureName(item.getPictureName())
              .pictureUrl(item.getPictureUrl())
              .originalCategory(item.getCurrentCategory())
              .targetCategory(item.getTargetCategory())
              .build())
          .toList();
      ArchiveExecutionResult execution = archiveExecutorService.execute(proposal.getSpaceId(), candidates);
      List<ArchivePictureRecord> records = execution == null || execution.getRecords() == null
          ? Collections.emptyList()
          : execution.getRecords();
      return ArchiveResult.builder()
          .spaceId(proposal.getSpaceId())
          .userRequirement(proposal.getUserRequirement())
          .categoryDimension(proposal.getCategoryDimension())
          .categories(proposal.getCategories())
          .totalPictures(proposal.getTotalPictures())
          .archivedCount(execution == null || execution.getUpdatedCount() == null ? 0 : execution.getUpdatedCount())
          .categorySummary(proposal.getCategorySummary())
          .records(records)
          .build();
    } catch (RuntimeException e) {
      archiveProposalStore.restore(entry);
      throw e;
    }
  }

  // ------------------------------------------------------------------
  // 闲聊
  // ------------------------------------------------------------------

  private void handleChitchat(String query, AssistantChatResponse response) {
    log.info("[助手] 进入闲聊链路 query={}", StrUtil.maxLength(query, 200));
    String prompt = """
        你是云图库的配图灵感助手。
        你可以帮用户：
        1. 根据一段文字描述，在图库中搜索素材并给出分组配图方案；
        2. 在用户选择工作区并给出分类标准后，按图片标签生成整理方案，经用户确认后执行分类。
        不要编造图片、图片 URL、图片名称、图片数量或检索结果；没有真实检索结果时就明确说没有找到。
        当用户只是问候或询问能力时，简洁礼貌地回答，并说明上述能力，不要主动展示或虚构具体图片。
        用户说：%s
        """.formatted(query);
    try {
      String reply = chatLanguageModel.chat(UserMessage.from(prompt)).aiMessage().text();
      response.setReply(StrUtil.blankToDefault(StrUtil.trim(reply),
          "你好，我是配图灵感助手。告诉我你想找什么画面，或选择工作区让我帮你整理图片。"));
    } catch (Exception e) {
      log.warn("闲聊回复生成失败，使用固定回复", e);
      response.setReply("你好，我是配图灵感助手。你可以告诉我想要什么画面，我会帮你找图并给出配图方案；也可以选择工作区后按分类标准整理图片。");
    }
  }

  // ------------------------------------------------------------------
  // 权限与工具方法
  // ------------------------------------------------------------------

  private void checkSpacePermission(Long spaceId, User loginUser, String permission) {
    ThrowUtils.throwIf(spaceId == null || spaceId <= 0, ErrorCode.PARAMS_ERROR, "工作区 id 非法");
    if (loginUser == null) {
      throw new BusinessException(ErrorCode.NOT_LOGIN_ERROR, "请先登录后再操作工作区");
    }
    Space space = spaceService.getById(spaceId);
    ThrowUtils.throwIf(space == null, ErrorCode.NOT_FOUND_ERROR, "工作区不存在");
    List<String> permissions = spaceUserAuthManager.getPermissionList(space, loginUser);
    ThrowUtils.throwIf(!permissions.contains(permission), ErrorCode.NO_AUTH_ERROR, "没有该工作区的操作权限");
  }

  private User tryGetLoginUser(HttpServletRequest httpRequest) {
    if (httpRequest == null) {
      return null;
    }
    try {
      return userService.getLoginUser(httpRequest);
    } catch (BusinessException e) {
      return null;
    }
  }

  private List<String> mergeTags(Picture picture) {
    LinkedHashSet<String> tags = new LinkedHashSet<>();
    tags.addAll(readTags(picture.getTags()));
    tags.addAll(readTags(picture.getAiTags()));
    return new ArrayList<>(tags);
  }

  private List<String> readTags(String raw) {
    if (StrUtil.isBlank(raw)) {
      return Collections.emptyList();
    }
    List<String> result = new ArrayList<>();
    try {
      List<String> tags = JSONUtil.toList(raw, String.class);
      if (tags != null) {
        for (String tag : tags) {
          if (StrUtil.isNotBlank(tag)) {
            result.add(tag.trim());
          }
        }
      }
    } catch (Exception e) {
      for (String tag : raw.split("[,，]")) {
        if (StrUtil.isNotBlank(tag)) {
          result.add(tag.trim());
        }
      }
    }
    return result;
  }
}
