package com.web.yunpicturebackend.config;

import java.util.concurrent.TimeUnit;

import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Lazy;

import cn.hutool.core.util.StrUtil;
import io.milvus.client.MilvusServiceClient;
import io.milvus.param.ConnectParam;

@Configuration
@EnableConfigurationProperties(MilvusProperties.class)
public class MilvusConfig {

  /**
   * 延迟创建 Milvus 客户端：Milvus 在构造客户端时就会进行 gRPC 握手，
   * 若此时 Milvus 未启动会直接抛异常并阻断整个 Spring 上下文。
   * 这里只在真正访问向量能力时才创建客户端，Milvus 不可用不影响后端其他功能启动。
   */
  @Bean
  @Lazy
  public MilvusServiceClient milvusClient(MilvusProperties milvusProperties) {
    return createClient(milvusProperties);
  }

  /**
   * 供 {@code MilvusManager} 在首次使用时懒加载客户端。
   */
  public static MilvusServiceClient createClient(MilvusProperties milvusProperties) {
    ConnectParam.Builder builder = ConnectParam.newBuilder()
        .withHost(milvusProperties.getHost())
        .withPort(milvusProperties.getPort())
        .withConnectTimeout(milvusProperties.getConnectTimeoutMs(), TimeUnit.MILLISECONDS)
        .withKeepAliveTime(milvusProperties.getKeepAliveTimeMs(), TimeUnit.MILLISECONDS)
        .withKeepAliveTimeout(milvusProperties.getKeepAliveTimeoutMs(), TimeUnit.MILLISECONDS)
        .withIdleTimeout(milvusProperties.getIdleTimeoutMs(), TimeUnit.MILLISECONDS)
        .withRpcDeadline(milvusProperties.getRpcDeadlineMs(), TimeUnit.MILLISECONDS)
        .withSecure(Boolean.TRUE.equals(milvusProperties.getSecure()));

    if (StrUtil.isNotBlank(milvusProperties.getDatabase())) {
      builder.withDatabaseName(milvusProperties.getDatabase());
    }
    if (StrUtil.isNotBlank(milvusProperties.getToken())) {
      builder.withToken(milvusProperties.getToken());
    } else if (StrUtil.isNotBlank(milvusProperties.getUsername())
        && StrUtil.isNotBlank(milvusProperties.getPassword())) {
      builder.withAuthorization(milvusProperties.getUsername(), milvusProperties.getPassword());
    }

    return new MilvusServiceClient(builder.build());
  }
}
