package com.web.yunpicturebackend.plan;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.atLeastOnce;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.Collections;
import java.util.Date;
import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.apache.ibatis.builder.MapperBuilderAssistant;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.web.yunpicturebackend.Service.PictureService;
import com.web.yunpicturebackend.agent.jev.IntentTaxonomy.MoodFamily;
import com.web.yunpicturebackend.agent.jev.IntentTaxonomy.Specificity;
import com.web.yunpicturebackend.agent.plan.PlanExecutor;
import com.web.yunpicturebackend.agent.plan.PlanScope;
import com.web.yunpicturebackend.agent.plan.PlanSources;
import com.web.yunpicturebackend.agent.plan.PlanValidator;
import com.web.yunpicturebackend.agent.plan.QuerySpec;
import com.web.yunpicturebackend.agent.plan.TagVocabulary;
import com.web.yunpicturebackend.model.dto.plan.QueryGroup;
import com.web.yunpicturebackend.model.dto.plan.SearchIntent;
import com.web.yunpicturebackend.model.entity.Picture;
import com.web.yunpicturebackend.model.vo.PictureVO;
import com.web.yunpicturebackend.model.vo.assistant.AssistantPlanGroup;

/**
 * 回归：图库里已有一张描述完全匹配的图片，但向量/全文语义召回不可用、文本大模型方案也为空时，
 * 方案执行器仍必须通过规则拆词 + 关键词 LIKE 找到它。
 */
@ExtendWith(MockitoExtension.class)
class PlanExecutorTest {

  private static final String QUERY = "找一个一只绿色羽毛、紫色眼圈的鸽子站在剥开的香蕉上";

  private static final long SPACE_ID = 2133155136303489026L;

  private static final long PICTURE_ID = 2134995192030916610L;

  static {
    // 单元测试不启动 Spring，手动初始化 MyBatis-Plus 的 Lambda 实体元数据
    TableInfoHelper.initTableInfo(
        new MapperBuilderAssistant(new MybatisConfiguration(), ""), Picture.class);
  }

  @Mock
  private PictureService pictureService;

  private PlanExecutor executor;

  @BeforeEach
  void setUp() {
    executor = new PlanExecutor(pictureService);
  }

  @Test
  @DisplayName("语义召回为 0 时，兜底关键词能命中 AI 描述完全一致的鸽子图片")
  void keywordFallbackFindsSameDescriptionPicture() {
    SearchIntent intent = buildFallbackIntent(QUERY);
    Picture picture = pigeonPicture();

    // 语义/向量召回不可用 → 返回空
    when(pictureService.searchIds(anyString(), anyInt(), any(PlanScope.class)))
        .thenReturn(Collections.emptyList());
    // 要求必须有可用关键词（否则这条回归会静默退回 0）
    assertFalse(intent.getGroups().get(0).getKeywords().isEmpty());
    // 关键词 LIKE 召回返回目标图片
    when(pictureService.list(any(LambdaQueryWrapper.class))).thenReturn(List.of(picture));
    when(pictureService.listByIds(any())).thenReturn(List.of(picture));
    PictureVO pictureVO = new PictureVO();
    pictureVO.setId(PICTURE_ID);
    pictureVO.setName(picture.getName());
    pictureVO.setAiDescription(picture.getAiDescription());
    Page<PictureVO> voPage = new Page<>(1, 1, 1);
    voPage.setRecords(List.of(pictureVO));
    when(pictureService.getPictureVOPage(any(Page.class), isNull())).thenReturn(voPage);

    List<AssistantPlanGroup> groups = executor.execute(intent, PlanScope.ofSpace(SPACE_ID));

    assertEquals(1, groups.size());
    assertEquals(1, groups.get(0).getPictures().size(), "关键词兜底应该命中 1 张图片");
    assertEquals(PICTURE_ID, groups.get(0).getPictures().get(0).getId());
    verify(pictureService, atLeastOnce()).list(any(LambdaQueryWrapper.class));
  }

