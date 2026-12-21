package com.web.yunpicturebackend.model.dto.spaceuser;

import java.io.Serializable;

import lombok.Data;

/**
 * 空间邀请码请求
 */
@Data
public class SpaceInviteCodeRequest implements Serializable {
  /**
   * 空间 ID
   */
  private Long spaceId;

  private static final long serialVersionUID = 1L;
}
