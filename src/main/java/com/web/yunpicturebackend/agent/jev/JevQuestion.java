package com.web.yunpicturebackend.agent.jev;

import java.util.List;
import java.util.Map;

import cn.hutool.json.JSONArray;
import cn.hutool.json.JSONObject;

/**
 * 一个 Jev 问题（官方叫 primitive）。
 * <p>
 * 官方只有四种题型，这里只封装本项目会用到的三种：
 * <ul>
 *   <li>{@code choice} —— 从固定选项里选一个，返回 choice / probabilities / confidence</li>
 *   <li>{@code noul} —— 判断命题是否成立，返回 0~1 的概率</li>
 *   <li>{@code score} —— 按有序档位打分，返回 score / probabilities / confidence</li>
 * </ul>
 * 关键在于：<b>选项由代码给死</b>，模型不可能返回选项之外的词，所以没有解析失败这回事。
 * 这正是它和「让 LLM 吐 JSON 再 try-catch 解析」的本质区别。
 */
public final class JevQuestion {

  private final String type;

  private final String instructions;

  /**
   * choice 用：选项名 -> 选项说明
   */
  private final Map<String, String> choices;

  /**
   * score 用：有序档位说明，下标即分数
   */
  private final List<String> levels;

  private JevQuestion(String type, String instructions, Map<String, String> choices, List<String> levels) {
    this.type = type;
    this.instructions = instructions;
    this.choices = choices;
    this.levels = levels;
  }

  /**
   * 多选题一。选项描述写清楚「什么算这个选项、什么不算」，比只给选项名准得多。
   */
  public static JevQuestion choice(String instructions, Map<String, String> choices) {
    return new JevQuestion("choice", instructions, choices, null);
  }

  /**
   * 是非题。
   */
  public static JevQuestion noul(String instructions) {
    return new JevQuestion("noul", instructions, null, null);
  }

  /**
   * 打分题。
   */
  public static JevQuestion score(String instructions, List<String> levels) {
    return new JevQuestion("score", instructions, null, levels);
  }

  /**
   * 转成官方请求体里 questions 的一项。
   */
  JSONObject toJson() {
    JSONObject json = new JSONObject();
    json.set("type", type);
    json.set("instructions", instructions);
    if (choices != null) {
      JSONObject criteria = new JSONObject();
      choices.forEach(criteria::set);
      json.set("criteria", criteria);
    }
    if (levels != null) {
      JSONArray criteria = new JSONArray();
      levels.forEach(criteria::add);
      json.set("criteria", criteria);
    }
    return json;
  }
}
