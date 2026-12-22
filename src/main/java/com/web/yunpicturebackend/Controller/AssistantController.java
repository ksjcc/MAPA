package com.web.yunpicturebackend.Controller;

import javax.servlet.http.HttpServletRequest;

import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.web.yunpicturebackend.Service.AssistantService;
import com.web.yunpicturebackend.common.BaseResponse;
import com.web.yunpicturebackend.common.ResultUtils;
import com.web.yunpicturebackend.model.dto.archive.ArchiveResult;
import com.web.yunpicturebackend.model.dto.assistant.ArchiveConfirmRequest;
import com.web.yunpicturebackend.model.dto.assistant.AssistantChatRequest;
import com.web.yunpicturebackend.model.vo.assistant.AssistantChatResponse;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;

/**
 * 配图灵感助手接口。
 * <p>
 * 统一入口：Jev/LLM 意图判断 → 找图配方案 / 整理方案 / 闲聊。
 */
@Tag(name = "配图灵感助手接口")
@RestController
@RequestMapping("/assistant")
@RequiredArgsConstructor
public class AssistantController {

  private final AssistantService assistantService;

  @Operation(summary = "与配图灵感助手对话")
  @PostMapping("/chat")
  public BaseResponse<AssistantChatResponse> chat(
      @RequestBody AssistantChatRequest request,
      HttpServletRequest httpRequest) {
    return ResultUtils.success(assistantService.chat(request, httpRequest));
  }

  @Operation(summary = "确认执行整理方案")
  @PostMapping("/archive/confirm")
  public BaseResponse<ArchiveResult> confirmArchive(
      @RequestBody ArchiveConfirmRequest request,
      HttpServletRequest httpRequest) {
    return ResultUtils.success(assistantService.confirmArchive(request, httpRequest));
  }
}
