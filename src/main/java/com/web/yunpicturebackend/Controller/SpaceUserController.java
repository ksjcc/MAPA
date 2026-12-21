package com.web.yunpicturebackend.Controller;

import java.util.List;

import javax.annotation.Resource;
import javax.servlet.http.HttpServletRequest;

import org.springframework.beans.BeanUtils;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.web.yunpicturebackend.Service.SpaceService;
import com.web.yunpicturebackend.Service.SpaceUserService;
import com.web.yunpicturebackend.Service.UserService;
import com.web.yunpicturebackend.manager.auth.annotation.SaSpaceCheckPermission;
import com.web.yunpicturebackend.common.BaseResponse;
import com.web.yunpicturebackend.common.DeleteRequest;
import com.web.yunpicturebackend.common.ResultUtils;
import com.web.yunpicturebackend.exception.BusinessException;
import com.web.yunpicturebackend.exception.ErrorCode;
import com.web.yunpicturebackend.exception.ThrowUtils;
import com.web.yunpicturebackend.manager.auth.model.SpaceUserPermissionConstant;
import com.web.yunpicturebackend.model.dto.spaceuser.SpaceInviteCodeRequest;
import com.web.yunpicturebackend.model.dto.spaceuser.SpaceJoinRequest;
import com.web.yunpicturebackend.model.dto.spaceuser.SpaceUserAddRequest;
import com.web.yunpicturebackend.model.dto.spaceuser.SpaceUserEditRequest;
import com.web.yunpicturebackend.model.dto.spaceuser.SpaceUserQueryRequest;
import com.web.yunpicturebackend.model.entity.Space;
import com.web.yunpicturebackend.model.entity.SpaceUser;
import com.web.yunpicturebackend.model.entity.User;
import com.web.yunpicturebackend.model.vo.SpaceUserVO;

import cn.hutool.core.util.ObjectUtil;
import cn.hutool.core.util.StrUtil;
import lombok.extern.slf4j.Slf4j;

@RestController
@RequestMapping("/spaceUser")
@Slf4j
public class SpaceUserController {
  @Resource
  private SpaceUserService spaceUserService;
  @Resource
  private UserService userService;
  @Resource
  private SpaceService spaceService;

  @PostMapping("/add")
  @SaSpaceCheckPermission(value = SpaceUserPermissionConstant.SPACE_USER_MANAGE)
  public BaseResponse<Long> addSpaceUser(@RequestBody SpaceUserAddRequest spaceUserAddRequest,
      HttpServletRequest request) {
    ThrowUtils.throwIf(spaceUserAddRequest == null, ErrorCode.PARAMS_ERROR);
    long id = spaceUserService.addSpaceUser(spaceUserAddRequest);
    return ResultUtils.success(id);
  }

  /**
   * 从空间移除成员
   */
  @PostMapping("/delete")
  @SaSpaceCheckPermission(value = SpaceUserPermissionConstant.SPACE_USER_MANAGE)
  public BaseResponse<Boolean> deleteSpaceUser(@RequestBody DeleteRequest deleteRequest,
      HttpServletRequest request) {
    if (deleteRequest == null || deleteRequest.getId() <= 0) {
      throw new BusinessException(ErrorCode.PARAMS_ERROR);
    }
    long id = deleteRequest.getId();
    // 判断是否存在
    SpaceUser oldSpaceUser = spaceUserService.getById(id);
    ThrowUtils.throwIf(oldSpaceUser == null, ErrorCode.NOT_FOUND_ERROR);
    Space space = spaceService.getById(oldSpaceUser.getSpaceId());
    ThrowUtils.throwIf(space != null && oldSpaceUser.getUserId().equals(space.getUserId()),
        ErrorCode.OPERATION_ERROR, "不能移除空间创建者");
    // 操作数据库
    boolean result = spaceUserService.removeById(id);
    ThrowUtils.throwIf(!result, ErrorCode.OPERATION_ERROR);
    return ResultUtils.success(true);
  }

  /**
   * 查询某个成员在某个空间的信息
   */
  @PostMapping("/get")
  @SaSpaceCheckPermission(value = SpaceUserPermissionConstant.SPACE_USER_MANAGE)
  public BaseResponse<SpaceUser> getSpaceUser(@RequestBody SpaceUserQueryRequest spaceUserQueryRequest) {
    // 参数校验
    ThrowUtils.throwIf(spaceUserQueryRequest == null, ErrorCode.PARAMS_ERROR);
    Long spaceId = spaceUserQueryRequest.getSpaceId();
    Long userId = spaceUserQueryRequest.getUserId();
    ThrowUtils.throwIf(ObjectUtil.hasEmpty(spaceId, userId), ErrorCode.PARAMS_ERROR);
    // 查询数据库
    SpaceUser spaceUser = spaceUserService.getOne(spaceUserService.getQueryWrapper(spaceUserQueryRequest));
    ThrowUtils.throwIf(spaceUser == null, ErrorCode.NOT_FOUND_ERROR);
    return ResultUtils.success(spaceUser);
  }

