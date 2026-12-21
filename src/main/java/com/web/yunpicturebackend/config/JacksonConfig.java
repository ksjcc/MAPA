package com.web.yunpicturebackend.config;

import com.fasterxml.jackson.core.JsonGenerator;
import com.fasterxml.jackson.databind.JsonSerializer;
import com.fasterxml.jackson.databind.SerializerProvider;
import org.springframework.boot.autoconfigure.jackson.Jackson2ObjectMapperBuilderCustomizer;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.io.IOException;

/**
 * JSON 序列化配置。
 * <p>
 * 雪花算法生成的 ID 超过了 JavaScript Number 的安全整数范围（2^53 - 1），
 * 若直接以数字返回，前端 JSON.parse 后会丢失精度，导致按 ID 查询时找不到记录。
 * 这里仅将超出安全范围的 Long 序列化为字符串，容量、数量等普通数值仍保持数字类型。
 */
@Configuration
public class JacksonConfig {

  /** JavaScript Number 能精确表示的最大整数 2^53 - 1 */
  private static final long JS_MAX_SAFE_INTEGER = 9007199254740991L;

  @Bean
  public Jackson2ObjectMapperBuilderCustomizer jsSafeLongCustomizer() {
    return builder -> {
      JsonSerializer<Long> serializer = new JsonSerializer<Long>() {
        @Override
        public void serialize(Long value, JsonGenerator gen, SerializerProvider serializers) throws IOException {
          if (value == null) {
            gen.writeNull();
          } else if (value >= -JS_MAX_SAFE_INTEGER && value <= JS_MAX_SAFE_INTEGER) {
            gen.writeNumber(value);
          } else {
            gen.writeString(value.toString());
          }
        }
      };
      builder.serializerByType(Long.class, serializer);
      builder.serializerByType(Long.TYPE, serializer);
    };
  }
}
