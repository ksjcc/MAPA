package com.web.yunpicturebackend.Controller;

import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.web.yunpicturebackend.Service.IntentParseService;
import com.web.yunpicturebackend.common.BaseResponse;
import com.web.yunpicturebackend.common.ResultUtils;
import com.web.yunpicturebackend.exception.ErrorCode;
import com.web.yunpicturebackend.exception.ThrowUtils;
import com.web.yunpicturebackend.model.dto.plan.IntentParseRequest;
import com.web.yunpicturebackend.model.dto.plan.SearchIntent;

import cn.hutool.core.util.StrUtil;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;

/**
 * 配图方案接口。
 * <p>
 * 目前只开放意图解析（调试用），用来验证 prompt 的产出是否合理。
 * 检索执行器接入后再补齐 /plan/search。
 * <p>
 * TODO 上线前给本接口加 @AuthCheck，避免被刷 LLM 额度
 */
@Tag(name = "配图方案接口")
@RestController
@RequestMapping("/plan")
@RequiredArgsConstructor
public class PlanController {

  private final IntentParseService intentParseService;

  @Operation(summary = "解析检索意图（调试）")
  @PostMapping("/parse")
  public BaseResponse<SearchIntent> parseIntent(@RequestBody IntentParseRequest request) {
    ThrowUtils.throwIf(request == null || StrUtil.isBlank(request.getQuery()),
        ErrorCode.PARAMS_ERROR, "检索需求不能为空");
    return ResultUtils.success(intentParseService.parse(request.getQuery()));
  }
}
