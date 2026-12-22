package com.web.yunpicturebackend.agent.jev;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;

import org.springframework.stereotype.Component;

import com.web.yunpicturebackend.agent.jev.IntentTaxonomy.MoodFamily;
import com.web.yunpicturebackend.agent.jev.IntentTaxonomy.Specificity;
import com.web.yunpicturebackend.agent.jev.IntentTaxonomy.Task;

import cn.hutool.core.util.StrUtil;
import lombok.extern.slf4j.Slf4j;

/**
 * 用 Jev（TypeSafe System One）做意图判断。
 * <p>
 * 这里只做一件事：<b>把一句话问成几个带类型的判断题</b>。
 * 四个问题打进一次请求，官方保证并行求值，所以「问四个」和「问一个」延迟几乎一样。
 * <p>
 * 为什么不用一次「请返回 JSON」的 LLM 调用做这件事：
 * <ul>
 *   <li>LLM 会返回选项之外的词，得靠 try-catch + 修复，失败率不低</li>
 *   <li>LLM 不给你可用的概率，你没法做「低于阈值就交给人/交给大模型」的路由</li>
 *   <li>这句话本身很简单，用推理模型是杀鸡用牛刀，还慢一个数量级</li>
 * </ul>
 */
@Slf4j
@Component
public class JevIntentJudge implements IntentJudge {

  /**
   * 氛围族的选项描述。写法遵循官方建议：说清「是什么」，也说清「不像什么」，
   * 描述之间要有反差，否则模型会在相邻两类之间摇摆、概率被摊平。
   */
  private static final Map<String, String> MOOD_CRITERIA = buildMoodCriteria();

  private final JevClient client;

  private final JevProperties properties;

  public JevIntentJudge(JevClient client, JevProperties properties) {
    this.client = client;
    this.properties = properties;
  }

  @Override
  public IntentJudgement judge(String query) {
    if (!properties.isEnabled()) {
      throw new JevException("jev.enabled=false，未启用 System One");
    }
    if (StrUtil.isBlank(query)) {
      throw new JevException("待判断内容为空");
    }

    long start = System.nanoTime();
    log.info("[Jev] 开始意图判断 query={} model={} baseUrl={}",
        StrUtil.maxLength(query, 200), properties.getModel(), properties.getBaseUrl());
    JevAnswers answers = client.ask(query, buildQuestions());
    long latencyMs = (System.nanoTime() - start) / 1_000_000L;
    if (log.isDebugEnabled()) {
      log.debug("[Jev] 原始答案 {}", answers);
    }
    return toJudgement(answers, latencyMs);
  }

  /**
   * 一次性问完四个问题。顺序固定，方便日志对照。
   */
  private Map<String, JevQuestion> buildQuestions() {
    Map<String, JevQuestion> questions = new LinkedHashMap<>();

    Map<String, String> taskCriteria = new LinkedHashMap<>();
    taskCriteria.put("FIND",
        "明确要直接找一张或几张具体的图片，核心动词是「找 / 搜 / 查 / 搜索 / 来一张 / 给我一张」，"
            + "例如「帮我找一张苹果的图片」「搜索几张猫咪的照片」；用户只想看到图片结果，没有要求多组方案、设计方向或灵感");
    taskCriteria.put("SEARCH",
        "想要配图方案、多个配图方向或灵感推荐，例如「帮我做一套秋天海报的配图方案」「给我几个秋天氛围的配图方向」"
            + "「推荐一些适合咖啡品牌公众号封面的素材」；不是只要一张具体图片");
    taskCriteria.put("ANALYZE", "想弄清楚某张已有图片里有什么，包括识别、描述、评价图片内容；不是在图库里找新图片");
    taskCriteria.put("ARCHIVE", "想把已有图片按某个维度分类、整理、归档");
    taskCriteria.put("CHITCHAT", "与找图、看图、整理图无关的话，包括打招呼、问系统能做什么");
    questions.put(IntentTaxonomy.Q_TASK,
        JevQuestion.choice("这条用户消息属于哪一类操作？", taskCriteria));

    Map<String, String> specificityCriteria = new LinkedHashMap<>();
    specificityCriteria.put("VAGUE", "只描述了氛围、情绪或风格，没有点名任何具体物体或场景元素");
    specificityCriteria.put("MIXED", "既描述了氛围或风格，也点名了至少一个具体物体");
    specificityCriteria.put("CONCRETE", "只点名具体物体，没有氛围或风格描述");
    questions.put(IntentTaxonomy.Q_SPECIFICITY,
        JevQuestion.choice(
            "把这条消息当作找图/配图需求来看，它有多具体？若不是此类需求，忽略本题并选 CONCRETE。",
            specificityCriteria));

    questions.put(IntentTaxonomy.Q_MOOD_FAMILY,
        JevQuestion.choice(
            "这段描述最接近哪一类视觉氛围？若不是找图/配图需求，选 OTHER。",
            MOOD_CRITERIA));

    questions.put(IntentTaxonomy.Q_MENTIONS_OBJECT,
        JevQuestion.noul("用户是否明确点名了至少一个具体的物体或场景元素？"
            + "例如「要咖啡和围巾」是，「秋天氛围」不是。"));

    return questions;
  }

