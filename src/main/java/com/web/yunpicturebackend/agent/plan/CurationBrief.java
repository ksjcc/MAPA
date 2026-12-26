package com.web.yunpicturebackend.agent.plan;

import java.io.Serializable;
import java.util.List;

import cn.hutool.core.util.StrUtil;

/**
 * 图片审美搭配 Brief：大模型对用户主题的理解与视觉边界。
 * <p>
 * 它用于指导候选图片的主题契合度与审美评审，不是硬性主体锚点。
 * 主题宽泛时（如「秋天氛围」）允许自由发挥，主题明确时（如「童趣」）据此排除明显跑题的内容。
 */
public record CurationBrief(
    String theme,
    String intent,
    String mood,
    List<String> visualStyles,
    List<String> positiveCues,
    List<String> negativeCues,
    String usage) implements Serializable {

  public CurationBrief {
    theme = StrUtil.trimToEmpty(theme);
    intent = StrUtil.trimToEmpty(intent);
    mood = StrUtil.trimToEmpty(mood);
    visualStyles = visualStyles == null ? List.of() : List.copyOf(visualStyles);
    positiveCues = positiveCues == null ? List.of() : List.copyOf(positiveCues);
    negativeCues = negativeCues == null ? List.of() : List.copyOf(negativeCues);
    usage = StrUtil.trimToEmpty(usage);
  }

  public static CurationBrief empty() {
    return new CurationBrief("", "", "", List.of(), List.of(), List.of(), "");
  }

  public boolean isEmpty() {
    return StrUtil.isBlank(theme) && StrUtil.isBlank(intent) && StrUtil.isBlank(mood)
        && visualStyles.isEmpty() && positiveCues.isEmpty() && negativeCues.isEmpty()
        && StrUtil.isBlank(usage);
  }

  private static final long serialVersionUID = 1L;
}
