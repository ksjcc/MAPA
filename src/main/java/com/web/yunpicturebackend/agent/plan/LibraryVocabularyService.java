package com.web.yunpicturebackend.agent.plan;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.stream.Collectors;

import org.springframework.stereotype.Component;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.web.yunpicturebackend.Service.PictureService;
import com.web.yunpicturebackend.model.entity.Picture;

import cn.hutool.core.collection.CollUtil;
import cn.hutool.core.util.StrUtil;
import lombok.extern.slf4j.Slf4j;

/**
 * 聚合当前范围内的真实标签/场景/主题/分类，供标签方案生成和标签初筛使用。
 * <p>
 * 带一个短 TTL 的进程内缓存：同一次会话/短时间内的多次检索不用反复扫图库。
 */
@Slf4j
@Component
public class LibraryVocabularyService {

  private static final long CACHE_TTL_MS = 60_000L;

  private static final int MAX_PICTURES_SCANNED = 3000;

  private static final int MAX_TAGS = 200;

  private static final int MAX_OTHER_TERMS = 50;

  private static final int MAX_SAMPLES = 20;

  private static final int MAX_SAMPLE_LENGTH = 180;

  private final PictureService pictureService;

  private final Map<String, CacheEntry> cache = new ConcurrentHashMap<>();

  public LibraryVocabularyService(PictureService pictureService) {
    this.pictureService = pictureService;
  }

  public TagVocabulary getVocabulary(PlanScope scope) {
    String key = cacheKey(scope);
    long now = System.currentTimeMillis();
    CacheEntry cached = cache.get(key);
    if (cached != null && now - cached.createdAt < CACHE_TTL_MS) {
      log.debug("[图库词表] 命中缓存 key={} {}", key, cached.vocabulary.summary());
      return cached.vocabulary;
    }
    log.info("[图库词表] 开始聚合当前范围 key={}", key);
    TagVocabulary vocabulary = buildVocabulary(scope);
    log.info("[图库词表] 聚合完成 key={} {}", key, vocabulary.summary());
    cache.put(key, new CacheEntry(vocabulary, now));
    if (cache.size() > 100) {
      cache.entrySet().removeIf(item -> now - item.getValue().createdAt >= CACHE_TTL_MS);
    }
    return vocabulary;
  }

  private TagVocabulary buildVocabulary(PlanScope scope) {
    try {
      LambdaQueryWrapper<Picture> wrapper = new LambdaQueryWrapper<>();
      wrapper.select(Picture::getTags, Picture::getAiTags, Picture::getAiColors,
          Picture::getAiScene, Picture::getAiTheme, Picture::getCategory,
          Picture::getName, Picture::getAiDescription);
      PlanScopeSupport.applyScope(wrapper, scope);
      wrapper.last("LIMIT " + MAX_PICTURES_SCANNED);
      List<Picture> pictures = pictureService.list(wrapper);
      log.info("[图库词表] 扫描到图片 {} 张", pictures == null ? 0 : pictures.size());
      if (CollUtil.isEmpty(pictures)) {
        return TagVocabulary.empty();
      }

      Map<String, Integer> tagCounts = new LinkedHashMap<>();
      Map<String, Integer> sceneCounts = new LinkedHashMap<>();
      Map<String, Integer> themeCounts = new LinkedHashMap<>();
      Map<String, Integer> categoryCounts = new LinkedHashMap<>();
      List<String> samples = new ArrayList<>();

      for (Picture picture : pictures) {
        countTags(tagCounts, picture.getTags());
        countTags(tagCounts, picture.getAiTags());
        countTags(tagCounts, picture.getAiColors());
        countValue(sceneCounts, picture.getAiScene());
        countValue(themeCounts, picture.getAiTheme());
        countValue(categoryCounts, picture.getCategory());
        if (samples.size() < MAX_SAMPLES) {
          samples.add(buildSample(samples.size() + 1, picture));
        }
      }

      return new TagVocabulary(
          sortTerms(tagCounts, MAX_TAGS),
          sortTerms(sceneCounts, MAX_OTHER_TERMS),
          sortTerms(themeCounts, MAX_OTHER_TERMS),
          sortTerms(categoryCounts, MAX_OTHER_TERMS),
          samples);
    } catch (Exception e) {
      log.warn("聚合图库标签词表失败，退回空词表", e);
      return TagVocabulary.empty();
    }
  }

  private void countTags(Map<String, Integer> counts, String raw) {
    for (String tag : PlanTextUtils.parseTags(raw)) {
      String cleaned = StrUtil.trim(tag);
      if (StrUtil.isNotBlank(cleaned)) {
        counts.merge(cleaned, 1, Integer::sum);
      }
    }
  }

  private void countValue(Map<String, Integer> counts, String value) {
    String cleaned = StrUtil.trim(value);
    if (StrUtil.isNotBlank(cleaned) && cleaned.length() <= 40) {
      counts.merge(cleaned, 1, Integer::sum);
    }
  }

  /**
   * 单张真实素材的摘要（不包含 URL，避免大模型编造或复述不存在的图片地址）。
   */
  private String buildSample(int index, Picture picture) {
    if (picture == null) {
      return "";
    }
    StringBuilder sample = new StringBuilder();
    sample.append("素材").append(index).append("：");
    appendIfPresent(sample, "名称", picture.getName());
    appendIfPresent(sample, "标签", joinTags(picture.getTags(), picture.getAiTags()));
    appendIfPresent(sample, "场景", picture.getAiScene());
    appendIfPresent(sample, "主题", picture.getAiTheme());
    appendIfPresent(sample, "颜色", joinTags(picture.getAiColors(), null));
    appendIfPresent(sample, "描述", picture.getAiDescription());
    return StrUtil.sub(sample.toString(), 0, MAX_SAMPLE_LENGTH);
  }

  private void appendIfPresent(StringBuilder target, String label, String value) {
    String cleaned = StrUtil.trim(value);
    if (StrUtil.isBlank(cleaned)) {
      return;
    }
    target.append(label).append('=').append(cleaned).append("；");
  }

  private String joinTags(String first, String second) {
    LinkedHashSet<String> merged = new LinkedHashSet<>();
    merged.addAll(PlanTextUtils.parseTags(first));
    merged.addAll(PlanTextUtils.parseTags(second));
    return String.join("、", merged);
  }

  private List<String> sortTerms(Map<String, Integer> counts, int limit) {
    return counts.entrySet().stream()
        .sorted(Map.Entry.<String, Integer>comparingByValue().reversed()
            .thenComparing(Map.Entry.comparingByKey()))
        .limit(limit)
        .map(Map.Entry::getKey)
        .collect(Collectors.toList());
  }

  private String cacheKey(PlanScope scope) {
    if (scope == null || scope.spaceId() == null) {
      return "public";
    }
    String folders = scope.folderIds().stream().sorted().map(String::valueOf)
        .collect(Collectors.joining(","));
    return scope.spaceId() + "|" + folders + "|" + scope.nullFolderId();
  }

  private record CacheEntry(TagVocabulary vocabulary, long createdAt) {
  }
}
