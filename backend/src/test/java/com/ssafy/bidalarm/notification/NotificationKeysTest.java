package com.ssafy.bidalarm.notification;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

/** FR-NOTI-01.1 대상 키. */
class NotificationKeysTest {

  // 9
  @Test
  void 공고번호와_차수를_하이픈으로_이은_키를_만든다() {
    // Given
    String bidNo = "R26BK01736987";
    String bidOrd = "001";

    // When
    String key = NotificationKeys.bidOrd(bidNo, bidOrd);

    // Then
    assertThat(key).isEqualTo("R26BK01736987-001");
  }
}
