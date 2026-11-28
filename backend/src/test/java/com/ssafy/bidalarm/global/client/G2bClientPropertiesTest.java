package com.ssafy.bidalarm.global.client;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Duration;
import org.junit.jupiter.api.Test;

class G2bClientPropertiesTest {

  @Test
  void 설정_기본값은_조달청_주소와_연결5초_응답30초이다() {
    // Given & When
    G2bClientProperties props = G2bClientProperties.defaults();

    // Then
    assertThat(props.baseUrl())
        .isEqualTo("https://apis.data.go.kr/1230000/ad/BidPublicInfoService");
    assertThat(props.connectTimeout()).isEqualTo(Duration.ofSeconds(5));
    assertThat(props.readTimeout()).isEqualTo(Duration.ofSeconds(30));
  }
}
