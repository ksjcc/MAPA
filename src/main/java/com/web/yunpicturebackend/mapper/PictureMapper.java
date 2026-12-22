package com.web.yunpicturebackend.mapper;

import java.util.List;

import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.web.yunpicturebackend.model.entity.Picture;

public interface PictureMapper extends BaseMapper<Picture> {
  /**
   * 全文召回。q 由 {@code QueryTermExtractor#buildBooleanFulltextQuery} 组装为
   * 「"绿色羽毛" "紫色眼圈" "鸽子"」形式的 BOOLEAN 查询串。
   * <p>
   * 不用 NATURAL LANGUAGE MODE：该模式会把出现在超过 50% 行里的词当停用词，
   * 图库只有几张图时几乎整句都会被丢弃，导致明明描述完全一致却召回 0 条。
   */
  @Select("""
      SELECT id FROM picture
      WHERE isDelete = 0
        AND MATCH(aiOcrText, aiDescription, name) AGAINST(#{q} IN BOOLEAN MODE)
      ORDER BY MATCH(aiOcrText, aiDescription, name) AGAINST(#{q} IN BOOLEAN MODE) DESC
      LIMIT #{limit}
      """)
  List<Long> searchByFulltext(@Param("q") String q, @Param("limit") int limit);
}
