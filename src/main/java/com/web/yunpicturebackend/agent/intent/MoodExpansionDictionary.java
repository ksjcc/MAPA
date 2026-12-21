package com.web.yunpicturebackend.agent.intent;

import java.util.Collections;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

import org.springframework.stereotype.Component;

import com.web.yunpicturebackend.agent.jev.IntentTaxonomy.MoodFamily;

/**
 * 氛围 -> 具象关键词的受控词典。
 * <p>
 * 这是「判断模型不能生成词」这个限制的正面解法：既然 Jev 给不出 keywords，
 * 那就把「秋天氛围 -> 落叶/枯树/阴天」这种映射<b>沉淀成资产</b>，由人来写、由 git 管版本。
 * <p>
 * 这样做比让 LLM 每次现场编词好在三点：
 * <ol>
 *   <li>可复现：同一个氛围每次得到同一批词，评测集上的分数不会随机抖动</li>
 *   <li>可评审：词对不对是产品问题，能拿给非技术同事看，LLM 的随机输出没法评审</li>
 *   <li>零延迟零成本：纯内存查表，不占 GPU 不花钱</li>
 * </ol>
 * 代价是覆盖度有限，只覆盖高频氛围族；长尾一句「秋天但要有赛博感」就要回落到 LLM 扩写。
 * 这个取舍是刻意的，{@code IntentJudgement#canExpandWithoutLlm} 就是它的闸门。
 * <p>
 * 词的选择规则沿用原 prompt 的约束：<b>必须是图里能拍到的具体东西</b>，
 * 不许出现「氛围感」「高级感」「秋天」这种拍不出来的抽象词。
 */
@Component
public class MoodExpansionDictionary {

  /**
   * 一个检索分组：组名 + 关键词 + 为什么这么分组（回显给用户，也用于排查效果）
   */
  public record KeywordGroup(String name, List<String> keywords, String rationale) {
  }

  private final Map<MoodFamily, MoodExpansion> expansions;

  public MoodExpansionDictionary() {
    Map<MoodFamily, MoodExpansion> map = new EnumMap<>(MoodFamily.class);

    map.put(MoodFamily.AUTUMN, new MoodExpansion("秋天氛围",
        group("萧瑟秋意", "低饱和冷调，表达克制与高级感",
            "落叶", "枯树", "阴天", "湖面倒影"),
        group("丰收暖阳", "暖色高饱和，表达治愈与收获感",
            "金黄树叶", "阳光", "麦田", "南瓜"),
        group("城市秋日", "都市生活场景，适合情感叙事",
            "街道", "风衣", "咖啡杯", "银杏")));

    map.put(MoodFamily.WARM, new MoodExpansion("温暖治愈",
        group("午后暖光", "强暖光 + 室内空间，画面第一眼就暖",
            "阳光", "落地窗", "毛毯", "热饮"),
        group("居家质感", "材质特写，突出生活温度",
            "木桌", "陶瓷杯", "绿植", "针织衫"),
        group("治愈细节", "小而具体的温柔瞬间",
            "猫", "面包", "蜡烛", "书本")));

    map.put(MoodFamily.COLD, new MoodExpansion("冷峻疏离",
        group("冷调极简", "低饱和 + 硬材质，营造距离感",
            "金属", "玻璃", "白墙", "阴影"),
        group("疏离人像", "不给正脸，靠姿态和服装表达情绪",
            "侧脸", "背影", "西装", "走廊"),
        group("冰霜质感", "极端冷色，适合做视觉冲击",
            "雾气", "雪山", "冰面", "冷蓝色调")));

    map.put(MoodFamily.MINIMAL, new MoodExpansion("极简留白",
        group("纯色留白", "大面积空白，给文案留位置",
            "白墙", "单色背景", "空旷", "极简构图"),
        group("单品特写", "只放一个主体，删掉一切干扰",
            "单一物体", "产品特写", "几何体", "光影"),
        group("几何构成", "用线条和色块做秩序感",
            "线条", "色块", "对称", "建筑立面")));

    map.put(MoodFamily.NOSTALGIC, new MoodExpansion("复古怀旧",
        group("胶片质感", "颗粒与漏光，模拟老照片",
            "胶片颗粒", "老照片", "暖黄", "漏光"),
        group("旧物年代", "具体的老物件比「怀旧感」更有说服力",
            "旧书", "收音机", "自行车", "搪瓷杯"),
        group("港风街头", "霓虹招牌 + 老街，强地域识别度",
            "霓虹灯", "老街", "招牌", "胶片相机")));

    map.put(MoodFamily.ENERGETIC, new MoodExpansion("活力热烈",
        group("高饱和撞色", "颜色先声夺人，适合促销主视觉",
            "红黄撞色", "涂鸦", "霓虹", "汽水"),
        group("运动瞬间", "凝固的动作比静态物件更有能量",
            "跑步", "跳跃", "汗水", "球场"),
        group("派对现场", "人群 + 灯光，制造热闹感",
            "彩带", "舞台灯光", "人群", "气球")));

    map.put(MoodFamily.NATURE, new MoodExpansion("自然清新",
        group("山野林木", "绿色为主，空旷有呼吸感",
            "森林", "溪流", "苔藓", "云雾"),
        group("海岸天空", "大面积天空或水面，色调通透",
            "海浪", "沙滩", "云", "天空"),
        group("花草微观", "微距细节，适合做高级质感",
            "花瓣", "露水", "草地", "蝴蝶")));

    map.put(MoodFamily.URBAN, new MoodExpansion("都市生活",
        group("通勤日常", "真实生活场景，容易共鸣",
            "地铁", "写字楼", "咖啡杯", "公文包"),
        group("城市夜景", "暗调 + 光点，适合做封面",
            "霓虹", "车流", "摩天楼", "路灯"),
        group("街头人文", "有人的街头比空镜更有故事",
            "街角", "行人", "便利店", "广告牌")));

    this.expansions = Collections.unmodifiableMap(map);
  }

  /**
   * 查表。没有该族（含 OTHER）时返回 null，调用方据此回落 LLM。
   */
  public MoodExpansion lookup(MoodFamily family) {
    return family == null ? null : expansions.get(family);
  }

  /**
   * 是否收录了这个氛围族。路由判断用它，避免 null 判断散落各处。
   */
  public boolean supports(MoodFamily family) {
    return lookup(family) != null;
  }

  /**
   * 所有受控族名，给调试接口和单测用。
   */
  public List<String> supportedFamilies() {
    return expansions.keySet().stream().map(Enum::name).toList();
  }

  private static KeywordGroup group(String name, String rationale, String... keywords) {
    return new KeywordGroup(name, List.of(keywords), rationale);
  }

  /**
   * 一个氛围族的完整展开方案。
   *
   * @param mood   氛围的中文说法，直接写进 {@code SearchIntent#mood}
   * @param groups 3 个互相有反差的检索分组
   */
  public record MoodExpansion(String mood, List<KeywordGroup> groups) {

    /**
     * 便捷构造：让词典条目可以顺着写下来，不用层层 List.of 包起来
     */
    public MoodExpansion(String mood, KeywordGroup... groups) {
      this(mood, List.of(groups));
    }
  }
}
