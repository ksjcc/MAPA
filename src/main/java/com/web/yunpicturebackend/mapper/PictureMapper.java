package com.web.yunpicturebackend.mapper;

import java.util.List;

import org.apache.ibatis.annotations.Select;
import org.springframework.data.repository.query.Param;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.web.yunpicturebackend.model.entity.Picture;

public interface PictureMapper extends BaseMapper<Picture> {
  @Select("""
      SELECT id FROM picture
      WHERE isDelete = 0
        AND MATCH(aiOcrText, aiDescription, name) AGAINST(#{q} IN NATURAL LANGUAGE MODE)
      ORDER BY MATCH(aiOcrText, aiDescription, name) AGAINST(#{q} IN NATURAL LANGUAGE MODE) DESC
      LIMIT #{limit}
      """)
  List<Long> searchByFulltext(@Param("q") String q, @Param("limit") int limit);
}
