package com.ssafy.bidalarm.notification;

import static org.assertj.core.api.Assertions.assertThat;

import com.ssafy.bidalarm.company.service.CompanyConditionService;
import com.ssafy.bidalarm.match.mapper.RecommendedBidMapper;
import com.ssafy.bidalarm.match.service.RecommendedBidReader;
import com.ssafy.bidalarm.notification.mapper.MatchNewBidMapper;
import com.ssafy.bidalarm.notification.mapper.NotificationMapper;
import com.ssafy.bidalarm.notification.service.MatchNewBidNotifier;
import com.ssafy.bidalarm.notification.service.NotificationWriter;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;

/** FR-NOTI-01.6 맞춤 새 공고 알림. 고정 시계(KST 2026-12-07 10:00:00) + H2. */
@SpringBootTest
class MatchNewBidNotifierTest {

  private static final ZoneId KST = ZoneId.of("Asia/Seoul");
  private static final String BID = "R26BK09200001";
  private static final long COMPANY_A = 9201;

  @Autowired MatchNewBidMapper newBidMapper;
  @Autowired CompanyConditionService conditionService;
  @Autowired RecommendedBidMapper recommendedMapper;
  @Autowired NotificationMapper notificationMapper;
  @Autowired JdbcTemplate jdbc;

  private MatchNewBidNotifier notifier;

  @BeforeEach
  void setUp() {
    clean();
    jdbc.update("INSERT INTO company (id, name) VALUES (?, '가나다소프트')", COMPANY_A);
    member(9211, "ACTIVE");
    member(9212, "ACTIVE");
    member(9213, "INACTIVE");
    jdbc.update(
        "INSERT INTO company_keyword (company_id, type, keyword) VALUES (?, 'INCLUDE', '소프트웨어')",
        COMPANY_A);
    Clock clock = Clock.fixed(Instant.parse("2026-12-07T01:00:00Z"), KST);
    notifier =
        new MatchNewBidNotifier(
            newBidMapper,
            conditionService,
            new RecommendedBidReader(clock, recommendedMapper),
            new NotificationWriter(notificationMapper, clock),
            clock);
  }

  @AfterEach
  void tearDown() {
    clean();
  }

  private void clean() {
    jdbc.update("DELETE FROM notification");
    jdbc.update("DELETE FROM bid_notice WHERE bid_no LIKE 'R26BK092%'");
    jdbc.update("DELETE FROM bid WHERE bid_no LIKE 'R26BK092%'");
    jdbc.update("DELETE FROM refresh_token");
    jdbc.update("DELETE FROM member WHERE company_id = ?", COMPANY_A);
    jdbc.update("DELETE FROM company WHERE id = ?", COMPANY_A);
  }

  private void member(long id, String status) {
    jdbc.update(
        "INSERT INTO member (id, company_id, email, password_hash, name, role, status)"
            + " VALUES (?, ?, ?, 'x', '회원', 'MEMBER', ?)",
        id,
        COMPANY_A,
        id + "@member.test",
        status);
  }

  /** 처음 수집 시각(bid.created_at)이 createdAt인 공고 + 000차 ACTIVE 차수. 마감은 아직 멀다. */
  private void bid(String bidNo, String createdAt, String title, String categoryMid) {
    jdbc.update("INSERT INTO bid (bid_no, created_at) VALUES (?, ?)", bidNo, createdAt);
    notice(bidNo, "000", title, categoryMid, "2026-11-20 10:00:00");
  }

  private void notice(
      String bidNo, String ord, String title, String categoryMid, String collectedAt) {
    jdbc.update(
        "INSERT INTO bid_notice (bid_no, bid_ord, status, title, close_at, category_mid_name,"
            + " raw_json, collected_at) VALUES (?, ?, 'ACTIVE', ?, '2026-12-20 18:00:00', ?, '{}',"
            + " ?)",
        bidNo,
        ord,
        title,
        categoryMid,
        collectedAt);
  }

  private int count() {
    return jdbc.queryForObject("SELECT COUNT(*) FROM notification", Integer.class);
  }

