package com.web.yunpicturebackend.Service;

import java.util.List;

import com.baomidou.mybatisplus.extension.service.IService;
import com.web.yunpicturebackend.model.dto.folder.FolderAddRequest;
import com.web.yunpicturebackend.model.dto.folder.FolderMovePictureRequest;
import com.web.yunpicturebackend.model.dto.folder.FolderUpdateRequest;
import com.web.yunpicturebackend.model.entity.SpaceFolder;
import com.web.yunpicturebackend.model.entity.User;
import com.web.yunpicturebackend.model.vo.SpaceFolderVO;

public interface SpaceFolderService extends IService<SpaceFolder> {

  List<SpaceFolderVO> listFolderBySpaceId(Long spaceId, User loginUser);

  long addFolder(FolderAddRequest request, User loginUser);

  boolean updateFolder(FolderUpdateRequest request, User loginUser);

  boolean deleteFolder(Long id, User loginUser);

  boolean movePicture(FolderMovePictureRequest request, User loginUser);
}
