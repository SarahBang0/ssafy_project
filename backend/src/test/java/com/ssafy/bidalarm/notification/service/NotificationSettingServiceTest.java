package com.ssafy.bidalarm.notification.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.ssafy.bidalarm.global.auth.AuthMember;
import com.ssafy.bidalarm.global.exception.BusinessException;
import com.ssafy.bidalarm.global.exception.ErrorCode;
import com.ssafy.bidalarm.notification.dto.NotificationSettingItem;
import com.ssafy.bidalarm.notification.mapper.NotificationMuteMapper;
import java.time.LocalDateTime;
import java.util.List;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;

/** FR-NOTI-04.3 내 알림 설정 보기 규칙. */
@SpringBootTest
class NotificationSettingServiceTest {

  private static final AuthMember ME = new AuthMember(1, 10, "OWNER");
  private static final AuthMember WITHDRAWN = new AuthMember(4, 10, "OWNER");
  private static final List<String> ORDER =
      List.of(
          "PRE_SPEC_BID_OPENED",
          "WATCH_DEADLINE",
          "WATCH_CHANGED",
          "WATCH_CANCELED",
          "COMMENT_NEW",
          "MATCH_NEW",
          "AGENCY_NEW",
          "MEMBER_JOINED");

  @Autowired NotificationSettingService service;
  @Autowired NotificationMuteMapper muteMapper;
  @Autowired JdbcTemplate jdbc;

  @BeforeEach
  void setUp() {
    clean();
    jdbc.update("INSERT INTO company (id, name) VALUES (10, '가나다건설')");
    insertMember(1, "ACTIVE");
    insertMember(2, "ACTIVE");
    insertMember(4, "INACTIVE");
  }

  @AfterEach
  void tearDown() {
    clean();
  }

  private void clean() {
    jdbc.update("DELETE FROM notification_mute");
    jdbc.update("DELETE FROM refresh_token");
    jdbc.update("DELETE FROM member");
    jdbc.update("DELETE FROM company");
  }

  private void insertMember(long id, String status) {
    jdbc.update(
        "INSERT INTO member (id, company_id, email, password_hash, name, role, status)"
            + " VALUES (?, 10, ?, 'x', '회원', 'OWNER', ?)",
        id,
        "m" + id + "@member.test",
        status);
  }

  private void mute(long memberId, String type) {
    muteMapper.mute(memberId, type, LocalDateTime.of(2026, 12, 10, 9, 0));
  }

  // 1
  @Test
  void 끈_것이_없으면_8개_모두_켜짐이고_순서가_정해져_있다() {
    // Given 끈 행 없음
    // When
    List<NotificationSettingItem> items = service.settings(ME).items();

    // Then
    assertThat(items).extracting(NotificationSettingItem::type).containsExactlyElementsOf(ORDER);
    assertThat(items).extracting(NotificationSettingItem::enabled).containsOnly(true);
  }

  // 2
  @Test
  void MATCH_NEW를_끄면_그_줄만_false다() {
    // Given
    mute(1, "MATCH_NEW");

    // When
    List<NotificationSettingItem> items = service.settings(ME).items();

    // Then
    assertThat(items).hasSize(8);
    assertThat(items)
        .filteredOn(i -> !i.enabled())
        .extracting(NotificationSettingItem::type)
        .containsExactly("MATCH_NEW");
  }

  // 3
  @Test
  void 다른_회원만_COMMENT_NEW를_껐으면_내_것은_8개_모두_true다() {
    // Given
    mute(2, "COMMENT_NEW");

    // When
    List<NotificationSettingItem> items = service.settings(ME).items();

    // Then
    assertThat(items).hasSize(8);
    assertThat(items).extracting(NotificationSettingItem::enabled).containsOnly(true);
  }

  // 5
  @Test
  void 탈퇴한_회원이_부르면_UNAUTHORIZED다() {
    // Given 탈퇴 회원(4)
    // When / Then
    assertThatThrownBy(() -> service.settings(WITHDRAWN))
        .isInstanceOfSatisfying(
            BusinessException.class,
            e -> assertThat(e.getErrorCode()).isEqualTo(ErrorCode.UNAUTHORIZED));
  }
}