  /**
   * 查询成员信息列表（团队成员均可查看成员名单，管理操作需要 spaceUser:manage 权限）
   */
  @PostMapping("/list")
  @SaSpaceCheckPermission(value = SpaceUserPermissionConstant.PICTURE_VIEW)
  public BaseResponse<List<SpaceUserVO>> listSpaceUser(@RequestBody SpaceUserQueryRequest spaceUserQueryRequest,
      HttpServletRequest request) {
    ThrowUtils.throwIf(spaceUserQueryRequest == null, ErrorCode.PARAMS_ERROR);
    List<SpaceUser> spaceUserList = spaceUserService.list(
        spaceUserService.getQueryWrapper(spaceUserQueryRequest));
    return ResultUtils.success(spaceUserService.getSpaceUserVOList(spaceUserList));
  }

  /**
   * 编辑成员信息（设置权限）
   */
  @PostMapping("/edit")
  @SaSpaceCheckPermission(value = SpaceUserPermissionConstant.SPACE_USER_MANAGE)
  public BaseResponse<Boolean> editSpaceUser(@RequestBody SpaceUserEditRequest spaceUserEditRequest,
      HttpServletRequest request) {
    if (spaceUserEditRequest == null || spaceUserEditRequest.getId() <= 0) {
      throw new BusinessException(ErrorCode.PARAMS_ERROR);
    }
    // 将实体类和 DTO 进行转换
    SpaceUser spaceUser = new SpaceUser();
    BeanUtils.copyProperties(spaceUserEditRequest, spaceUser);
    // 数据校验
    spaceUserService.validSpaceUser(spaceUser, false);
    // 判断是否存在
    long id = spaceUserEditRequest.getId();
    SpaceUser oldSpaceUser = spaceUserService.getById(id);
    ThrowUtils.throwIf(oldSpaceUser == null, ErrorCode.NOT_FOUND_ERROR);
    Space space = spaceService.getById(oldSpaceUser.getSpaceId());
    if (space != null && oldSpaceUser.getUserId().equals(space.getUserId())
        && StrUtil.isNotBlank(spaceUser.getSpaceRole())
        && !spaceUser.getSpaceRole().equals(oldSpaceUser.getSpaceRole())) {
      throw new BusinessException(ErrorCode.OPERATION_ERROR, "不能修改空间创建者的角色");
    }
    // 操作数据库
    boolean result = spaceUserService.updateById(spaceUser);
    ThrowUtils.throwIf(!result, ErrorCode.OPERATION_ERROR);
    return ResultUtils.success(true);
  }

  /**
   * 查询我加入的团队空间列表
   */
  @PostMapping("/list/my")
  public BaseResponse<List<SpaceUserVO>> listMyTeamSpace(HttpServletRequest request) {
    User loginUser = userService.getLoginUser(request);
    SpaceUserQueryRequest spaceUserQueryRequest = new SpaceUserQueryRequest();
    spaceUserQueryRequest.setUserId(loginUser.getId());
    List<SpaceUser> spaceUserList = spaceUserService.list(
        spaceUserService.getQueryWrapper(spaceUserQueryRequest));
    return ResultUtils.success(spaceUserService.getSpaceUserVOList(spaceUserList));
  }

  /**
   * 获取团队空间邀请码（空间管理员可用，不存在时自动生成）
   */
  @PostMapping("/invite-code")
  @SaSpaceCheckPermission(value = SpaceUserPermissionConstant.SPACE_USER_MANAGE)
  public BaseResponse<String> getSpaceInviteCode(@RequestBody SpaceInviteCodeRequest spaceInviteCodeRequest) {
    ThrowUtils.throwIf(spaceInviteCodeRequest == null
        || spaceInviteCodeRequest.getSpaceId() == null
        || spaceInviteCodeRequest.getSpaceId() <= 0, ErrorCode.PARAMS_ERROR);
    String inviteCode = spaceService.getOrCreateInviteCode(spaceInviteCodeRequest.getSpaceId());
    return ResultUtils.success(inviteCode);
  }

  /**
   * 重置团队空间邀请码（旧邀请码立即失效）
   */
  @PostMapping("/invite-code/reset")
  @SaSpaceCheckPermission(value = SpaceUserPermissionConstant.SPACE_USER_MANAGE)
  public BaseResponse<String> resetSpaceInviteCode(@RequestBody SpaceInviteCodeRequest spaceInviteCodeRequest) {
    ThrowUtils.throwIf(spaceInviteCodeRequest == null
        || spaceInviteCodeRequest.getSpaceId() == null
        || spaceInviteCodeRequest.getSpaceId() <= 0, ErrorCode.PARAMS_ERROR);
    String inviteCode = spaceService.resetInviteCode(spaceInviteCodeRequest.getSpaceId());
    return ResultUtils.success(inviteCode);
  }

  /**
   * 通过邀请码加入团队空间（默认以浏览者角色加入）
   */
  @PostMapping("/join")
  public BaseResponse<Long> joinSpace(@RequestBody SpaceJoinRequest spaceJoinRequest,
      HttpServletRequest request) {
    ThrowUtils.throwIf(spaceJoinRequest == null || StrUtil.isBlank(spaceJoinRequest.getInviteCode()),
        ErrorCode.PARAMS_ERROR, "邀请码不能为空");
    User loginUser = userService.getLoginUser(request);
    Long spaceId = spaceUserService.joinSpace(spaceJoinRequest.getInviteCode(), loginUser);
    return ResultUtils.success(spaceId);
  }
}
