package com.web.yunpicturebackend.plan;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import com.web.yunpicturebackend.agent.plan.PlanNarrativeAgent;
import com.web.yunpicturebackend.model.dto.plan.SearchIntent;
import com.web.yunpicturebackend.model.vo.PictureVO;
import com.web.yunpicturebackend.model.vo.assistant.AssistantPlanGroup;

import dev.langchain4j.data.message.AiMessage;
import dev.langchain4j.data.message.ChatMessage;
import dev.langchain4j.model.chat.ChatLanguageModel;
import dev.langchain4j.model.chat.response.ChatResponse;

/**
 * 配图方案作品文案：标题/叙述解析与失败兜底。
 */
class PlanNarrativeAgentTest {

  @Test
  @DisplayName("解析标题与艺术作品简介式叙述，并丢弃越界 index")
  void enrichParsesTitleAndNarrative() {
    String response = """
        {"items":[
          {"index":1,"title":"《午后泥地上的温情》","narrative":"泥泞的围栏里，四头亚洲象围拢在一起……"},
          {"index":2,"title":"溪石间的回头","narrative":"黑褐色的身影立在浅水中，V形斑纹……"},
          {"index":9,"title":"编造的作品","narrative":"不存在的一组"}
        ]}
        """;
    PlanNarrativeAgent agent = new PlanNarrativeAgent(fakeModel(response));
    List<AssistantPlanGroup> groups = List.of(
        group("动物园幼崽互动", "真实素材中有亚洲象幼崽"),
        group("自然栖息地中的特色动物", "真实素材中有安第斯熊"));

    agent.enrich(intent("可爱动物"), groups);

    assertEquals("午后泥地上的温情", groups.get(0).getTitle());
    assertTrue(groups.get(0).getNarrative().startsWith("泥泞的围栏里"));
    assertEquals("溪石间的回头", groups.get(1).getTitle());
    assertTrue(groups.get(1).getNarrative().startsWith("黑褐色的身影"));
  }

  @Test
  @DisplayName("模型失败时使用分组名与选图理由兜底，不抛异常")
  void enrichFallsBackWhenModelFails() {
    ChatLanguageModel failingModel = new ChatLanguageModel() {
      @Override
      public ChatResponse chat(ChatMessage... messages) {
        throw new IllegalStateException("model unavailable");
      }
    };
    PlanNarrativeAgent agent = new PlanNarrativeAgent(failingModel);
    List<AssistantPlanGroup> groups = List.of(group("动物园幼崽互动", "真实素材中有亚洲象幼崽"));

    agent.enrich(intent("可爱动物"), groups);

    assertEquals("动物园幼崽互动", groups.get(0).getTitle());
    assertEquals("真实素材中有亚洲象幼崽", groups.get(0).getNarrative());
  }

  @Test
  @DisplayName("构建提示词时包含选图描述与写作要求")
  void buildPromptIncludesPictureDetails() {
    PlanNarrativeAgent agent = new PlanNarrativeAgent(fakeModel("{}"));
    List<AssistantPlanGroup> groups = List.of(group("动物园幼崽互动", "真实素材中有亚洲象幼崽"));

    String prompt = agent.buildPrompt(intent("可爱动物"), groups);

    assertTrue(prompt.contains("艺术作品简介"));
    assertTrue(prompt.contains("一头小象依偎在成年象身旁"));
    assertTrue(prompt.contains("可爱动物"));
    assertFalse(prompt.contains("file:///"));
  }

  private ChatLanguageModel fakeModel(String reply) {
    return new ChatLanguageModel() {
      @Override
      public ChatResponse chat(ChatMessage... messages) {
        return ChatResponse.builder().aiMessage(AiMessage.from(reply)).build();
      }
    };
  }

  private SearchIntent intent(String query) {
    SearchIntent intent = new SearchIntent();
    intent.setRawQuery(query);
    intent.setIntent(query);
    return intent;
  }

  private AssistantPlanGroup group(String name, String rationale) {
    PictureVO picture = new PictureVO();
    picture.setName("COCO_train2014_000000007594");
    picture.setAiDescription("一头小象依偎在成年象身旁，泥地上泛着柔和的光。");
    picture.setAiScene("动物园围栏");
    picture.setAiTheme("野生动物保护");
    picture.setAiColors("[\"灰褐色\",\"暖黄\"]");
    AssistantPlanGroup group = new AssistantPlanGroup();
    group.setId(1);
    group.setName(name);
    group.setRationale(rationale);
    group.setPictures(new ArrayList<>(List.of(picture)));
    return group;
  }
}
