package com.web.yunpicturebackend.Service;

import javax.servlet.http.HttpServletRequest;

import com.web.yunpicturebackend.model.dto.archive.ArchiveResult;
import com.web.yunpicturebackend.model.dto.assistant.ArchiveConfirmRequest;
import com.web.yunpicturebackend.model.dto.assistant.AssistantChatRequest;
import com.web.yunpicturebackend.model.vo.assistant.AssistantChatResponse;

/**
 * 配图灵感助手统一入口。
 * <p>
 * 负责把一次用户输入串成完整链路：
 * 意图判断（Jev，可降级 LLM）→ 任务路由 → 找图配方案 / 整理方案 / 闲聊。
 */
public interface AssistantService {

  /**
   * 处理一轮对话，返回结构化结果。
   */
  AssistantChatResponse chat(AssistantChatRequest request, HttpServletRequest httpRequest);

  /**
   * 用户确认后执行归档方案。
   */
  ArchiveResult confirmArchive(ArchiveConfirmRequest request, HttpServletRequest httpRequest);
}
