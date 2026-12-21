package com.web.yunpicturebackend.Service.impl;

import java.util.List;
import java.util.stream.Collectors;

import javax.annotation.Resource;

import org.springframework.stereotype.Service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.web.yunpicturebackend.Service.SpaceFolderService;
import com.web.yunpicturebackend.Service.SpaceService;
import com.web.yunpicturebackend.exception.BusinessException;
import com.web.yunpicturebackend.exception.ErrorCode;
import com.web.yunpicturebackend.exception.ThrowUtils;
import com.web.yunpicturebackend.manager.auth.SpaceUserAuthManager;
import com.web.yunpicturebackend.manager.auth.model.SpaceUserPermissionConstant;
import com.web.yunpicturebackend.mapper.PictureMapper;
import com.web.yunpicturebackend.mapper.SpaceFolderMapper;
import com.web.yunpicturebackend.model.dto.folder.FolderAddRequest;
import com.web.yunpicturebackend.model.dto.folder.FolderMovePictureRequest;
import com.web.yunpicturebackend.model.dto.folder.FolderUpdateRequest;
import com.web.yunpicturebackend.model.entity.Picture;
import com.web.yunpicturebackend.model.entity.Space;
import com.web.yunpicturebackend.model.entity.SpaceFolder;
import com.web.yunpicturebackend.model.entity.User;
import com.web.yunpicturebackend.model.vo.SpaceFolderVO;

import cn.hutool.core.util.ObjUtil;
import cn.hutool.core.util.StrUtil;

