package com.ssafy.bidalarm.global.client;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;

class G2bPreSpecClientConfigTest {

  private final ApplicationContextRunner runner =
      new ApplicationContextRunner()
          // 공고 설정(G2bClientConfig)은 Duration 변환기가 없는 이 러너에서 시작하지 못해, 그 빈 대신 기본값을 넣는다 (Red 뒤 변경, 지은
          // 승인 12/02)
          .withBean(G2bClientProperties.class, G2bClientProperties::defaults)
          .withUserConfiguration(G2bPreSpecClientConfig.class);

  // 10
  @Test
  void 설정을_주지_않으면_사전규격_주소는_기본값이고_공고_주소와_따로이다() {
    // Given & When & Then
    runner.run(
        context -> {
          assertThat(context).hasNotFailed();
          assertThat(context.getBean(G2bPreSpecClient.class).baseUrl())
              .isEqualTo("https://apis.data.go.kr/1230000/ao/HrcspSsstndrdInfoService");
          assertThat(context.getBean(G2bClientProperties.class).baseUrl())
              .isEqualTo("https://apis.data.go.kr/1230000/ad/BidPublicInfoService");
        });
  }
}
