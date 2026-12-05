package com.ssafy.bidalarm.agency.mapper;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.ssafy.bidalarm.agency.dto.AgencyReviewInsert;
import java.time.LocalDateTime;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.jdbc.core.JdbcTemplate;

/**
 * FR-REVIEW-02.1 6번. 확인(findReviewId)을 지나친 두 요청이 같은 회원·기관으로 저장하면 실제 유일 키
 * uk_agency_review_member_agency가 DuplicateKeyException을 낸다. 서비스는 이 예외를 409로 바꾼다
 * (AgencyReviewCreateRaceTest). #767 리뷰 참고 1.
 */
@SpringBootTest
class AgencyReviewUniqueKeyTest {

  private static final LocalDateTime NOW = LocalDateTime.of(2026, 12, 5, 10, 0);

  @Autowired AgencyReviewMapper mapper;
  @Autowired JdbcTemplate jdbc;

  long agencyId;

  @BeforeEach
  void setUp() {
    clean();
    jdbc.update("INSERT INTO company (id, name) VALUES (10, '가나다건설')");
    jdbc.update(
        "INSERT INTO member (id, company_id, email, password_hash, name, role, status)"
            + " VALUES (1, 10, 'owner@member.test', 'x', '홍길동', 'OWNER', 'ACTIVE')");
    jdbc.update("INSERT INTO agency (code, name) VALUES ('A1', '가기관')");
    agencyId = jdbc.queryForObject("SELECT id FROM agency WHERE code = 'A1'", Long.class);
  }

  @AfterEach
  void tearDown() {
    clean();
  }

  private void clean() {
    jdbc.update("DELETE FROM agency_review");
    jdbc.update("DELETE FROM agency");
    jdbc.update("DELETE FROM refresh_token");
    jdbc.update("DELETE FROM member");
    jdbc.update("DELETE FROM company");
  }

  private AgencyReviewInsert review(String content) {
    return new AgencyReviewInsert(agencyId, 1, 4, 5, 3, content, NOW);
  }

  @Test
  void 같은_회원이_같은_기관에_두_번_저장하면_유일_키가_DuplicateKeyException을_내고_행은_하나다() {
    // Given 먼저 저장된 리뷰
    mapper.insert(review("먼저"));

    // When / Then 확인을 지나친 두 번째 저장
    assertThatThrownBy(() -> mapper.insert(review("나중"))).isInstanceOf(DuplicateKeyException.class);
    assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM agency_review", Integer.class))
        .isEqualTo(1);
  }
}
