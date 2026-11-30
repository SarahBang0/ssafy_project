package com.ssafy.bidalarm.bid.mapper;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.LocalDateTime;
import javax.sql.DataSource;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mybatis.spring.boot.test.autoconfigure.MybatisTest;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.jdbc.AutoConfigureTestDatabase;
import org.springframework.jdbc.core.JdbcTemplate;

/** FR-BID-01.1 수집 기준 시각 조회. */
@MybatisTest
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
class CollectLogMapperTest {

  private static final LocalDateTime T08 = LocalDateTime.of(2026, 12, 3, 8, 0);
  private static final LocalDateTime T10 = LocalDateTime.of(2026, 12, 3, 10, 0);
  private static final LocalDateTime T11 = LocalDateTime.of(2026, 12, 3, 11, 0);
  private static final LocalDateTime T12 = LocalDateTime.of(2026, 12, 3, 12, 0);

  @Autowired CollectLogMapper mapper;
  @Autowired DataSource dataSource;

  JdbcTemplate jdbc;

  @BeforeEach
  void setUp() {
    jdbc = new JdbcTemplate(dataSource);
    // 테스트 트랜잭션 안에서 비우므로 끝나면 롤백된다.
    jdbc.update("DELETE FROM collect_log");
  }

  private void insertLog(String jobType, String status, LocalDateTime rangeEnd) {
    jdbc.update(
        "INSERT INTO collect_log (job_type, range_start, range_end, status, started_at)"
            + " VALUES (?, ?, ?, ?, ?)",
        jobType,
        rangeEnd.minusHours(2),
        rangeEnd,
        status,
        rangeEnd);
  }

  @Test
  @DisplayName("[1] BID 성공 10시를 먼저, 8시를 나중에 넣어도 가장 늦은 range_end 10시를 돌려준다")
  void 늦은_시각을_먼저_넣어도_가장_늦은_range_end를_돌려준다() {
    insertLog("BID", "SUCCESS", T10);
    insertLog("BID", "SUCCESS", T08);

    assertThat(mapper.findLastBidSuccessEnd()).contains(T10);
  }

  @Test
  @DisplayName("[2] BID 성공 8시를 먼저, 10시를 나중에 넣어도 넣은 순서·id와 무관하게 10시를 돌려준다")
  void 이른_시각을_먼저_넣어도_가장_늦은_range_end를_돌려준다() {
    insertLog("BID", "SUCCESS", T08);
    insertLog("BID", "SUCCESS", T10);

    assertThat(mapper.findLastBidSuccessEnd()).contains(T10);
  }

  @Test
  @DisplayName("[3] PRE_SPEC 성공 12시가 있어도 BID 성공 10시만 본다")
  void 사전규격_성공은_무시한다() {
    insertLog("PRE_SPEC", "SUCCESS", T12);
    insertLog("BID", "SUCCESS", T10);

    assertThat(mapper.findLastBidSuccessEnd()).contains(T10);
  }

  @Test
  @DisplayName("[4] BID 실패 12시가 있어도 BID 성공 10시를 돌려준다")
  void 실패한_수집은_무시한다() {
    insertLog("BID", "FAILED", T12);
    insertLog("BID", "SUCCESS", T10);

    assertThat(mapper.findLastBidSuccessEnd()).contains(T10);
  }

  @Test
  @DisplayName("[5] BID 진행중 12시가 있어도 BID 성공 10시를 돌려준다")
  void 진행중인_수집은_무시한다() {
    insertLog("BID", "RUNNING", T12);
    insertLog("BID", "SUCCESS", T10);

    assertThat(mapper.findLastBidSuccessEnd()).contains(T10);
  }

  @Test
  @DisplayName("[6] BID 성공이 하나도 없으면 예외 없이 empty를 돌려준다")
  void BID_성공이_없으면_empty를_돌려준다() {
    insertLog("PRE_SPEC", "SUCCESS", T12);
    insertLog("BID", "FAILED", T11);
    insertLog("BID", "RUNNING", T10);

    assertThat(mapper.findLastBidSuccessEnd()).isEmpty();
  }

  @Test
  @DisplayName("[7] collect_log가 비어 있으면 예외 없이 empty를 돌려준다")
  void collect_log가_비면_empty를_돌려준다() {
    assertThat(mapper.findLastBidSuccessEnd()).isEmpty();
  }
}
