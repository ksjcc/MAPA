package com.web.yunpicturebackend.plan;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import com.web.yunpicturebackend.agent.plan.PlanJsonUtils;

import cn.hutool.json.JSONArray;
import cn.hutool.json.JSONObject;

/**
 * 大模型 JSON 输出容错：多余的闭合符号、裸换行、尾随逗号。
 */
class PlanJsonUtilsTest {

  @Test
  @DisplayName("修复模型多写的右花括号，避免整次方案生成退化")
  void repairsExtraClosingBrace() {
    String malformed = "{\"groups\":[{\"name\":\"宠物日常\"},{\"name\":\"野生动物\"}}]}";

    JSONObject json = PlanJsonUtils.parseObject(malformed);

    JSONArray groups = json.getJSONArray("groups");
    assertEquals(2, groups.size());
    assertEquals("宠物日常", groups.getJSONObject(0).getStr("name"));
    assertEquals("野生动物", groups.getJSONObject(1).getStr("name"));

    // 模型多写一个 } 又漏掉根对象结尾的 }：修复后应能正常解析
    JSONObject missingRootClose = PlanJsonUtils.parseObject(
        "{\"groups\":[{\"name\":\"宠物日常\"}}]");
    assertEquals("宠物日常",
        missingRootClose.getJSONArray("groups").getJSONObject(0).getStr("name"));
  }

  @Test
  @DisplayName("转义字符串里的裸换行与制表符")
  void escapesRawControlCharsInString() {
    String malformed = "{\"narrative\":\"第一行\n第二行\t结尾\"}";

    JSONObject json = PlanJsonUtils.parseObject(malformed);

    assertEquals("第一行\n第二行\t结尾", json.getStr("narrative"));
  }

  @Test
  @DisplayName("删除对象与数组末尾的尾随逗号")
  void removesTrailingCommas() {
    String malformed = "{\"items\":[{\"title\":\"标题\",},],}";

    JSONObject json = PlanJsonUtils.parseObject(malformed);

    assertEquals(1, json.getJSONArray("items").size());
    assertEquals("标题", json.getJSONArray("items").getJSONObject(0).getStr("title"));
    assertTrue(PlanJsonUtils.repairStructure("{}").equals("{}"));
  }
}
