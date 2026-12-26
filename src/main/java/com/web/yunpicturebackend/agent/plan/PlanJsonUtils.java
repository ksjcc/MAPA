package com.web.yunpicturebackend.agent.plan;

import java.util.ArrayDeque;
import java.util.Deque;

import cn.hutool.json.JSONArray;
import cn.hutool.json.JSONObject;
import cn.hutool.json.JSONUtil;

/**
 * 大模型结构化输出的容错解析。
 * <p>
 * 模型偶尔会在 JSON 里写出多余的右花括号/右方括号、字符串里的裸换行或尾随逗号。
 * 这些不是语义错误，直接判失败会让整次方案生成退化，因此先严格解析，失败后再做结构性修复。
 */
public final class PlanJsonUtils {

  private PlanJsonUtils() {
  }

  public static JSONObject parseObject(String json) {
    try {
      return JSONUtil.parseObj(json);
    } catch (RuntimeException first) {
      String repaired = repairStructure(json);
      if (!repaired.equals(json)) {
        try {
          return JSONUtil.parseObj(repaired);
        } catch (RuntimeException ignored) {
          // 修复后仍失败时，抛出原始异常，便于日志定位
        }
      }
      throw first;
    }
  }

  public static JSONArray parseArray(String json) {
    try {
      return JSONUtil.parseArray(json);
    } catch (RuntimeException first) {
      String repaired = repairStructure(json);
      if (!repaired.equals(json)) {
        try {
          return JSONUtil.parseArray(repaired);
        } catch (RuntimeException ignored) {
          // 修复后仍失败时，抛出原始异常，便于日志定位
        }
      }
      throw first;
    }
  }

  /**
   * 结构性修复：
   * 1. 与当前容器不匹配的闭合符号直接跳过（例如 model 多写了一个 }）；
   * 2. 字符串里的裸换行/制表符转义为 \n、\t；
   * 3. 对象/数组最后一个元素后的尾随逗号删除。
   */
  public static String repairStructure(String json) {
    if (json == null || json.isEmpty()) {
      return json == null ? "" : json;
    }
    StringBuilder out = new StringBuilder(json.length() + 16);
    Deque<Character> stack = new ArrayDeque<>();
    boolean inString = false;
    boolean escaped = false;
    for (int i = 0; i < json.length(); i++) {
      char c = json.charAt(i);
      if (inString) {
        if (escaped) {
          out.append(c);
          escaped = false;
          continue;
        }
        if (c == '\\') {
          out.append(c);
          escaped = true;
          continue;
        }
        if (c == '"') {
          out.append(c);
          inString = false;
          continue;
        }
        if (c == '\n') {
          out.append("\\n");
          continue;
        }
        if (c == '\r') {
          out.append("\\n");
          continue;
        }
        if (c == '\t') {
          out.append("\\t");
          continue;
        }
        out.append(c);
        continue;
      }
      if (c == '"') {
        inString = true;
        out.append(c);
        continue;
      }
      if (c == '{' || c == '[') {
        stack.push(c);
        out.append(c);
        continue;
      }
      if (c == '}') {
        if (!stack.isEmpty() && stack.peek() == '[') {
          // 当前在数组里，多出来的 } 直接丢弃
          continue;
        }
        if (!stack.isEmpty()) {
          stack.pop();
        }
        out.append(c);
        continue;
      }
      if (c == ']') {
        if (!stack.isEmpty() && stack.peek() == '{') {
          // 当前在对象里，多出来的 ] 直接丢弃
          continue;
        }
        if (!stack.isEmpty()) {
          stack.pop();
        }
        out.append(c);
        continue;
      }
      if (c == ',') {
        int j = i + 1;
        while (j < json.length() && Character.isWhitespace(json.charAt(j))) {
          j++;
        }
        if (j < json.length() && (json.charAt(j) == '}' || json.charAt(j) == ']')) {
          // 尾随逗号
          continue;
        }
        out.append(c);
        continue;
      }
      out.append(c);
    }
    // 模型有时会在末尾漏掉根对象的闭合符号，这里补齐所有未闭合的容器
    while (!stack.isEmpty()) {
      out.append(stack.pop() == '{' ? '}' : ']');
    }
    return out.toString();
  }
}
