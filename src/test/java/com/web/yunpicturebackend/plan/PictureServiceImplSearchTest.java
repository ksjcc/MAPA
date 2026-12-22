package com.web.yunpicturebackend.plan;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.Collections;
import java.util.List;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;

import org.apache.ibatis.builder.MapperBuilderAssistant;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

import com.web.yunpicturebackend.Service.impl.PictureServiceImpl;
import com.web.yunpicturebackend.agent.embedding.EmbeddingApi;
import com.web.yunpicturebackend.agent.plan.PlanScope;
import com.web.yunpicturebackend.manager.vector.MilvusManager;
import com.web.yunpicturebackend.mapper.PictureMapper;
import com.web.yunpicturebackend.model.entity.Picture;

/**
 * 语义召回内部三路降级：任意一路不可用都不能让整个 searchIds 返回 0。
 */
@ExtendWith(MockitoExtension.class)
class PictureServiceImplSearchTest {

  private static final String QUERY = "找一个一只绿色羽毛、紫色眼圈的鸽子站在剥开的香蕉上";

  static {
    // 单元测试不启动 Spring，手动初始化 MyBatis-Plus 的 Lambda 实体元数据
    TableInfoHelper.initTableInfo(
        new MapperBuilderAssistant(new MybatisConfiguration(), ""), Picture.class);
  }

  @Mock
  private EmbeddingApi embeddingApi;

  @Mock
  private MilvusManager milvusManager;

  @Mock
  private PictureMapper pictureMapper;

  private PictureServiceImpl pictureService;

  @BeforeEach
  void setUp() {
    pictureService = new PictureServiceImpl(embeddingApi);
    ReflectionTestUtils.setField(pictureService, "milvusmanager", milvusManager);
    ReflectionTestUtils.setField(pictureService, "pictureMapper", pictureMapper);
    // ServiceImpl#list 最终走 baseMapper.selectList
    ReflectionTestUtils.setField(pictureService, "baseMapper", pictureMapper);
  }

  @Test
  @DisplayName("向量与全文都不可用时，短关键词 LIKE 仍能召回")
  void likeFallbackWhenVectorAndFulltextUnavailable() {
    Picture picture = new Picture();
    picture.setId(42L);

    when(embeddingApi.textEmbedding(anyString())).thenReturn(Collections.emptyList());
    when(milvusManager.searchIds(anyList(), anyInt())).thenThrow(new RuntimeException("milvus down"));
    when(pictureMapper.searchByFulltext(anyString(), anyInt()))
        .thenThrow(new RuntimeException("fulltext index missing"));
    when(pictureMapper.selectList(any())).thenReturn(List.of(picture));

    List<Long> ids = pictureService.searchIds(QUERY, 10, PlanScope.ofSpace(123L));

    assertEquals(List.of(42L), ids);
    verify(pictureMapper).selectList(any());
  }

  @Test
  @DisplayName("全文召回使用拆词后的 BOOLEAN 查询串，而不是整句自然语言")
  void fulltextUsesBooleanTermQuery() {
    Picture picture = new Picture();
    picture.setId(42L);

    when(embeddingApi.textEmbedding(anyString())).thenReturn(Collections.emptyList());
    when(milvusManager.searchIds(anyList(), anyInt())).thenThrow(new RuntimeException("milvus down"));
    when(pictureMapper.searchByFulltext(anyString(), anyInt())).thenReturn(List.of(42L));
    when(pictureMapper.selectList(any())).thenReturn(List.of(picture));

    List<Long> ids = pictureService.searchIds(QUERY, 10, PlanScope.ofSpace(123L));

    ArgumentCaptor<String> fulltextQuery = ArgumentCaptor.forClass(String.class);
    verify(pictureMapper).searchByFulltext(fulltextQuery.capture(), anyInt());
    String q = fulltextQuery.getValue();
    assertTrue(q.contains("\"绿色羽毛\""), q);
    assertTrue(q.contains("\"紫色眼圈\""), q);
    assertTrue(q.contains("\"鸽子\""), q);
    assertTrue(q.contains("\"香蕉\""), q);
    assertEquals(List.of(42L), ids);
  }
}
