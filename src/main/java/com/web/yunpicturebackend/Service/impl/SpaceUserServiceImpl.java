package com.web.yunpicturebackend.Service.impl;

import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collector;
import java.util.stream.Collectors;

import javax.annotation.Resource;
import javax.servlet.http.HttpServletRequest;

import com.web.yunpicturebackend.Service.SpaceService;
import com.web.yunpicturebackend.Service.SpaceUserService;
import com.web.yunpicturebackend.Service.UserService;
import com.web.yunpicturebackend.exception.BusinessException;
import com.web.yunpicturebackend.exception.ErrorCode;
import com.web.yunpicturebackend.exception.ThrowUtils;
import com.web.yunpicturebackend.manager.auth.SpaceUserAuthManager;

import org.springframework.beans.BeanUtils;
import org.springframework.context.annotation.Lazy; // 添加此行

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.web.yunpicturebackend.mapper.SpaceUserMapper;
import com.web.yunpicturebackend.model.dto.space.SpaceQueryRequest;
import com.web.yunpicturebackend.model.dto.spaceuser.SpaceUserAddRequest;
import com.web.yunpicturebackend.model.dto.spaceuser.SpaceUserQueryRequest;
import com.web.yunpicturebackend.model.entity.Space;
import com.web.yunpicturebackend.model.entity.SpaceUser;
import com.web.yunpicturebackend.model.entity.User;
import com.web.yunpicturebackend.model.enums.SpaceRoleEnum;
import com.web.yunpicturebackend.model.enums.SpaceTypeEnum;
import com.web.yunpicturebackend.model.vo.SpaceUserVO;
import com.web.yunpicturebackend.model.vo.SpaceVO;
import com.web.yunpicturebackend.model.vo.UserVO;

import cn.hutool.core.collection.CollUtil;
import cn.hutool.core.util.ObjUtil;
import cn.hutool.core.util.ObjectUtil;
import cn.hutool.core.util.StrUtil;
import lombok.extern.slf4j.Slf4j;

import org.springframework.stereotype.Service;

@Service
@Slf4j
public class SpaceUserServiceImpl extends ServiceImpl<SpaceUserMapper, SpaceUser> implements SpaceUserService {

  @Resource
  private UserService userService;
  @Lazy // 添加此行
  @Resource
  private SpaceService spaceService;
  @Lazy
  @Resource
  private SpaceUserAuthManager spaceUserAuthManager;

  @Override
  public long addSpaceUser(SpaceUserAddRequest spaceUserAddRequest) {
    ThrowUtils.throwIf(spaceUserAddRequest == null, ErrorCode.PARAMS_ERROR);
    SpaceUser spaceUser = new SpaceUser();
    BeanUtils.copyProperties(spaceUserAddRequest, spaceUser);
    // 未指定角色时默认按浏览者添加
    if (StrUtil.isBlank(spaceUser.getSpaceRole())) {
      spaceUser.setSpaceRole(SpaceRoleEnum.VIEWER.getValue());
    }
    validSpaceUser(spaceUser, true);
    SpaceUser existSpaceUser = this.lambdaQuery()
        .eq(SpaceUser::getSpaceId, spaceUser.getSpaceId())
        .eq(SpaceUser::getUserId, spaceUser.getUserId())
        .one();
    ThrowUtils.throwIf(existSpaceUser != null, ErrorCode.PARAMS_ERROR, "该用户已是空间成员");
    boolean result = this.save(spaceUser);
    ThrowUtils.throwIf(!result, ErrorCode.OPERATION_ERROR);
    return spaceUser.getId();
  }

  @Override
  public void validSpaceUser(SpaceUser spaceUser, boolean add) {
    ThrowUtils.throwIf(spaceUser == null, ErrorCode.PARAMS_ERROR);
    Long spaceId = spaceUser.getSpaceId();
    Long userId = spaceUser.getUserId();
    if (add) {
      ThrowUtils.throwIf(ObjectUtil.hasEmpty(spaceId, userId), ErrorCode.PARAMS_ERROR);
      User user = userService.getById(userId);
      ThrowUtils.throwIf(user == null, ErrorCode.NOT_FOUND_ERROR);
      Space space = spaceService.getById(spaceId);
      ThrowUtils.throwIf(space == null, ErrorCode.NOT_FOUND_ERROR);
      ThrowUtils.throwIf(!Objects.equals(space.getSpaceType(), SpaceTypeEnum.TEAM.getValue()),
          ErrorCode.PARAMS_ERROR, "仅团队空间支持成员管理");
    }
    // 校验空间角色是否存在
    String spaceRole = spaceUser.getSpaceRole();
    if (StrUtil.isNotBlank(spaceRole) && SpaceRoleEnum.getEnumByValue(spaceRole) == null) {
      throw new BusinessException(ErrorCode.PARAMS_ERROR, "空间角色不存在");
    }
  }

  @Override
  public SpaceUserVO getSpaceUserVO(SpaceUser spaceUser, HttpServletRequest request) {
    // 对象转封装类
    SpaceUserVO spaceUserVO = SpaceUserVO.objToVo(spaceUser);
    Long userId = spaceUser.getUserId();
    if (userId != null && userId > 0) {
      User user = userService.getById(userId);
      UserVO userVO = UserVO.objToVo(user);
      spaceUserVO.setUser(userVO);
    }
    // 关联查询空间信息
    Long spaceId = spaceUser.getSpaceId();
    if (spaceId != null && spaceId > 0) {
      Space space = spaceService.getById(spaceId);
      SpaceVO spaceVO = spaceService.getSpaceVO(space, request);
      if (spaceVO != null) {
        spaceVO.setPermissionList(spaceUserAuthManager.getPermissionsByRole(spaceUser.getSpaceRole()));
      }
      spaceUserVO.setSpace(spaceVO);
    }
    return spaceUserVO;
  }

