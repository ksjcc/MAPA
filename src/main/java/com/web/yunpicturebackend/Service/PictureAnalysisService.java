package com.web.yunpicturebackend.Service;

import com.web.yunpicturebackend.agent.dto.AnalysisResult;

public interface PictureAnalysisService {
  AnalysisResult analysis(String imageurl);

  void analyzeAndSave(Long pictureId);

  /**
   * 分析并回写图片 AI 信息。
   *
   * @param overwriteText 图片被替换（如裁剪、扩图）后为 true：用新的识别结果覆盖简介与标签，
   *                      而不是只在用户未填写时回填
   */
  void analyzeAndSave(Long pictureId, boolean overwriteText);
}
