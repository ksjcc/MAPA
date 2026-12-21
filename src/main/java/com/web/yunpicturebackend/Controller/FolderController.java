package com.web.yunpicturebackend.Controller;

import java.util.List;

import javax.annotation.Resource;
import javax.servlet.http.HttpServletRequest;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.web.yunpicturebackend.Service.SpaceFolderService;
import com.web.yunpicturebackend.Service.UserService;
import com.web.yunpicturebackend.common.BaseResponse;
import com.web.yunpicturebackend.common.DeleteRequest;
import com.web.yunpicturebackend.common.ResultUtils;
import com.web.yunpicturebackend.exception.ErrorCode;
import com.web.yunpicturebackend.exception.ThrowUtils;
import com.web.yunpicturebackend.model.dto.folder.FolderAddRequest;
import com.web.yunpicturebackend.model.dto.folder.FolderMovePictureRequest;
import com.web.yunpicturebackend.model.dto.folder.FolderUpdateRequest;
import com.web.yunpicturebackend.model.entity.User;
import com.web.yunpicturebackend.model.vo.SpaceFolderVO;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;

/**
 * 空间分类目录接口（支持嵌套）
 */
@Tag(name = "空间目录接口")
@RestController
@RequestMapping("/folder")
public class FolderController {

  @Resource
  private SpaceFolderService spaceFolderService;

  @Resource
  private UserService userService;

  @Operation(summary = "获取空间目录列表")
  @GetMapping("/list")
  public BaseResponse<List<SpaceFolderVO>> listFolder(@RequestParam Long spaceId,
      HttpServletRequest request) {
    ThrowUtils.throwIf(spaceId == null || spaceId <= 0, ErrorCode.PARAMS_ERROR, "空间 id 非法");
    User loginUser = userService.getLoginUser(request);
    return ResultUtils.success(spaceFolderService.listFolderBySpaceId(spaceId, loginUser));
  }

  @Operation(summary = "创建分类目录")
  @PostMapping("/add")
  public BaseResponse<Long> addFolder(@RequestBody FolderAddRequest folderAddRequest,
      HttpServletRequest request) {
    User loginUser = userService.getLoginUser(request);
    return ResultUtils.success(spaceFolderService.addFolder(folderAddRequest, loginUser));
  }

  @Operation(summary = "重命名分类目录")
  @PostMapping("/update")
  public BaseResponse<Boolean> updateFolder(@RequestBody FolderUpdateRequest folderUpdateRequest,
      HttpServletRequest request) {
    User loginUser = userService.getLoginUser(request);
    return ResultUtils.success(spaceFolderService.updateFolder(folderUpdateRequest, loginUser));
  }

  @Operation(summary = "删除分类目录")
  @PostMapping("/delete")
  public BaseResponse<Boolean> deleteFolder(@RequestBody DeleteRequest deleteRequest,
      HttpServletRequest request) {
    ThrowUtils.throwIf(deleteRequest == null, ErrorCode.PARAMS_ERROR);
    User loginUser = userService.getLoginUser(request);
    return ResultUtils.success(spaceFolderService.deleteFolder(deleteRequest.getId(), loginUser));
  }

  @Operation(summary = "移动图片到目录")
  @PostMapping("/move-picture")
  public BaseResponse<Boolean> movePicture(@RequestBody FolderMovePictureRequest request,
      HttpServletRequest httpServletRequest) {
    User loginUser = userService.getLoginUser(httpServletRequest);
    return ResultUtils.success(spaceFolderService.movePicture(request, loginUser));
  }
}
