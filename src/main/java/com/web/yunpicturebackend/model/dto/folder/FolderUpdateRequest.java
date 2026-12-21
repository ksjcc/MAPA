package com.web.yunpicturebackend.model.dto.folder;

import java.io.Serializable;

import lombok.Data;

@Data
public class FolderUpdateRequest implements Serializable {

  private Long id;

  private String name;

  private static final long serialVersionUID = 1L;
}
