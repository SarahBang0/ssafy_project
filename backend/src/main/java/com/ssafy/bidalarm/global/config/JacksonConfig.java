package com.ssafy.bidalarm.global.config;

import com.fasterxml.jackson.datatype.jsr310.ser.LocalDateTimeSerializer;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import org.springframework.boot.autoconfigure.jackson.Jackson2ObjectMapperBuilderCustomizer;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/** API 날짜 직렬화: LocalDateTime을 KST 오프셋이 붙은 ISO 8601로 낸다 (값 변환 없음). */
@Configuration
public class JacksonConfig {

  private static final DateTimeFormatter KST_ISO =
      DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH:mm:ss'+09:00'");

  @Bean
  public Jackson2ObjectMapperBuilderCustomizer kstDateTimeCustomizer() {
    return builder ->
        builder.serializerByType(LocalDateTime.class, new LocalDateTimeSerializer(KST_ISO));
  }
}
