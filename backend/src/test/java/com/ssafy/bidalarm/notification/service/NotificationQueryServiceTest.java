package com.ssafy.bidalarm.notification.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.ssafy.bidalarm.global.auth.AuthMember;
import com.ssafy.bidalarm.global.exception.BusinessException;
import com.ssafy.bidalarm.global.exception.ErrorCode;
import com.ssafy.bidalarm.notification.dto.NotificationItem;
import com.ssafy.bidalarm.notification.dto.NotificationListResponse;
import java.util.List;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;

/**
 * FR-NOTI-02.1 내 알림 목록 규칙. 정렬·title·쪽·남의 알림·탈퇴는 여기서만 본다. 기준 시각 2026-12-07 10:00 KST (조회는 시계를 쓰지 않아
 * 만든 시각을 직접 넣는다).
 */
@SpringBootTest
class NotificationQueryServiceTest {

  private static final AuthMember ME = new AuthMember(1, 10, "OWNER");
  private static final AuthMember WITHDRAWN = new AuthMember(4, 10, "OWNER");

  @Autowired NotificationQueryService service;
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
    jdbc.update("DELETE FROM notification");
    jdbc.update("DELETE FROM post");
    jdbc.update("DELETE FROM bid_notice");
    jdbc.update("DELETE FROM bid");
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

  private long insertNotification(
      long memberId, String type, String targetKey, String linkId, String createdAt) {
    jdbc.update(
        "INSERT INTO notification (member_id, type, target_key, link_id, read_at, created_at)"
            + " VALUES (?, ?, ?, ?, NULL, ?)",
        memberId,
        type,
        targetKey,
        linkId,
        createdAt);
    return jdbc.queryForObject("SELECT MAX(id) FROM notification", Long.class);
  }

  private long deadline(long memberId, String key, String createdAt) {
    return insertNotification(memberId, "WATCH_DEADLINE", key, key, createdAt);
  }

  private void insertNotice(String bidNo, String ord, String title) {
    jdbc.update(
        "INSERT INTO bid (bid_no) VALUES (?) ON DUPLICATE KEY UPDATE bid_no = bid_no", bidNo);
    jdbc.update(
        "INSERT INTO bid_notice (bid_no, bid_ord, title, raw_json, collected_at)"
            + " VALUES (?, ?, ?, '{}', '2026-12-07 09:00:00')",
        bidNo,
        ord,
        title);
  }

  private List<Long> ids(NotificationListResponse r) {
    return r.items().stream().map(NotificationItem::id).toList();
  }

  // 1
  @Test
  void 내_알림은_최신순이고_같은_시각이면_id가_큰_것이_먼저다() {
    // Given 12/05, 12/06, 12/07 같은 시각 2개
    long d5 = deadline(1, "A-000", "2026-12-05 09:00:00");
    long d6 = deadline(1, "B-000", "2026-12-06 09:00:00");
    long d7a = deadline(1, "C-000", "2026-12-07 09:00:00");
    long d7b = deadline(1, "D-000", "2026-12-07 09:00:00");

    // When
    NotificationListResponse result = service.list(ME, null, null);

    // Then
    assertThat(ids(result)).containsExactly(d7b, d7a, d6, d5);
  }

