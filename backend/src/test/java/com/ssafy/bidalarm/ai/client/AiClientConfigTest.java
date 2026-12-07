package com.ssafy.bidalarm.ai.client;

import static org.assertj.core.api.Assertions.assertThat;

import com.fasterxml.jackson.databind.ObjectMapper;
import java.io.IOException;
import java.net.ServerSocket;
import java.time.Duration;
import org.junit.jupiter.api.Test;
import org.springframework.boot.convert.ApplicationConversionService;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;

/** FR-AI-01.6 케이스 1(설정 읽기)·11(AI 서버가 꺼져 있어도 켜진다). */
class AiClientConfigTest {

  private ApplicationContextRunner runner() {
    return new ApplicationContextRunner()
        .withInitializer(
            context ->
                context
                    .getBeanFactory()
                    .setConversionService(ApplicationConversionService.getSharedInstance()))
        .withBean(ObjectMapper.class, ObjectMapper::new)
        .withUserConfiguration(AiClientConfig.class);
  }

  private static int closedPort() throws IOException {
    try (ServerSocket socket = new ServerSocket(0)) {
      return socket.getLocalPort();
    }
  }

  // 1
  @Test
  void 주소와_키만_주면_제한_시간은_연결_3초_응답_120초다() {
    // Given
    ApplicationContextRunner runner =
        runner().withPropertyValues("ai.base-url=http://ai:8000", "ai.internal-key=KEY-1");

    // When & Then
    runner.run(
        context -> {
          assertThat(context).hasNotFailed();
          AiClientProperties props = context.getBean(AiClientProperties.class);
          assertThat(props.baseUrl()).isEqualTo("http://ai:8000");
          assertThat(props.internalKey()).isEqualTo("KEY-1");
          assertThat(props.connectTimeout()).isEqualTo(Duration.ofSeconds(3));
          assertThat(props.readTimeout()).isEqualTo(Duration.ofSeconds(120));
        });
  }

  // 11
  @Test
  void AI_서버가_꺼져_있어도_컨텍스트가_켜지고_AiClient_빈이_있다() throws IOException {
    // Given
    ApplicationContextRunner runner =
        runner()
            .withPropertyValues(
                "ai.base-url=http://127.0.0.1:" + closedPort(), "ai.internal-key=KEY-1");

    // When & Then
    runner.run(
        context -> {
          assertThat(context).hasNotFailed();
          assertThat(context).hasSingleBean(AiClient.class);
        });
  }
}
