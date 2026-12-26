package com.web.yunpicturebackend.Service.impl;

import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;

import com.web.yunpicturebackend.Service.PictureAnalysisService;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

@Service
@Slf4j
@RequiredArgsConstructor
public class PictureAnalysisAsyncService {
  private final PictureAnalysisService pictureAnalysisService;

  @Async
  public void analyzeAndSave(Long pictureId) {
    analyzeAndSave(pictureId, false);
  }

  /**
   * 图片内容被替换后重新识别，并用新结果覆盖图片简介与标签。
   */
  @Async
  public void analyzeAndSave(Long pictureId, boolean overwriteText) {
    try {
      pictureAnalysisService.analyzeAndSave(pictureId, overwriteText);
    } catch (Exception e) {
      log.warn("图片 AI 分析回写失败，pictureId={} overwriteText={}", pictureId, overwriteText, e);
    }
  }
}
