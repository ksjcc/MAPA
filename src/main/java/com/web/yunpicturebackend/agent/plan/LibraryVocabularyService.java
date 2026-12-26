package com.web.yunpicturebackend.agent.plan;

import java.util.ArrayList;
import java.util.Collections;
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
 * 素材样本会优先放与用户需求相关的图片，避免大图库下规划模型只看到无关的前几张图。
 */
@Slf4j
@Component
public class LibraryVocabularyService {

  private static final long CACHE_TTL_MS = 60_000L;

  private static final int MAX_PICTURES_SCANNED = 3000;

  private static final int MAX_TAGS = 200;

  private static final int MAX_OTHER_TERMS = 50;

  /**
   * 给规划模型的素材样本数量。样本不足时模型无法判断每个方向有多少张支撑素材，
   * 容易把只有 1~2 张图的窄方向拆成独立分组。
   */
  private static final int MAX_SAMPLES = 60;

  private static final int MAX_SAMPLE_LENGTH = 180;

  private final PictureService pictureService;

  private final Map<String, CacheEntry> cache = new ConcurrentHashMap<>();

  public LibraryVocabularyService(PictureService pictureService) {
    this.pictureService = pictureService;
  }

  public TagVocabulary getVocabulary(PlanScope scope) {
    return getVocabulary(scope, "");
  }

  public TagVocabulary getVocabulary(PlanScope scope, String query) {
    String key = cacheKey(scope, query);
    long now = System.currentTimeMillis();
    CacheEntry cached = cache.get(key);
    if (cached != null && now - cached.createdAt < CACHE_TTL_MS) {
      log.debug("[图库词表] 命中缓存 key={} {}", key, cached.vocabulary.summary());
      return cached.vocabulary;
    }
    log.info("[图库词表] 开始聚合当前范围 key={}", key);
    TagVocabulary vocabulary = buildVocabulary(scope, query);
    log.info("[图库词表] 聚合完成 key={} {}", key, vocabulary.summary());
    cache.put(key, new CacheEntry(vocabulary, now));
    if (cache.size() > 100) {
      cache.entrySet().removeIf(item -> now - item.getValue().createdAt >= CACHE_TTL_MS);
    }
    return vocabulary;
  }

  private TagVocabulary buildVocabulary(PlanScope scope, String query) {
    try {
      LambdaQueryWrapper<Picture> wrapper = new LambdaQueryWrapper<>();
      wrapper.select(Picture::getId, Picture::getTags, Picture::getAiTags, Picture::getAiColors,
          Picture::getAiScene, Picture::getAiTheme, Picture::getCategory,
          Picture::getName, Picture::getIntroduction, Picture::getAiDescription);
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

      for (Picture picture : pictures) {
        countTags(tagCounts, picture.getTags());
        countTags(tagCounts, picture.getAiTags());
        countTags(tagCounts, picture.getAiColors());
        countValue(sceneCounts, picture.getAiScene());
        countValue(themeCounts, picture.getAiTheme());
        countValue(categoryCounts, picture.getCategory());
      }

      List<String> samples = selectSamples(pictures, scope, query, MAX_SAMPLES);
      return new TagVocabulary(
          sortTerms(tagCounts, MAX_TAGS),
          sortTerms(sceneCounts, MAX_OTHER_TERMS),
          sortTerms(themeCounts, MAX_OTHER_TERMS),
          sortTerms(categoryCounts, MAX_OTHER_TERMS),
          samples,
          tagCounts, sceneCounts, themeCounts, categoryCounts,
          pictures.size());
    } catch (Exception e) {
      log.warn("聚合图库标签词表失败，退回空词表", e);
      return TagVocabulary.empty();
    }
  }

  /**
   * 选出给规划模型看的真实素材样本：优先语义/关键词相关的图片，其余按原顺序补齐。
   * 这样大图库中与需求相关的素材不会因为按扫描顺序截断而被漏掉。
   */
  private List<String> selectSamples(List<Picture> pictures, PlanScope scope, String query, int limit) {
    if (CollUtil.isEmpty(pictures) || limit <= 0) {
      return Collections.emptyList();
    }
    List<Picture> ordered = orderByRelevance(pictures, scope, query);
    List<String> samples = new ArrayList<>();
    for (Picture picture : ordered) {
      if (samples.size() >= limit) {
        break;
      }
      String sample = buildSample(samples.size() + 1, picture);
      if (StrUtil.isNotBlank(sample)) {
        samples.add(sample);
      }
    }
    return samples;
  }

  private List<Picture> orderByRelevance(List<Picture> pictures, PlanScope scope, String query) {
    Map<Long, Picture> byId = new LinkedHashMap<>();
    for (Picture picture : pictures) {
      if (picture != null && picture.getId() != null) {
        byId.put(picture.getId(), picture);
      }
    }
    if (byId.isEmpty()) {
      return Collections.emptyList();
    }
    LinkedHashSet<Long> orderedIds = new LinkedHashSet<>();
    if (StrUtil.isNotBlank(query)) {
      // 路1：与需求语义相关的图片排在最前面
      try {
        List<Long> relevantIds = pictureService.searchIds(query, MAX_SAMPLES, scope);
        if (relevantIds != null) {
          for (Long id : relevantIds) {
            if (id != null && byId.containsKey(id)) {
              orderedIds.add(id);
            }
          }
        }
      } catch (Exception e) {
        log.debug("[图库词表] 按需求召回素材样本失败，退回词表样本 query={} error={}",
            StrUtil.maxLength(query, 60), e.getMessage());
      }
      // 路2：需求短词能在素材文本中直接匹配到的图片
      List<String> terms = QueryTermExtractor.extract(query, MAX_SAMPLES);
      if (!terms.isEmpty()) {
        for (Picture picture : byId.values()) {
          String material = buildMaterial(picture);
          for (String term : terms) {
            if (PlanTextUtils.contains(material, term)) {
              orderedIds.add(picture.getId());
              break;
            }
          }
        }
      }
    }
    // 路3：其余图片按扫描顺序补齐
    orderedIds.addAll(byId.keySet());
    List<Picture> ordered = new ArrayList<>(orderedIds.size());
    for (Long id : orderedIds) {
      ordered.add(byId.get(id));
    }
    return ordered;
  }

  private String buildMaterial(Picture picture) {
    return String.join(" ",
        StrUtil.nullToEmpty(picture.getName()),
        StrUtil.nullToEmpty(picture.getIntroduction()),
        StrUtil.nullToEmpty(picture.getCategory()),
        StrUtil.nullToEmpty(picture.getTags()),
        StrUtil.nullToEmpty(picture.getAiTags()),
        StrUtil.nullToEmpty(picture.getAiDescription()),
        StrUtil.nullToEmpty(picture.getAiScene()),
        StrUtil.nullToEmpty(picture.getAiTheme()),
        StrUtil.nullToEmpty(picture.getAiColors()));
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

  private String cacheKey(PlanScope scope, String query) {
    String base;
    if (scope == null || scope.spaceId() == null) {
      base = "public";
    } else {
      String folders = scope.folderIds().stream().sorted().map(String::valueOf)
          .collect(Collectors.joining(","));
      base = scope.spaceId() + "|" + folders + "|" + scope.nullFolderId();
    }
    String normalizedQuery = PlanTextUtils.normalize(query);
    if (normalizedQuery.isEmpty()) {
      return base;
    }
    return base + "|q=" + StrUtil.maxLength(normalizedQuery, 40);
  }

  private record CacheEntry(TagVocabulary vocabulary, long createdAt) {
  }
}