  @Test
  @DisplayName("绿色篮子里的苹果：只命中「绿色」的绿色动物必须被要素门禁过滤掉")
  void conceptGateFiltersGreenAnimalForBasketQuery() {
    String query = "找一个绿色的篮子里面有苹果";
    SearchIntent intent = buildFallbackIntent(query);
    Picture basket = picture(101L,
        "一个绿色的篮子里装着几个红苹果。", "[\"篮子\",\"苹果\"]");
    Picture greenAnimal = picture(102L,
        "一只绿色的鹦鹉站在树枝上，背景是绿色植物。", "[\"绿色\",\"鹦鹉\"]");

    // 模拟语义召回把「绿色动物」也召回进来
    when(pictureService.searchIds(anyString(), anyInt(), any(PlanScope.class)))
        .thenReturn(List.of(basket.getId(), greenAnimal.getId()));
    // 要素召回和关键词召回不参与，确保候选只来自语义召回，专门验证门禁
    when(pictureService.list(any(LambdaQueryWrapper.class))).thenReturn(Collections.emptyList());
    when(pictureService.listByIds(any())).thenReturn(List.of(basket, greenAnimal));
    Page<PictureVO> voPage = new Page<>(1, 2, 2);
    voPage.setRecords(List.of(toVO(basket), toVO(greenAnimal)));
    when(pictureService.getPictureVOPage(any(Page.class), isNull())).thenReturn(voPage);

    List<AssistantPlanGroup> groups = executor.execute(intent, PlanScope.ofSpace(SPACE_ID));

    assertEquals(1, groups.size());
    assertEquals(1, groups.get(0).getPictures().size(), "绿色动物不应出现在结果里");
    assertEquals(basket.getId(), groups.get(0).getPictures().get(0).getId());
  }

  @Test
  @DisplayName("流行度加权 + 尾部截断：只命中中心词的弱匹配会被低相关尾部过滤掉")
  void tailCutoffFiltersHeadOnlyMatch() {
    String query = "找一只紫色的鸽子";
    SearchIntent intent = buildFallbackIntent(query);
    Picture purple = picture(201L,
        "一只紫色的鸽子站在树枝上。", "[\"鸽子\"]");
    Picture white = picture(202L,
        "一只白色的鸽子站在树枝上。", "[\"鸽子\"]");

    when(pictureService.searchIds(anyString(), anyInt(), any(PlanScope.class)))
        .thenReturn(List.of(purple.getId(), white.getId()));
    when(pictureService.list(any(LambdaQueryWrapper.class))).thenReturn(Collections.emptyList());
    when(pictureService.listByIds(any())).thenReturn(List.of(purple, white));
    Page<PictureVO> voPage = new Page<>(1, 2, 2);
    voPage.setRecords(List.of(toVO(purple), toVO(white)));
    when(pictureService.getPictureVOPage(any(Page.class), isNull())).thenReturn(voPage);

    List<AssistantPlanGroup> groups = executor.execute(intent, PlanScope.ofSpace(SPACE_ID));

    assertEquals(1, groups.size());
    assertEquals(1, groups.get(0).getPictures().size(), "只命中中心词「鸽子」的白色鸽子应被尾部截断");
    assertEquals(purple.getId(), groups.get(0).getPictures().get(0).getId());
  }

  @Test
  @DisplayName("直接找图 FIND 保留多组召回，但最终只返回召回得分 top3")
  void findReturnsTopThree() {
    String query = "帮我找几张苹果的图片";
    SearchIntent intent = buildFallbackIntent(query, "FIND");
    List<Picture> apples = List.of(
        picture(301L, "一个红苹果放在厨房台面上。", "[\"苹果\"]"),
        picture(302L, "两个红苹果放在木桌上。", "[\"苹果\"]"),
        picture(303L, "一个青苹果放在篮子里。", "[\"苹果\"]"),
        picture(304L, "三个苹果堆在一起。", "[\"苹果\"]"),
        picture(305L, "切开一半的红苹果特写。", "[\"苹果\"]"));

    when(pictureService.searchIds(anyString(), anyInt(), any(PlanScope.class)))
        .thenReturn(apples.stream().map(Picture::getId).toList());
    when(pictureService.list(any(LambdaQueryWrapper.class))).thenReturn(Collections.emptyList());
    when(pictureService.listByIds(any())).thenReturn(apples);
    Page<PictureVO> voPage = new Page<>(1, apples.size(), apples.size());
    voPage.setRecords(apples.stream().map(this::toVO).toList());
    when(pictureService.getPictureVOPage(any(Page.class), isNull())).thenReturn(voPage);

    List<AssistantPlanGroup> groups = executor.execute(intent, PlanScope.ofSpace(SPACE_ID));
    int total = groups.stream().mapToInt(group -> group.getPictures().size()).sum();

    assertEquals(3, total, "直接找图只返回召回 top3");
    assertEquals("FIND", intent.getTask());
  }

