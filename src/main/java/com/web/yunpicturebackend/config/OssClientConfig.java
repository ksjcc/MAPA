package com.web.yunpicturebackend.config;

import com.aliyun.oss.OSS;
import com.aliyun.oss.OSSClientBuilder;
import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * 阿里云 OSS 配置。
 * <p>
 * 密钥建议通过环境变量注入，不要把真实的 AccessKey 提交到代码仓库：
 * ALIYUN_OSS_ENDPOINT、ALIYUN_OSS_ACCESS_KEY_ID、ALIYUN_OSS_ACCESS_KEY_SECRET、ALIYUN_OSS_BUCKET、ALIYUN_OSS_HOST
 */
@Configuration
@ConfigurationProperties(prefix = "oss.client")
@Data
public class OssClientConfig {

  /**
   * OSS 访问域名，例如 https://oss-cn-hangzhou.aliyuncs.com
   */
  private String endpoint;

  /**
   * 阿里云 AccessKey ID
   */
  private String accessKeyId;

  /**
   * 阿里云 AccessKey Secret（注意不要泄露）
   */
  private String accessKeySecret;

  /**
   * Bucket 名称
   */
  private String bucket;

  /**
   * 图片访问域名，例如 https://your-bucket.oss-cn-hangzhou.aliyuncs.com
   * <p>
   * 留空时会根据 endpoint 和 bucket 自动拼接。
   */
  private String host;

  @Bean(destroyMethod = "shutdown")
  public OSS ossClient() {
    return new OSSClientBuilder().build(endpoint, accessKeyId, accessKeySecret);
  }
}
