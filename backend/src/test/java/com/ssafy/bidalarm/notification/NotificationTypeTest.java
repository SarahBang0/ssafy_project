package com.ssafy.bidalarm.notification;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.Arrays;
import java.util.List;
import org.junit.jupiter.api.Test;

/** FR-NOTI-04.3 알림 종류 enum의 알림함 묶음. */
class NotificationTypeTest {

  // 6 (FR-USER-07.20: 8개, 마지막 MEMBER_JOINED=COMMUNITY)
  @Test
  void COMMENT_NEW와_MEMBER_JOINED만_COMMUNITY이고_나머지_6개는_BID다() {
    // Given
    NotificationType[] all = NotificationType.values();

    // When
    List<String> groups = Arrays.stream(all).map(NotificationType::group).toList();

    // Then
    assertThat(groups)
        .containsExactly("BID", "BID", "BID", "BID", "COMMUNITY", "BID", "BID", "COMMUNITY");
    assertThat(all[all.length - 1].name()).isEqualTo("MEMBER_JOINED");
  }
}