  // 1
  @Test
  void 한시간_전에_처음_수집된_맞춤_공고는_ACTIVE_회원_둘에게_각_한_건_알린다() {
    // Given
    bid(BID, "2026-12-07 09:00:00", "소프트웨어 개발 용역", null);

    // When
    int created = notifier.run();

    // Then
    assertThat(created).isEqualTo(2);
    List<Map<String, Object>> rows =
        jdbc.queryForList("SELECT * FROM notification ORDER BY member_id");
    assertThat(rows).hasSize(2);
    assertThat(rows.get(0).get("MEMBER_ID")).isEqualTo(9211L);
    assertThat(rows.get(1).get("MEMBER_ID")).isEqualTo(9212L);
    for (Map<String, Object> row : rows) {
      assertThat(row.get("TYPE")).isEqualTo("MATCH_NEW");
      assertThat(row.get("TARGET_KEY")).isEqualTo(BID);
      assertThat(row.get("LINK_ID")).isEqualTo(BID);
    }
  }

  // 2
  @Test
  void 지금_4시간_전_정각에_수집된_공고는_알리고_1초_전이면_알리지_않는다() {
    // Given
    bid("R26BK09200011", "2026-12-07 06:00:00", "소프트웨어 개발 용역", null);
    bid("R26BK09200012", "2026-12-07 05:59:59", "소프트웨어 개발 용역", null);

    // When
    int created = notifier.run();

    // Then
    assertThat(created).isEqualTo(2);
    List<String> targets =
        jdbc.queryForList("SELECT DISTINCT target_key FROM notification", String.class);
    assertThat(targets).containsExactly("R26BK09200011");
  }

  // 3
  @Test
  void 새_공고가_제외_키워드를_포함하면_알리지_않는다() {
    // Given
    jdbc.update(
        "INSERT INTO company_keyword (company_id, type, keyword) VALUES (?, 'EXCLUDE', '행사')",
        COMPANY_A);
    bid(BID, "2026-12-07 09:00:00", "소프트웨어 행사 운영", null);

    // When
    int created = notifier.run();

    // Then
    assertThat(created).isZero();
    assertThat(count()).isZero();
  }

  // 4
  @Test
  void 관심_키워드와_분류가_모두_없는_회사에는_알리지_않는다() {
    // Given
    jdbc.update("DELETE FROM company_keyword WHERE company_id = ?", COMPANY_A);
    jdbc.update("UPDATE company SET budget_min = 1000 WHERE id = ?", COMPANY_A);
    bid(BID, "2026-12-07 09:00:00", "소프트웨어 개발 용역", null);

    // When
    int created = notifier.run();

    // Then
    assertThat(created).isZero();
    assertThat(count()).isZero();
  }

  // 5
  @Test
  void 처음_수집은_어제이고_정정_차수만_오늘_들어왔으면_알리지_않는다() {
    // Given
    bid(BID, "2026-12-06 09:00:00", "소프트웨어 개발 용역", null);
    notice(BID, "001", "소프트웨어 개발 용역 정정", null, "2026-12-07 09:00:00");

    // When
    int created = notifier.run();

    // Then
    assertThat(created).isZero();
    assertThat(count()).isZero();
  }

  // 6
  @Test
  void 두_번_실행하면_두_번째는_0을_돌려주고_행은_그대로다() {
    // Given
    bid(BID, "2026-12-07 09:00:00", "소프트웨어 개발 용역", null);
    notifier.run();

    // When
    int second = notifier.run();

    // Then
    assertThat(second).isZero();
    assertThat(count()).isEqualTo(2);
  }

  // 7
  @Test
  void 맞춤_결과가_101개여도_두_번째_쪽에_있는_새_공고까지_알린다() {
    // Given: 관심 분류까지 맞는 옛 공고 100개(점수 2)가 앞 쪽을 채우고, 새 공고(점수 1)는 뒤로 밀린다.
    jdbc.update(
        "INSERT INTO company_category (company_id, category_name) VALUES (?, '정보통신')", COMPANY_A);
    for (int i = 0; i < 100; i++) {
      bid(String.format("R26BK0921%04d", i), "2026-12-01 09:00:00", "소프트웨어 옛 공고", "정보통신");
    }
    bid(BID, "2026-12-07 09:00:00", "소프트웨어 새 공고", null);

    // When
    int created = notifier.run();

    // Then
    assertThat(created).isEqualTo(2);
    List<String> targets =
        jdbc.queryForList("SELECT DISTINCT target_key FROM notification", String.class);
    assertThat(targets).containsExactly(BID);
  }
}
