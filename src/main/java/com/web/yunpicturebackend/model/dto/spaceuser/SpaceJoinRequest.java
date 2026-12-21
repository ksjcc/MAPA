package com.web.yunpicturebackend.model.dto.spaceuser;

import java.io.Serializable;

import lombok.Data;

/**
 * 通过邀请码加入团队空间请求
 */
@Data
public class SpaceJoinRequest implements Serializable {
  /**
   * 团队空间邀请码
   */
  private String inviteCode;

  private static final long serialVersionUID = 1L;
}
