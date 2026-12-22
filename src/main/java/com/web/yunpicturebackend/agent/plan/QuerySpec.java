package com.web.yunpicturebackend.agent.plan;

import java.util.List;

import com.web.yunpicturebackend.agent.jev.IntentTaxonomy.MoodFamily;
import com.web.yunpicturebackend.agent.jev.IntentTaxonomy.Specificity;

/**
 * 规则/Jev 层产出的需求规格，作为方案生成前的确定性输入。
 */
public record QuerySpec(
    String rawQuery,
    String task,
    Double taskProbability,
    List<String> mustInclude,
    List<String> mustExclude,
    String mood,
    MoodFamily moodFamily,
    Specificity specificity,
    int desiredGroupCount) {
}
