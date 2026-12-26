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

import java.util.ArrayList;
import java.util.Collections;
import java.util.Date;
import java.util.List;
import java.util.Map;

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
import com.web.yunpicturebackend.agent.plan.CurationJudgeAgent;
import com.web.yunpicturebackend.agent.plan.CurationJudgeAgent.CurationVerdict;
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

  @Mock
  private CurationJudgeAgent curationJudgeAgent;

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
  @DisplayName("审美策展 Agent 判定跑题的图片会被剔除")
  void curationJudgeFiltersOffThemePicture() {
    String query = "帮我设计一个关于小孩童趣展示的图片搭配";
    SearchIntent intent = buildFallbackIntent(query, "SEARCH");
    Picture child = picture(501L, "一个孩子抱着泰迪熊开心地笑。", "[\"儿童\",\"玩具\",\"童趣\"]");
    Picture vase = picture(502L, "蓝白青花瓷花瓶放在桌上。", "[\"室内\",\"红色\",\"木椅\"]");

    when(pictureService.searchIds(anyString(), anyInt(), any(PlanScope.class)))
        .thenReturn(List.of(child.getId(), vase.getId()));
    when(pictureService.list(any(LambdaQueryWrapper.class))).thenReturn(Collections.emptyList());
    when(pictureService.listByIds(any())).thenReturn(List.of(child, vase));
    Page<PictureVO> voPage = new Page<>(1, 2, 2);
    voPage.setRecords(List.of(toVO(child), toVO(vase)));
    when(pictureService.getPictureVOPage(any(Page.class), isNull())).thenReturn(voPage);
    when(curationJudgeAgent.judge(any(), any(), any())).thenReturn(Map.of(
        child.getId(), new CurationVerdict(5, 4, 4, true, "贴合童趣主题"),
        vase.getId(), new CurationVerdict(1, 4, 1, false, "青花瓷与童趣主题跑题")));

    PlanExecutor judgedExecutor = new PlanExecutor(pictureService, curationJudgeAgent);
    List<AssistantPlanGroup> groups = judgedExecutor.execute(intent, PlanScope.ofSpace(SPACE_ID));
    int total = groups.stream().mapToInt(item -> item.getPictures().size()).sum();

    assertEquals(1, total, "被审美策展判定跑题的青花瓷应被剔除");
    assertEquals(child.getId(), groups.get(0).getPictures().get(0).getId());
  }

  @Test
  @DisplayName("配图方案单组候选足够时默认返回最多 4 张")
  void searchGroupReturnsUpToFourPictures() {
    SearchIntent intent = buildFallbackIntent("秋天氛围", "SEARCH");
    List<Picture> pictures = new ArrayList<>();
    Map<Long, CurationVerdict> verdicts = new java.util.LinkedHashMap<>();
    for (int i = 0; i < 6; i++) {
      long id = 601L + i;
      Picture item = picture(id, "秋天的落叶和暖阳画面" + i, "[\"秋天\",\"落叶\"]");
      pictures.add(item);
      verdicts.put(id, new CurationVerdict(4, 4, 4, true, "符合秋天氛围"));
    }
    when(pictureService.searchIds(anyString(), anyInt(), any(PlanScope.class)))
        .thenReturn(pictures.stream().map(Picture::getId).toList());
    when(pictureService.list(any(LambdaQueryWrapper.class))).thenReturn(Collections.emptyList());
    when(pictureService.listByIds(any())).thenReturn(pictures);
    Page<PictureVO> voPage = new Page<>(1, pictures.size(), pictures.size());
    voPage.setRecords(pictures.stream().map(this::toVO).toList());
    when(pictureService.getPictureVOPage(any(Page.class), isNull())).thenReturn(voPage);
    when(curationJudgeAgent.judge(any(), any(), any())).thenReturn(verdicts);

    PlanExecutor judgedExecutor = new PlanExecutor(pictureService, curationJudgeAgent);
    List<AssistantPlanGroup> groups = judgedExecutor.execute(intent, PlanScope.ofSpace(SPACE_ID));
    int total = groups.stream().mapToInt(item -> item.getPictures().size()).sum();

    assertEquals(4, total, "单组候选足够时应返回默认的 4 张");
  }

  @Test
  @DisplayName("多个方向素材不足 4 张时合并成更宽的分组，并尽量填满 4 张")
  void thinGroupsAreMergedToFillFourPictures() {
    SearchIntent intent = buildGroupedIntent("可爱动物",
        group("宠物狗居家", List.of("狗")),
        group("动物园幼崽", List.of("大象")),
        group("野生萌兽", List.of("安第斯熊", "鸽子")));
    List<Picture> animals = List.of(
        picture(1001L, "一只白色小狗坐在椅子上。", "[\"狗\",\"宠物\"]"),
        picture(1002L, "一只棕黑相间的狗趴在花纹地毯上。", "[\"狗\",\"宠物\"]"),
        picture(1003L, "一只棕白相间的狗躺在沙发上。", "[\"狗\",\"宠物\"]"),
        picture(1004L, "四头亚洲象站在动物园围栏内。", "[\"大象\",\"动物\"]"),
        picture(1005L, "一只安第斯熊站在浅水中。", "[\"安第斯熊\",\"野生动物\"]"),
        picture(1006L, "一只绿色羽毛的鸽子站在香蕉上。", "[\"鸽子\",\"鸟类\"]"));
    mockPictures(animals);

    List<AssistantPlanGroup> groups = executor.execute(intent, PlanScope.ofSpace(SPACE_ID));

    assertEquals(1, groups.size(), "三个方向都只有 1~3 张支撑素材时，应合并为一个更宽的分组");
    assertEquals(4, groups.get(0).getPictures().size(), "合并后该分组应尽量展示 4 张");
    assertEquals("可爱动物", groups.get(0).getName(), "合并后的分组用主题名");
  }

  @Test
  @DisplayName("各方向都有 4 张素材时不合并，按方向各展示 4 张")
  void richGroupsAreNotMerged() {
    SearchIntent intent = buildGroupedIntent("可爱宠物",
        group("宠物狗", List.of("狗")),
        group("野生萌兽", List.of("大象", "安第斯熊", "鸽子", "老虎")));
    List<Picture> animals = List.of(
        picture(1101L, "一只白色小狗。", "[\"狗\"]"),
        picture(1102L, "一只棕色小狗。", "[\"狗\"]"),
        picture(1103L, "一只黑色小狗。", "[\"狗\"]"),
        picture(1104L, "一只斑点小狗。", "[\"狗\"]"),
        picture(1105L, "一头亚洲象。", "[\"大象\"]"),
        picture(1106L, "一只安第斯熊。", "[\"安第斯熊\"]"),
        picture(1107L, "一只鸽子。", "[\"鸽子\"]"),
        picture(1108L, "一只老虎。", "[\"老虎\"]"));
    mockPictures(animals);

    List<AssistantPlanGroup> groups = executor.execute(intent, PlanScope.ofSpace(SPACE_ID));

    assertEquals(2, groups.size(), "素材充足的方向不应被合并");
    int total = groups.stream().mapToInt(item -> item.getPictures().size()).sum();
    assertEquals(8, total, "两个方向各展示 4 张");
  }

  private void mockPictures(List<Picture> pictures) {
    when(pictureService.searchIds(anyString(), anyInt(), any(PlanScope.class)))
        .thenReturn(pictures.stream().map(Picture::getId).toList());
    when(pictureService.list(any(LambdaQueryWrapper.class))).thenReturn(Collections.emptyList());
    when(pictureService.listByIds(any())).thenReturn(pictures);
    Page<PictureVO> voPage = new Page<>(1, pictures.size(), pictures.size());
    voPage.setRecords(pictures.stream().map(this::toVO).toList());
    when(pictureService.getPictureVOPage(any(Page.class), isNull())).thenReturn(voPage);
  }

  private QueryGroup group(String name, List<String> terms) {
    QueryGroup group = new QueryGroup();
    group.setId(1);
    group.setName(name);
    group.setRationale(name + "方向");
    group.setKeywords(new ArrayList<>(terms));
    group.setTags(new ArrayList<>(terms));
    return group;
  }

  private SearchIntent buildGroupedIntent(String query, QueryGroup... groups) {
    SearchIntent intent = new SearchIntent();
    intent.setRawQuery(query);
    intent.setIntent(query);
    intent.setSemanticQuery(query);
    intent.setTask("SEARCH");
    intent.setGroups(new ArrayList<>(List.of(groups)));
    return intent;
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
