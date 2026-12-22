package com.web.yunpicturebackend.Service.impl;

import java.util.ArrayList;
import java.util.List;

import org.springframework.stereotype.Service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.web.yunpicturebackend.Service.DesignPlanService;
import com.web.yunpicturebackend.exception.ErrorCode;
import com.web.yunpicturebackend.exception.ThrowUtils;
import com.web.yunpicturebackend.mapper.DesignPlanMapper;
import com.web.yunpicturebackend.model.dto.designplan.DesignPlanQueryRequest;
import com.web.yunpicturebackend.model.dto.designplan.DesignPlanSaveRequest;
import com.web.yunpicturebackend.model.entity.DesignPlan;
import com.web.yunpicturebackend.model.entity.User;
import com.web.yunpicturebackend.model.vo.assistant.AssistantPlanGroup;
import com.web.yunpicturebackend.model.vo.designplan.DesignPlanVO;

import cn.hutool.core.collection.CollUtil;
import cn.hutool.core.util.StrUtil;
import cn.hutool.json.JSONUtil;
import lombok.extern.slf4j.Slf4j;

/**
 * 设计方案库实现：把助手生成的多组配图方案以快照形式持久化到 design_plan 表。
 */
@Slf4j
@Service
public class DesignPlanServiceImpl extends ServiceImpl<DesignPlanMapper, DesignPlan>
    implements DesignPlanService {

  private static final int MAX_QUERY_LENGTH = 1000;

  private static final int MAX_TITLE_LENGTH = 100;

  private static final int MAX_SUMMARY_LENGTH = 4000;

  private static final int MAX_SOURCE_LENGTH = 64;

  @Override
  public Long savePlan(DesignPlanSaveRequest request, User loginUser) {
    ThrowUtils.throwIf(loginUser == null, ErrorCode.NOT_LOGIN_ERROR, "请先登录后再保存设计方案");
    ThrowUtils.throwIf(request == null || StrUtil.isBlank(request.getQuery()),
        ErrorCode.PARAMS_ERROR, "原始需求不能为空");
    List<AssistantPlanGroup> groups = request.getGroups();
    ThrowUtils.throwIf(CollUtil.isEmpty(groups), ErrorCode.PARAMS_ERROR, "方案内容为空，无法保存");

    String query = truncate(request.getQuery().trim(), MAX_QUERY_LENGTH);
    String title = StrUtil.isBlank(request.getTitle())
        ? truncate(query, MAX_TITLE_LENGTH)
        : truncate(request.getTitle().trim(), MAX_TITLE_LENGTH);

    DesignPlan plan = new DesignPlan();
    plan.setUserId(loginUser.getId());
    plan.setTitle(title);
    plan.setQuery(query);
    plan.setSummary(truncate(StrUtil.trimToEmpty(request.getSummary()), MAX_SUMMARY_LENGTH));
    plan.setPlanSource(truncate(StrUtil.trimToEmpty(request.getPlanSource()), MAX_SOURCE_LENGTH));
    plan.setSpaceId(request.getSpaceId());
    plan.setGroupCount(groups.size());
    plan.setPictureCount(countPictures(groups));
    plan.setGroupsJson(JSONUtil.toJsonStr(groups));
    boolean result = this.save(plan);
    ThrowUtils.throwIf(!result, ErrorCode.OPERATION_ERROR, "保存设计方案失败");
    log.info("[设计方案库] 保存成功 id={} userId={} groups={} pictures={}",
        plan.getId(), loginUser.getId(), plan.getGroupCount(), plan.getPictureCount());
    return plan.getId();
  }

  @Override
  public Page<DesignPlanVO> pageMyPlans(DesignPlanQueryRequest request, User loginUser) {
    ThrowUtils.throwIf(loginUser == null, ErrorCode.NOT_LOGIN_ERROR, "请先登录后再查看设计方案库");
    DesignPlanQueryRequest queryRequest = request == null ? new DesignPlanQueryRequest() : request;
    long current = queryRequest.getCurrent() <= 0 ? 1 : queryRequest.getCurrent();
    long pageSize = queryRequest.getPageSize() <= 0 ? 10 : Math.min(queryRequest.getPageSize(), 100);

    LambdaQueryWrapper<DesignPlan> wrapper = new LambdaQueryWrapper<DesignPlan>()
        .eq(DesignPlan::getUserId, loginUser.getId())
        .orderByDesc(DesignPlan::getCreateTime);
    String searchText = StrUtil.trimToEmpty(queryRequest.getSearchText());
    if (StrUtil.isNotBlank(searchText)) {
      wrapper.and(w -> w.like(DesignPlan::getTitle, searchText)
          .or()
          .like(DesignPlan::getQuery, searchText));
    }
    Page<DesignPlan> planPage = this.page(new Page<>(current, pageSize), wrapper);
    Page<DesignPlanVO> voPage = new Page<>(planPage.getCurrent(), planPage.getSize(), planPage.getTotal());
    voPage.setRecords(planPage.getRecords().stream().map(this::toVO).toList());
    return voPage;
  }

  @Override
  public DesignPlanVO getPlan(Long id, User loginUser) {
    ThrowUtils.throwIf(loginUser == null, ErrorCode.NOT_LOGIN_ERROR, "请先登录后再查看设计方案库");
    ThrowUtils.throwIf(id == null || id <= 0, ErrorCode.PARAMS_ERROR, "方案 id 非法");
    DesignPlan plan = this.getById(id);
    ThrowUtils.throwIf(plan == null, ErrorCode.NOT_FOUND_ERROR, "设计方案不存在");
    ThrowUtils.throwIf(!loginUser.getId().equals(plan.getUserId()),
        ErrorCode.NO_AUTH_ERROR, "无权查看该设计方案");
    return toVO(plan);
  }

  @Override
  public Boolean deletePlan(Long id, User loginUser) {
    ThrowUtils.throwIf(loginUser == null, ErrorCode.NOT_LOGIN_ERROR, "请先登录后再操作设计方案库");
    ThrowUtils.throwIf(id == null || id <= 0, ErrorCode.PARAMS_ERROR, "方案 id 非法");
    DesignPlan plan = this.getById(id);
    ThrowUtils.throwIf(plan == null, ErrorCode.NOT_FOUND_ERROR, "设计方案不存在");
    ThrowUtils.throwIf(!loginUser.getId().equals(plan.getUserId()),
        ErrorCode.NO_AUTH_ERROR, "无权删除该设计方案");
    boolean result = this.removeById(id);
    ThrowUtils.throwIf(!result, ErrorCode.OPERATION_ERROR, "删除设计方案失败");
    return true;
  }

  private DesignPlanVO toVO(DesignPlan plan) {
    DesignPlanVO vo = new DesignPlanVO();
    vo.setId(plan.getId());
    vo.setUserId(plan.getUserId());
    vo.setTitle(plan.getTitle());
    vo.setQuery(plan.getQuery());
    vo.setSummary(plan.getSummary());
    vo.setPlanSource(plan.getPlanSource());
    vo.setSpaceId(plan.getSpaceId());
    vo.setGroupCount(plan.getGroupCount());
    vo.setPictureCount(plan.getPictureCount());
    vo.setCreateTime(plan.getCreateTime());
    vo.setUpdateTime(plan.getUpdateTime());
    vo.setGroups(parseGroups(plan.getGroupsJson()));
    return vo;
  }

  private List<AssistantPlanGroup> parseGroups(String groupsJson) {
    if (StrUtil.isBlank(groupsJson)) {
      return new ArrayList<>();
    }
    try {
      return JSONUtil.toList(groupsJson, AssistantPlanGroup.class);
    } catch (Exception e) {
      log.warn("[设计方案库] 解析方案分组快照失败 id={} error={}", groupsJson.length(), e.getMessage());
      return new ArrayList<>();
    }
  }

  private int countPictures(List<AssistantPlanGroup> groups) {
    int count = 0;
    for (AssistantPlanGroup group : groups) {
      if (group != null && group.getPictures() != null) {
        count += group.getPictures().size();
      }
    }
    return count;
  }

  private String truncate(String value, int maxLength) {
    if (value == null || value.length() <= maxLength) {
      return value;
    }
    return value.substring(0, maxLength);
  }
}
