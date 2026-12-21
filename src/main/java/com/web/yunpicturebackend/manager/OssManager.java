package com.web.yunpicturebackend.manager;

import cn.hutool.core.util.StrUtil;
import com.aliyun.oss.OSS;
import com.aliyun.oss.model.OSSObject;
import com.web.yunpicturebackend.config.OssClientConfig;
import org.springframework.stereotype.Component;

import javax.annotation.Resource;
import java.io.File;
import java.net.URI;

/**
 * 阿里云 OSS 通用操作：上传、下载、删除、生成访问地址。
 */
@Component
public class OssManager {

  @Resource
  private OssClientConfig ossClientConfig;

  @Resource
  private OSS ossClient;

  /**
   * 上传对象
   *
   * @param key  对象键（建议不要以 / 开头）
   * @param file 本地文件
   */
  public void putObject(String key, File file) {
    ossClient.putObject(ossClientConfig.getBucket(), normalizeKey(key), file);
  }

  /**
   * 下载对象
   *
   * @param key 对象键
   */
  public OSSObject getObject(String key) {
    return ossClient.getObject(ossClientConfig.getBucket(), normalizeKey(key));
  }

  /**
   * 删除对象
   *
   * @param key 对象键
   */
  public void deleteObject(String key) {
    if (StrUtil.isBlank(key)) {
      return;
    }
    ossClient.deleteObject(ossClientConfig.getBucket(), normalizeKey(key));
  }

  /**
   * 根据图片 URL 删除对象（兼容数据库里保存的是完整访问地址的情况）
   */
  public void deleteObjectByUrl(String url) {
    String key = resolveKey(url);
    if (StrUtil.isNotBlank(key)) {
      deleteObject(key);
    }
  }

  /**
   * 根据对象键生成可访问的图片地址
   */
  public String getUrl(String key) {
    String normalizedKey = normalizeKey(key);
    String host = resolveHost();
    if (StrUtil.isBlank(host)) {
      return normalizedKey;
    }
    host = host.replaceAll("/+$", "");
    if (!host.startsWith("http://") && !host.startsWith("https://")) {
      host = "https://" + host;
    }
    return host + "/" + normalizedKey;
  }

  private String resolveHost() {
    String host = ossClientConfig.getHost();
    if (StrUtil.isNotBlank(host)) {
      return host;
    }
    String endpoint = ossClientConfig.getEndpoint();
    String bucket = ossClientConfig.getBucket();
    if (StrUtil.isBlank(endpoint) || StrUtil.isBlank(bucket)) {
      return "";
    }
    String cleanEndpoint = endpoint.replaceFirst("^https?://", "").replaceAll("/+$", "");
    return "https://" + bucket + "." + cleanEndpoint;
  }

  private String resolveKey(String url) {
    if (StrUtil.isBlank(url)) {
      return null;
    }
    String value = url.trim();
    if (value.startsWith("http://") || value.startsWith("https://")) {
      try {
        return normalizeKey(new URI(value).getPath());
      } catch (Exception e) {
        return normalizeKey(value);
      }
    }
    return normalizeKey(value);
  }

  private String normalizeKey(String key) {
    if (key == null) {
      return "";
    }
    String normalized = key.trim();
    while (normalized.startsWith("/")) {
      normalized = normalized.substring(1);
    }
    return normalized;
  }
}