  @Override
  public List<SpaceUserVO> getSpaceUserVOList(List<SpaceUser> spaceUserList) {
    // 判断输入列表是否为空
    if (CollUtil.isEmpty(spaceUserList)) {
      return Collections.emptyList();
    }
    // 对象列表 => 封装对象列表
    List<SpaceUserVO> spaceUserVOList = spaceUserList.stream().map(SpaceUserVO::objToVo).collect(Collectors.toList());
    // 1. 收集需要关联查询的用户 ID 和空间 ID
    Set<Long> spaceIdSet = spaceUserList.stream().map(SpaceUser::getSpaceId).collect(Collectors.toSet());
    Set<Long> userIdSet = spaceUserList.stream().map(SpaceUser::getUserId).collect(Collectors.toSet());
    // 2. 批量查询用户和空间
    Map<Long, List<User>> userIdUserListMap = userService.listByIds(userIdSet).stream()
        .collect(Collectors.groupingBy(User::getId));
    Map<Long, List<Space>> spaceIdSpaceListMap = spaceService.listByIds(spaceIdSet).stream()
        .collect(Collectors.groupingBy(Space::getId));
    // 3. 填充 SpaceUserVO 的用户和空间信息
    spaceUserVOList.forEach(spaceUserVO -> {
      Long userId = spaceUserVO.getUserId();
      Long spaceId = spaceUserVO.getSpaceId();
      User user = new User();
      if (userIdUserListMap.containsKey(userId)) {
        user = userIdUserListMap.get(userId).get(0);
      }
      spaceUserVO.setUser(userService.getUserVO(user));
      Space space = null;
      if (spaceIdSpaceListMap.containsKey(spaceId)) {
        space = spaceIdSpaceListMap.get(spaceId).get(0);
      }
      SpaceVO spaceVO = SpaceVO.objToVo(space);
      if (spaceVO != null) {
        // 让前端可以直接根据当前成员角色对应的权限码判断可执行的操作
        spaceVO.setPermissionList(spaceUserAuthManager.getPermissionsByRole(spaceUserVO.getSpaceRole()));
      }
      spaceUserVO.setSpace(spaceVO);
    });
    return spaceUserVOList;
  }

  @Override
  public QueryWrapper<SpaceUser> getQueryWrapper(SpaceUserQueryRequest spaceUserQueryRequest) {
    QueryWrapper<SpaceUser> queryWrapper = new QueryWrapper<>();
    if (spaceUserQueryRequest == null) {
      return queryWrapper;
    }
    // 从对象中取值
    Long id = spaceUserQueryRequest.getId();
    Long spaceId = spaceUserQueryRequest.getSpaceId();
    Long userId = spaceUserQueryRequest.getUserId();
    String spaceRole = spaceUserQueryRequest.getSpaceRole();
    queryWrapper.eq(ObjUtil.isNotEmpty(id), "id", id);
    queryWrapper.eq(ObjUtil.isNotEmpty(spaceId), "spaceId", spaceId);
    queryWrapper.eq(ObjUtil.isNotEmpty(userId), "userId", userId);
    queryWrapper.eq(ObjUtil.isNotEmpty(spaceRole), "spaceRole", spaceRole);
    return queryWrapper;
  }

  @Override
  public Long joinSpace(String inviteCode, User loginUser) {
    ThrowUtils.throwIf(StrUtil.isBlank(inviteCode), ErrorCode.PARAMS_ERROR, "邀请码不能为空");
    ThrowUtils.throwIf(loginUser == null || loginUser.getId() == null, ErrorCode.NO_AUTH_ERROR);
    String code = inviteCode.trim().toUpperCase();
    Space space = spaceService.lambdaQuery()
        .eq(Space::getInviteCode, code)
        .one();
    ThrowUtils.throwIf(space == null, ErrorCode.NOT_FOUND_ERROR, "邀请码无效或已失效");
    ThrowUtils.throwIf(!Objects.equals(space.getSpaceType(), SpaceTypeEnum.TEAM.getValue()),
        ErrorCode.PARAMS_ERROR, "仅团队空间支持邀请码加入");
    Long spaceId = space.getId();
    Long userId = loginUser.getId();
    // 同一空间的加入操作加锁，避免并发下产生重复成员记录（数据库也有唯一索引兜底）
    synchronized (String.valueOf(spaceId).intern()) {
      SpaceUser existSpaceUser = this.lambdaQuery()
          .eq(SpaceUser::getSpaceId, spaceId)
          .eq(SpaceUser::getUserId, userId)
          .one();
      if (existSpaceUser != null) {
        throw new BusinessException(ErrorCode.PARAMS_ERROR, "你已经是该空间成员");
      }
      SpaceUser spaceUser = new SpaceUser();
      spaceUser.setSpaceId(spaceId);
      spaceUser.setUserId(userId);
      // 通过邀请码加入默认是浏览者，空间管理员可在成员管理中调整角色
      spaceUser.setSpaceRole(SpaceRoleEnum.VIEWER.getValue());
      boolean result = this.save(spaceUser);
      ThrowUtils.throwIf(!result, ErrorCode.OPERATION_ERROR, "加入空间失败");
    }
    return spaceId;
  }
}
