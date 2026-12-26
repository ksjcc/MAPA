package com.web.yunpicturebackend.plan;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Map;
import java.util.Set;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import com.web.yunpicturebackend.agent.plan.CurationJudgeAgent;
import com.web.yunpicturebackend.agent.plan.CurationJudgeAgent.CurationVerdict;

/**
 * 审美策展 Agent 评审结果解析：只接受真实候选 id。
 */
class CurationJudgeAgentTest {

  @Test
  @DisplayName("解析主题契合度/审美/组内协调评分，并丢弃模型编造的 id")
  void parseScoresAndDropUnknownIds() {
    String response = """
        {"scores":[
          {"id":1,"themeFit":4,"aesthetic":4,"groupFit":5,"keep":true,"reason":"贴合童趣主题"},
          {"id":2,"themeFit":1,"aesthetic":5,"groupFit":1,"keep":false,"reason":"青花瓷明显跑题"},
          {"id":99,"themeFit":5,"aesthetic":5,"groupFit":5,"keep":true,"reason":"模型编造的图片"}
        ]}
        """;

    Map<Long, CurationVerdict> result = CurationJudgeAgent.parseJudgements(response, Set.of(1L, 2L));

    assertEquals(2, result.size());
    assertTrue(result.get(1L).keep());
    assertEquals(5, result.get(1L).groupFit());
    assertFalse(result.get(2L).keep());
    assertEquals("青花瓷明显跑题", result.get(2L).reason());
    assertFalse(result.containsKey(99L));
  }
}