  @Test
  @DisplayName("主体组合锚点：只有儿童或只有动物的图片不能进入「儿童与动物共处」分组")
  void anchorsFilterPartialSubjectMatches() {
    SearchIntent intent = new SearchIntent();
    intent.setRawQuery("儿童与动物共处");
    intent.setIntent("儿童与动物共处");
    intent.setTask("SEARCH");
    QueryGroup group = new QueryGroup();
    group.setId(1);
    group.setName("儿童与动物共处");
    group.setKeywords(new java.util.ArrayList<>(List.of("儿童", "动物")));
    group.setTags(new java.util.ArrayList<>());
    group.setAnchors(new java.util.ArrayList<>(List.of("儿童", "动物")));
    intent.setGroups(new java.util.ArrayList<>(List.of(group)));

    Picture childWithDog = picture(401L, "一个孩子蹲在草地上和一只小狗玩耍。", "[\"儿童\",\"动物\"]");
    Picture dogOnly = picture(402L, "一只黑色的小狗站在草地上。", "[\"动物\"]");

    when(pictureService.searchIds(anyString(), anyInt(), any(PlanScope.class)))
        .thenReturn(List.of(childWithDog.getId(), dogOnly.getId()));
    when(pictureService.list(any(LambdaQueryWrapper.class))).thenReturn(Collections.emptyList());
    when(pictureService.listByIds(any())).thenReturn(List.of(childWithDog, dogOnly));
    Page<PictureVO> voPage = new Page<>(1, 2, 2);
    voPage.setRecords(List.of(toVO(childWithDog), toVO(dogOnly)));
    when(pictureService.getPictureVOPage(any(Page.class), isNull())).thenReturn(voPage);

    List<AssistantPlanGroup> groups = executor.execute(intent, PlanScope.ofSpace(SPACE_ID));
    int total = groups.stream().mapToInt(item -> item.getPictures().size()).sum();

    assertEquals(1, groups.size());
    assertEquals(1, total, "只命中动物的图片应被主体锚点过滤");
    assertEquals(childWithDog.getId(), groups.get(0).getPictures().get(0).getId());
  }

  private SearchIntent buildFallbackIntent(String query) {
    return buildFallbackIntent(query, "SEARCH");
  }

  private SearchIntent buildFallbackIntent(String query, String task) {
    QuerySpec spec = new QuerySpec(query, task, null, List.of(), List.of(),
        "", MoodFamily.OTHER, Specificity.VAGUE, 3);
    return new PlanValidator().build(query, spec, task, Collections.emptyList(),
        null, TagVocabulary.empty(), PlanSources.RULE_DICTIONARY);
  }

  private Picture picture(long id, String description, String tags) {
    Picture picture = new Picture();
    picture.setId(id);
    picture.setName("test-" + id);
    picture.setIntroduction(description);
    picture.setSpaceId(SPACE_ID);
    picture.setReviewStatus(0);
    picture.setAiDescription(description);
    picture.setAiTags(tags);
    picture.setTags(tags);
    picture.setCreateTime(new Date());
    return picture;
  }

  private PictureVO toVO(Picture picture) {
    PictureVO pictureVO = new PictureVO();
    pictureVO.setId(picture.getId());
    pictureVO.setName(picture.getName());
    pictureVO.setAiDescription(picture.getAiDescription());
    return pictureVO;
  }

  private Picture pigeonPicture() {
    Picture picture = new Picture();
    picture.setId(PICTURE_ID);
    picture.setName("COCO_train2014_000000019151");
    picture.setIntroduction("一只绿色羽毛、紫色眼圈的鸽子站在剥开的香蕉上，背景为深色绿植。");
    picture.setSpaceId(SPACE_ID);
    picture.setReviewStatus(0);
    picture.setAiDescription("一只绿色羽毛、紫色眼圈的鸽子站在剥开的香蕉上，背景为深色绿植。");
    picture.setAiTags("[\"鸽子\",\"鸟类\",\"香蕉\"]");
    picture.setTags("[\"鸽子\",\"鸟类\",\"香蕉\"]");
    picture.setCreateTime(new Date());
    return picture;
  }
}
