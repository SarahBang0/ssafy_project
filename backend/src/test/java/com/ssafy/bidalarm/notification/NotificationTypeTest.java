package com.ssafy.bidalarm.notification;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.Arrays;
import java.util.List;
import org.junit.jupiter.api.Test;

/** FR-NOTI-04.3 알림 종류 enum의 알림함 묶음. */
class NotificationTypeTest {

  // 6 (FR-FOLLOW-03.6: 7개, 마지막 AGENCY_NEW=BID)
  @Test
  void COMMENT_NEW만_COMMUNITY이고_나머지_6개는_BID다() {
    // Given
    NotificationType[] all = NotificationType.values();

    // When
    List<String> groups = Arrays.stream(all).map(NotificationType::group).toList();

    // Then
    assertThat(groups).containsExactly("BID", "BID", "BID", "BID", "COMMUNITY", "BID", "BID");
    assertThat(all[all.length - 1].name()).isEqualTo("AGENCY_NEW");
  }
}