@Service
public class SpaceFolderServiceImpl extends ServiceImpl<SpaceFolderMapper, SpaceFolder>
    implements SpaceFolderService {

  @Resource
  private SpaceService spaceService;

  @Resource
  private SpaceUserAuthManager spaceUserAuthManager;

  @Resource
  private PictureMapper pictureMapper;

  @Override
  public List<SpaceFolderVO> listFolderBySpaceId(Long spaceId, User loginUser) {
    ThrowUtils.throwIf(spaceId == null || spaceId <= 0, ErrorCode.PARAMS_ERROR, "空间 id 非法");
    checkSpace(spaceId, loginUser, false);
    List<SpaceFolder> folders = this.lambdaQuery()
        .eq(SpaceFolder::getSpaceId, spaceId)
        .orderByAsc(SpaceFolder::getCreateTime)
        .list();
    return folders.stream().map(folder -> {
      SpaceFolderVO vo = new SpaceFolderVO();
      vo.setId(folder.getId());
      vo.setSpaceId(folder.getSpaceId());
      vo.setParentId(folder.getParentId() == null ? 0L : folder.getParentId());
      vo.setName(folder.getName());
      vo.setUserId(folder.getUserId());
      vo.setCreateTime(folder.getCreateTime());
      vo.setUpdateTime(folder.getUpdateTime());
      Long count = pictureMapper.selectCount(new LambdaQueryWrapper<Picture>()
          .eq(Picture::getFolderId, folder.getId()));
      vo.setPictureCount(count == null ? 0L : count);
      return vo;
    }).collect(Collectors.toList());
  }

  @Override
  public long addFolder(FolderAddRequest request, User loginUser) {
    ThrowUtils.throwIf(request == null || request.getSpaceId() == null,
        ErrorCode.PARAMS_ERROR, "空间 id 不能为空");
    String name = validName(request.getName());
    checkSpace(request.getSpaceId(), loginUser, true);
    Long parentId = request.getParentId() == null ? 0L : request.getParentId();
    if (parentId < 0) {
      throw new BusinessException(ErrorCode.PARAMS_ERROR, "父目录 id 非法");
    }
    if (parentId > 0) {
      SpaceFolder parent = this.getById(parentId);
      ThrowUtils.throwIf(parent == null, ErrorCode.NOT_FOUND_ERROR, "父目录不存在");
      ThrowUtils.throwIf(!request.getSpaceId().equals(parent.getSpaceId()),
          ErrorCode.PARAMS_ERROR, "父目录不属于当前空间");
    }
    boolean duplicate = this.lambdaQuery()
        .eq(SpaceFolder::getSpaceId, request.getSpaceId())
        .eq(SpaceFolder::getParentId, parentId)
        .eq(SpaceFolder::getName, name)
        .exists();
    ThrowUtils.throwIf(duplicate, ErrorCode.OPERATION_ERROR, "同级目录下已存在同名目录");

    SpaceFolder folder = new SpaceFolder();
    folder.setSpaceId(request.getSpaceId());
    folder.setParentId(parentId);
    folder.setName(name);
    folder.setUserId(loginUser.getId());
    boolean result = this.save(folder);
    ThrowUtils.throwIf(!result, ErrorCode.OPERATION_ERROR, "创建目录失败");
    return folder.getId();
  }

  @Override
  public boolean updateFolder(FolderUpdateRequest request, User loginUser) {
    ThrowUtils.throwIf(request == null || request.getId() == null || request.getId() <= 0,
        ErrorCode.PARAMS_ERROR, "目录 id 非法");
    SpaceFolder oldFolder = this.getById(request.getId());
    ThrowUtils.throwIf(oldFolder == null, ErrorCode.NOT_FOUND_ERROR, "目录不存在");
    String name = validName(request.getName());
    checkSpace(oldFolder.getSpaceId(), loginUser, true);
    boolean duplicate = this.lambdaQuery()
        .eq(SpaceFolder::getSpaceId, oldFolder.getSpaceId())
        .eq(SpaceFolder::getParentId, oldFolder.getParentId())
        .eq(SpaceFolder::getName, name)
        .ne(SpaceFolder::getId, oldFolder.getId())
        .exists();
    ThrowUtils.throwIf(duplicate, ErrorCode.OPERATION_ERROR, "同级目录下已存在同名目录");
    SpaceFolder update = new SpaceFolder();
    update.setId(oldFolder.getId());
    update.setName(name);
    boolean result = this.updateById(update);
    ThrowUtils.throwIf(!result, ErrorCode.OPERATION_ERROR, "重命名目录失败");
    return true;
  }

  @Override
  public boolean deleteFolder(Long id, User loginUser) {
    ThrowUtils.throwIf(id == null || id <= 0, ErrorCode.PARAMS_ERROR, "目录 id 非法");
    SpaceFolder folder = this.getById(id);
    ThrowUtils.throwIf(folder == null, ErrorCode.NOT_FOUND_ERROR, "目录不存在");
    checkSpace(folder.getSpaceId(), loginUser, true);
    boolean hasChildren = this.lambdaQuery()
        .eq(SpaceFolder::getSpaceId, folder.getSpaceId())
        .eq(SpaceFolder::getParentId, id)
        .exists();
    ThrowUtils.throwIf(hasChildren, ErrorCode.OPERATION_ERROR, "目录下还有子目录，请先删除子目录");
    Long pictureCount = pictureMapper.selectCount(new LambdaQueryWrapper<Picture>()
        .eq(Picture::getFolderId, id));
    ThrowUtils.throwIf(pictureCount != null && pictureCount > 0,
        ErrorCode.OPERATION_ERROR, "目录下还有图片，请先移动图片");
    boolean result = this.removeById(id);
    ThrowUtils.throwIf(!result, ErrorCode.OPERATION_ERROR, "删除目录失败");
    return true;
  }

  @Override
  public boolean movePicture(FolderMovePictureRequest request, User loginUser) {
    ThrowUtils.throwIf(request == null || request.getPictureId() == null
        || request.getPictureId() <= 0, ErrorCode.PARAMS_ERROR, "图片 id 非法");
    Picture picture = pictureMapper.selectById(request.getPictureId());
    ThrowUtils.throwIf(picture == null, ErrorCode.NOT_FOUND_ERROR, "图片不存在");
    Long spaceId = picture.getSpaceId();
    ThrowUtils.throwIf(spaceId == null, ErrorCode.PARAMS_ERROR, "只能移动空间内的图片");
    checkSpace(spaceId, loginUser, true);
    if (request.getFolderId() != null) {
      SpaceFolder folder = this.getById(request.getFolderId());
      ThrowUtils.throwIf(folder == null, ErrorCode.NOT_FOUND_ERROR, "目标目录不存在");
      ThrowUtils.throwIf(!spaceId.equals(folder.getSpaceId()),
          ErrorCode.PARAMS_ERROR, "目标目录不属于当前空间");
    }
    int rows = pictureMapper.update(null, new LambdaUpdateWrapper<Picture>()
        .eq(Picture::getId, picture.getId())
        .set(Picture::getFolderId, request.getFolderId()));
    ThrowUtils.throwIf(rows <= 0, ErrorCode.OPERATION_ERROR, "移动图片失败");
    return true;
  }

  private String validName(String name) {
    ThrowUtils.throwIf(StrUtil.isBlank(name), ErrorCode.PARAMS_ERROR, "目录名称不能为空");
    String trimmed = name.trim();
    ThrowUtils.throwIf(trimmed.length() > 60, ErrorCode.PARAMS_ERROR, "目录名称不能超过 60 个字符");
    return trimmed;
  }

  private void checkSpace(Long spaceId, User loginUser, boolean write) {
    ThrowUtils.throwIf(loginUser == null, ErrorCode.NO_AUTH_ERROR);
    Space space = spaceService.getById(spaceId);
    ThrowUtils.throwIf(space == null, ErrorCode.NOT_FOUND_ERROR, "空间不存在");
    List<String> permissions = spaceUserAuthManager.getPermissionList(space, loginUser);
    boolean canView = permissions.contains(SpaceUserPermissionConstant.PICTURE_VIEW);
    boolean canEdit = permissions.contains(SpaceUserPermissionConstant.FOLDER_MANAGE);
    ThrowUtils.throwIf(write ? !canEdit : !canView, ErrorCode.NO_AUTH_ERROR);
  }
}
