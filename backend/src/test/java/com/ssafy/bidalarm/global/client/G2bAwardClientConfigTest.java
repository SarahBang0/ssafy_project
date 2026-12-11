package com.ssafy.bidalarm.global.client;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.springframework.boot.convert.ApplicationConversionService;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;

class G2bAwardClientConfigTest {

  private final ApplicationContextRunner runner =
      new ApplicationContextRunner()
          .withInitializer(
              context ->
                  context
                      .getBeanFactory()
                      .setConversionService(ApplicationConversionService.getSharedInstance()))
          .withUserConfiguration(G2bClientConfig.class, G2bAwardClientConfig.class);

  // 12
  @Test
  void 설정을_주지_않으면_개찰결과_Client_빈이_있고_기본_주소는_낙찰_서비스다() {
    // Given & When & Then
    runner.run(
        context -> {
          assertThat(context).hasNotFailed();
          assertThat(context.getBean(G2bAwardClient.class).baseUrl())
              .isEqualTo("https://apis.data.go.kr/1230000/as/ScsbidInfoService");
        });
  }
}
