package com.web.yunpicturebackend.Controller;

import javax.servlet.http.HttpServletRequest;

import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.web.yunpicturebackend.Service.PicturePlanService;
import com.web.yunpicturebackend.Service.UserService;
import com.web.yunpicturebackend.agent.plan.PlanScope;
import com.web.yunpicturebackend.common.BaseResponse;
import com.web.yunpicturebackend.common.ResultUtils;
import com.web.yunpicturebackend.exception.BusinessException;
import com.web.yunpicturebackend.exception.ErrorCode;
import com.web.yunpicturebackend.exception.ThrowUtils;
import com.web.yunpicturebackend.model.dto.plan.IntentParseRequest;
import com.web.yunpicturebackend.model.dto.plan.PlanSearchRequest;
import com.web.yunpicturebackend.model.dto.plan.SearchIntent;
import com.web.yunpicturebackend.model.entity.User;
import com.web.yunpicturebackend.model.vo.plan.PlanSearchResponse;

import cn.hutool.core.util.StrUtil;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;

/**
 * 配图方案接口。
 * <p>
 * 配图灵感助手、智能搜索页、空间详情页语句查找共用同一套方案与检索引擎。
 * <p>
 * TODO 上线前给本接口加 @AuthCheck，避免被刷 LLM 额度
 */
@Tag(name = "配图方案接口")
@RestController
@RequestMapping("/plan")
@RequiredArgsConstructor
public class PlanController {

  private final PicturePlanService picturePlanService;

  private final UserService userService;

  @Operation(summary = "解析检索意图（调试）")
  @PostMapping("/parse")
  public BaseResponse<SearchIntent> parseIntent(@RequestBody IntentParseRequest request,
      HttpServletRequest httpRequest) {
    ThrowUtils.throwIf(request == null || StrUtil.isBlank(request.getQuery()),
        ErrorCode.PARAMS_ERROR, "检索需求不能为空");
    User loginUser = tryGetLoginUser(httpRequest);
    return ResultUtils.success(picturePlanService.plan(
        request.getQuery(), PlanScope.publicScope(), loginUser));
  }

  @Operation(summary = "生成并执行配图方案")
  @PostMapping("/search")
  public BaseResponse<PlanSearchResponse> searchPlan(@RequestBody PlanSearchRequest request,
      HttpServletRequest httpRequest) {
    ThrowUtils.throwIf(request == null || StrUtil.isBlank(request.getQuery()),
        ErrorCode.PARAMS_ERROR, "检索需求不能为空");
    User loginUser = tryGetLoginUser(httpRequest);
    return ResultUtils.success(picturePlanService.search(request, loginUser));
  }

  private User tryGetLoginUser(HttpServletRequest request) {
    if (request == null) {
      return null;
    }
    try {
      return userService.getLoginUser(request);
    } catch (BusinessException e) {
      return null;
    }
  }
}