  private IntentJudgement toJudgement(JevAnswers answers, long latencyMs) {
    JevAnswer taskAnswer = answers.answer(IntentTaxonomy.Q_TASK);
    Task task = IntentTaxonomy.parseEnum(Task.class,
        taskAnswer == null ? null : taskAnswer.choice(), Task.SEARCH);
    double taskProbability = taskAnswer == null ? 0D : taskAnswer.selectedProbability();

    JevAnswer specificityAnswer = answers.answer(IntentTaxonomy.Q_SPECIFICITY);
    Specificity specificity = IntentTaxonomy.parseEnum(Specificity.class,
        specificityAnswer == null ? null : specificityAnswer.choice(), Specificity.VAGUE);
    double specificityProbability = specificityAnswer == null ? 0D : specificityAnswer.selectedProbability();

    JevAnswer moodAnswer = answers.answer(IntentTaxonomy.Q_MOOD_FAMILY);
    MoodFamily moodFamily = IntentTaxonomy.parseEnum(MoodFamily.class,
        moodAnswer == null ? null : moodAnswer.choice(), MoodFamily.OTHER);
    double moodProbability = moodAnswer == null ? 0D : moodAnswer.selectedProbability();

    JevAnswer mentionsAnswer = answers.answer(IntentTaxonomy.Q_MENTIONS_OBJECT);
    boolean mentions = mentionsAnswer != null
        && mentionsAnswer.noul() != null
        && mentionsAnswer.noul() >= IntentTaxonomy.NOUL_YES_THRESHOLD;

    IntentJudgement judgement = new IntentJudgement(task, taskProbability, specificity,
        specificityProbability, moodFamily, moodProbability, mentions, answers.model(), latencyMs);

    log.info("[Jev] 判断完成 task={}({}) specificity={}({}) mood={}({}) mentionsObject={} model={} cost={}ms",
        task, String.format("%.2f", taskProbability),
        specificity, String.format("%.2f", specificityProbability),
        moodFamily, String.format("%.2f", moodProbability),
        mentions, answers.model(), latencyMs);
    return judgement;
  }

  private static Map<String, String> buildMoodCriteria() {
    Map<String, String> criteria = new LinkedHashMap<>();
    criteria.put("AUTUMN", "秋日、萧瑟、丰收、凉爽；典型元素是落叶、枯树、银杏、麦田。不是温暖治愈的室内场景");
    criteria.put("WARM", "温暖、治愈、柔软、有安全感；典型元素是阳光、毛毯、热饮、木桌。不是冷色硬光");
    criteria.put("COLD", "冷峻、疏离、高级、克制；典型元素是金属、玻璃、冷蓝、阴影。不是暖色调");
    criteria.put("MINIMAL", "极简、留白、安静、少即是多；典型元素是白墙、单色背景、单一物体。不是热闹拥挤");
    criteria.put("NOSTALGIC", "复古、怀旧、年代感、胶片；典型元素是胶片颗粒、旧书、老街招牌。不是现代数码感");
    criteria.put("ENERGETIC", "活力、热烈、运动、派对；典型元素是高饱和撞色、跳跃、灯光、人群。不是静谧");
    criteria.put("NATURE", "自然、清新、开阔；典型元素是森林、山川、海浪、花草、云雾。不是都市人工场景");
    criteria.put("URBAN", "都市、通勤、街头日常；典型元素是地铁、写字楼、霓虹、便利店、行人");
    criteria.put("OTHER", "以上都不像，或者这条消息根本不是找图需求");
    // 用 unmodifiableMap 而不是 Map.copyOf：后者不保证顺序，而选项顺序会影响 prompt 的稳定性
    return Collections.unmodifiableMap(criteria);
  }
}
