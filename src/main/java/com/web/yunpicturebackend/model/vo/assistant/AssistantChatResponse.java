package com.web.yunpicturebackend.model.vo.assistant;

import java.io.Serializable;
import java.util.ArrayList;
import java.util.List;

import com.web.yunpicturebackend.model.dto.plan.SearchIntent;

import lombok.Data;

/**
 * 配图灵感助手统一对话响应。
 *
 * @see #task SEARCH（找图配方案）/ ARCHIVE（整理方案）/ CHITCHAT（闲聊）
 */
@Data
public class AssistantChatResponse implements Serializable {

  private String task;

  private Double taskProbability;

  private String planSource;

  private String reply;

  /**
   * 统一中间表示，保留关键词、硬约束、判断来源等调试信息
   */
  private SearchIntent intent;

  /**
   * 找图任务的分组配图方案
   */
  private List<AssistantPlanGroup> groups = new ArrayList<>();

  /**
   * 整理任务生成的待确认方案；确认前不会修改图片数据
   */
  private ArchiveProposalVO archiveProposal;

  private static final long serialVersionUID = 1L;
}