  // 3
  @Test
  void title은_공고는_최신_차수_공고명_댓글은_글_제목이고_대상이_없으면_null로_목록에_남는다() {
    // Given ① 공고(차수 000·001) ② 글 ③ 공고·글이 없는 link_id
    insertNotice("R26BK001", "000", "옛 공고명");
    insertNotice("R26BK001", "001", "정정된 공고명");
    jdbc.update(
        "INSERT INTO post (id, member_id, category, title, content, created_at, updated_at)"
            + " VALUES (500, 2, 'FREE', '글 제목', '본문', '2026-12-06 09:00:00', '2026-12-06 09:00:00')");
    long n1 =
        insertNotification(1, "WATCH_DEADLINE", "R26BK001-001", "R26BK001", "2026-12-07 09:00:00");
    long n2 = insertNotification(1, "COMMENT_NEW", "c-1", "500", "2026-12-06 09:00:00");
    long n3 = insertNotification(1, "WATCH_CHANGED", "X-001", "R26NONE", "2026-12-05 09:00:00");

    // When
    NotificationListResponse result = service.list(ME, null, null);

    // Then
    assertThat(ids(result)).containsExactly(n1, n2, n3);
    assertThat(result.items().get(0).title()).isEqualTo("정정된 공고명");
    assertThat(result.items().get(1).title()).isEqualTo("글 제목");
    assertThat(result.items().get(2).title()).isNull();
  }

  // 4
  @Test
  void 알림_25건이면_2쪽_20개씩은_5건과_전체_25이고_생략하면_1쪽_20개다() {
    // Given
    for (int i = 1; i <= 25; i++) {
      deadline(1, "K" + i + "-000", String.format("2026-12-06 09:%02d:00", i));
    }

    // When
    NotificationListResponse second = service.list(ME, 2, 20);
    NotificationListResponse defaults = service.list(ME, null, null);

    // Then
    assertThat(second.items()).hasSize(5);
    assertThat(second.totalCount()).isEqualTo(25);
    assertThat(defaults.page()).isEqualTo(1);
    assertThat(defaults.size()).isEqualTo(20);
    assertThat(defaults.items()).hasSize(20);
  }

  // 5
  @Test
  void page가_0이거나_size가_0_또는_101이면_INVALID_INPUT이다() {
    // Given 알림 없음
    // When / Then
    assertThatThrownBy(() -> service.list(ME, 0, null))
        .satisfies(NotificationQueryServiceTest::invalid);
    assertThatThrownBy(() -> service.list(ME, null, 0))
        .satisfies(NotificationQueryServiceTest::invalid);
    assertThatThrownBy(() -> service.list(ME, null, 101))
        .satisfies(NotificationQueryServiceTest::invalid);
  }

  private static void invalid(Throwable e) {
    assertThat(e)
        .isInstanceOfSatisfying(
            BusinessException.class,
            b -> assertThat(b.getErrorCode()).isEqualTo(ErrorCode.INVALID_INPUT));
  }

  // 6
  @Test
  void 범위_밖_쪽이나_알림이_없으면_빈_items다() {
    // Given 25건 보유 회원 1, 알림 없는 회원 2
    for (int i = 1; i <= 25; i++) {
      deadline(1, "K" + i + "-000", String.format("2026-12-06 09:%02d:00", i));
    }

    // When
    NotificationListResponse far = service.list(ME, 99, 20);
    NotificationListResponse none = service.list(new AuthMember(2, 10, "OWNER"), null, null);

    // Then
    assertThat(far.items()).isEmpty();
    assertThat(none.items()).isEmpty();
    assertThat(none.totalCount()).isZero();
  }

  // 7
  @Test
  void 다른_회원의_알림은_같은_회사여도_나오지_않는다() {
    // Given
    long mine = deadline(1, "A-000", "2026-12-06 09:00:00");
    deadline(2, "B-000", "2026-12-07 09:00:00");

    // When
    NotificationListResponse result = service.list(ME, null, null);

    // Then
    assertThat(ids(result)).containsExactly(mine);
    assertThat(result.totalCount()).isEqualTo(1);
  }

  // 8
  @Test
  void 탈퇴한_회원이_부르면_UNAUTHORIZED다() {
    // Given 탈퇴 회원(4)
    // When / Then
    assertThatThrownBy(() -> service.list(WITHDRAWN, null, null))
        .isInstanceOfSatisfying(
            BusinessException.class,
            e -> assertThat(e.getErrorCode()).isEqualTo(ErrorCode.UNAUTHORIZED));
  }
}
