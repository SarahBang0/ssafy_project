package com.ssafy.bidalarm.agency.mapper;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;

import javax.sql.DataSource;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;

/** FR-REVIEW-01.1 이미 있는 코드를 또 넣어도(동시 수집 흉내) 실패하지 않는다. */
@SpringBootTest
class AgencyMapperTest {

  @Autowired AgencyMapper mapper;
  @Autowired DataSource dataSource;

  JdbcTemplate jdbc;

  @BeforeEach
  void setUp() {
    jdbc = new JdbcTemplate(dataSource);
    jdbc.update("DELETE FROM agency");
  }

  @AfterEach
  void tearDown() {
    jdbc.update("DELETE FROM agency");
  }

  // 6
  @Test
  void 이미_있는_코드를_또_넣어도_예외_없이_행도_이름도_그대로다() {
    // Given: 다른 수집이 먼저 B1을 넣었다
    jdbc.update("INSERT INTO agency (code, name) VALUES ('B1', '먼저 들어간 이름')");

    // When / Then
    assertThatCode(() -> mapper.insertIfAbsent("B1", "나중 이름")).doesNotThrowAnyException();
    assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM agency", Integer.class)).isEqualTo(1);
    assertThat(jdbc.queryForObject("SELECT name FROM agency WHERE code = 'B1'", String.class))
        .isEqualTo("먼저 들어간 이름");
  }
}
