package com.web.yunpicturebackend.Controller;

import javax.annotation.Resource;
import javax.servlet.http.HttpServletRequest;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.web.yunpicturebackend.Service.DesignPlanService;
import com.web.yunpicturebackend.Service.UserService;
import com.web.yunpicturebackend.common.BaseResponse;
import com.web.yunpicturebackend.common.DeleteRequest;
import com.web.yunpicturebackend.common.ResultUtils;
import com.web.yunpicturebackend.exception.ErrorCode;
import com.web.yunpicturebackend.exception.ThrowUtils;
import com.web.yunpicturebackend.model.dto.designplan.DesignPlanQueryRequest;
import com.web.yunpicturebackend.model.dto.designplan.DesignPlanSaveRequest;
import com.web.yunpicturebackend.model.entity.User;
import com.web.yunpicturebackend.model.vo.designplan.DesignPlanVO;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;

/**
 * 设计方案库接口：保存助手生成的配图方案，供后续查看与复用。
 */
@Tag(name = "设计方案库接口")
@RestController
@RequestMapping("/design-plan")
public class DesignPlanController {

  @Resource
  private DesignPlanService designPlanService;

  @Resource
  private UserService userService;

  @Operation(summary = "保存配图方案")
  @PostMapping("/save")
  public BaseResponse<Long> savePlan(@RequestBody DesignPlanSaveRequest request,
      HttpServletRequest httpRequest) {
    User loginUser = userService.getLoginUser(httpRequest);
    return ResultUtils.success(designPlanService.savePlan(request, loginUser));
  }

  @Operation(summary = "分页查询我的设计方案")
  @PostMapping("/list")
  public BaseResponse<Page<DesignPlanVO>> pageMyPlans(
      @RequestBody(required = false) DesignPlanQueryRequest request,
      HttpServletRequest httpRequest) {
    User loginUser = userService.getLoginUser(httpRequest);
    return ResultUtils.success(designPlanService.pageMyPlans(request, loginUser));
  }

  @Operation(summary = "查看设计方案详情")
  @GetMapping("/get")
  public BaseResponse<DesignPlanVO> getPlan(@RequestParam Long id,
      HttpServletRequest httpRequest) {
    User loginUser = userService.getLoginUser(httpRequest);
    return ResultUtils.success(designPlanService.getPlan(id, loginUser));
  }

  @Operation(summary = "删除设计方案")
  @PostMapping("/delete")
  public BaseResponse<Boolean> deletePlan(@RequestBody DeleteRequest deleteRequest,
      HttpServletRequest httpRequest) {
    ThrowUtils.throwIf(deleteRequest == null, ErrorCode.PARAMS_ERROR);
    User loginUser = userService.getLoginUser(httpRequest);
    return ResultUtils.success(designPlanService.deletePlan(deleteRequest.getId(), loginUser));
  }
}
