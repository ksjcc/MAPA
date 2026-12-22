package com.web.yunpicturebackend.agent.config;

import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import dev.langchain4j.model.chat.ChatLanguageModel;
import dev.langchain4j.model.chat.StreamingChatLanguageModel;
import dev.langchain4j.model.openai.OpenAiChatModel;
import dev.langchain4j.model.openai.OpenAiStreamingChatModel;

@Configuration
public class AiConfig {

  @Bean
  @Qualifier("agentChatModel")
  public ChatLanguageModel agentChatModel(
      @Value("${langchain4j.qwen-vl.api-key}") String apiKey,
      @Value("${langchain4j.qwen-vl.base-url}") String baseUrl,
      @Value("${langchain4j.qwen-vl.model-name}") String modelName,
      @Value("${langchain4j.qwen-vl.temperature:0.2}") Double temperature) {
    // 文本对话统一复用通义千问配置，不再要求单独的 DeepSeek key
    return OpenAiChatModel.builder()
        .apiKey(apiKey)
        .baseUrl(baseUrl)
        .modelName(modelName)
        .temperature(temperature)
        .build();
  }

  @Bean
  @Qualifier("visionChatModel")
  public ChatLanguageModel visionChatModel(
      @Value("${langchain4j.qwen-vl.api-key}") String apiKey,
      @Value("${langchain4j.qwen-vl.base-url}") String baseUrl,
      @Value("${langchain4j.qwen-vl.model-name}") String modelName,
      @Value("${langchain4j.qwen-vl.temperature:0.2}") Double temperature) {
    return OpenAiChatModel.builder()
        .apiKey(apiKey)
        .baseUrl(baseUrl)
        .modelName(modelName)
        .temperature(temperature)
        .build();
  }

  @Bean
  public StreamingChatLanguageModel streamingChatLanguageModel(
      @Value("${langchain4j.qwen-vl.api-key}") String apiKey,
      @Value("${langchain4j.qwen-vl.base-url}") String baseUrl,
      @Value("${langchain4j.qwen-vl.model-name}") String modelName,
      @Value("${langchain4j.qwen-vl.temperature:0.2}") Double temperature) {
    return OpenAiStreamingChatModel.builder()
        .apiKey(apiKey)
        .baseUrl(baseUrl)
        .modelName(modelName)
        .temperature(temperature)
        .build();
  }
}
