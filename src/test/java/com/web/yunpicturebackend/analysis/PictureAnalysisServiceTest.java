package com.web.yunpicturebackend.analysis;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import com.web.yunpicturebackend.Service.PictureService;
import com.web.yunpicturebackend.Service.impl.PictureAnalysisSerivceImpl;
import com.web.yunpicturebackend.model.entity.Picture;

import dev.langchain4j.data.message.AiMessage;
import dev.langchain4j.data.message.ChatMessage;
import dev.langchain4j.model.chat.ChatLanguageModel;
import dev.langchain4j.model.chat.response.ChatResponse;

/**
 * 图片被裁剪/替换后重新识别：必须用新结果覆盖旧简介与标签，并丢弃过期分析结果。
 */
class PictureAnalysisServiceTest {

  private static final String ANALYSIS_JSON = """
      {"description":"一只白狗坐在黑色椅子上","tags":["狗","宠物","室内"],
       "scene":"室内","theme":"萌宠","colors":["白色","黑色"],"ocrText":""}
      """;

  @Test
  @DisplayName("图片替换后重新识别：覆盖旧简介与标签，同时更新 AI 字段")
  void overwriteIntroductionAndTagsAfterImageReplaced() {
    PictureService pictureService = mock(PictureService.class);
    Picture picture = picture(1L, "https://oss.example.com/new.jpg");
    picture.setIntroduction("旧简介，描述的是裁剪前的画面");
    picture.setTags("[\"旧标签\"]");
    when(pictureService.getById(1L)).thenReturn(picture);

    PictureAnalysisSerivceImpl service =
        new PictureAnalysisSerivceImpl(null, fakeVisionModel(ANALYSIS_JSON), pictureService);

    service.analyzeAndSave(1L, true);

    ArgumentCaptor<Picture> captor = ArgumentCaptor.forClass(Picture.class);
    verify(pictureService).updateById(captor.capture());
    Picture update = captor.getValue();
    assertEquals("一只白狗坐在黑色椅子上", update.getIntroduction());
    assertTrue(update.getTags().contains("狗"));
    assertTrue(update.getTags().contains("宠物"));
    assertEquals("一只白狗坐在黑色椅子上", update.getAiDescription());
  }

  @Test
  @DisplayName("普通首次识别不覆盖用户已填写的简介与标签")
  void firstAnalysisDoesNotOverwriteUserText() {
    PictureService pictureService = mock(PictureService.class);
    Picture picture = picture(2L, "https://oss.example.com/first.jpg");
    picture.setIntroduction("我自己写的简介");
    picture.setTags("[\"我的标签\"]");
    when(pictureService.getById(2L)).thenReturn(picture);

    PictureAnalysisSerivceImpl service =
        new PictureAnalysisSerivceImpl(null, fakeVisionModel(ANALYSIS_JSON), pictureService);

    service.analyzeAndSave(2L, false);

    ArgumentCaptor<Picture> captor = ArgumentCaptor.forClass(Picture.class);
    verify(pictureService).updateById(captor.capture());
    Picture update = captor.getValue();
    assertNull(update.getIntroduction(), "非覆盖模式不应改动用户简介");
    assertNull(update.getTags(), "非覆盖模式不应改动用户标签");
    assertEquals("一只白狗坐在黑色椅子上", update.getAiDescription());
  }

  @Test
  @DisplayName("识别期间图片已被再次替换时，丢弃旧图的识别结果")
  void discardStaleAnalysisWhenImageChangedDuringRecognition() {
    PictureService pictureService = mock(PictureService.class);
    Picture analyzed = picture(3L, "https://oss.example.com/v1.jpg");
    Picture latest = picture(3L, "https://oss.example.com/v2.jpg");
    when(pictureService.getById(3L)).thenReturn(analyzed, latest);

    PictureAnalysisSerivceImpl service =
        new PictureAnalysisSerivceImpl(null, fakeVisionModel(ANALYSIS_JSON), pictureService);

    service.analyzeAndSave(3L, true);

    verify(pictureService, never()).updateById(any(Picture.class));
  }

  private Picture picture(long id, String url) {
    Picture picture = new Picture();
    picture.setId(id);
    picture.setUrl(url);
    picture.setName("test");
    return picture;
  }

  private ChatLanguageModel fakeVisionModel(String reply) {
    return new ChatLanguageModel() {
      @Override
      public ChatResponse chat(ChatMessage... messages) {
        return ChatResponse.builder().aiMessage(AiMessage.from(reply)).build();
      }
    };
  }
}
