package com.web.yunpicturebackend.agent.memory;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import dev.langchain4j.memory.ChatMemory;
import dev.langchain4j.memory.chat.MessageWindowChatMemory;

@Configuration
public class AgentMemoryConfig {
  @Bean
  public ChatMemory chatMemory() {
    return MessageWindowChatMemory.withMaxMessages(10);
  }
}
