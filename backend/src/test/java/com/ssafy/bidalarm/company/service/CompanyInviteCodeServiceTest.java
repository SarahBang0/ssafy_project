package com.ssafy.bidalarm.company.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

/** FR-USER-07.2 케이스 8: 이미 다른 코드가 저장돼 있으면 새 코드로 덮지 않고 저장된 값을 돌려준다. */
@SpringBootTest
class CompanyInviteCodeServiceTest {

  @Autowired CompanyInviteCodeService service;
  @Autowired JdbcTemplate jdbc;
  @MockitoBean InviteCodeGenerator generator;

  @BeforeEach
  void setUp() {
    clean();
    jdbc.update("INSERT INTO company (id, name, invite_code) VALUES (10, '가나다건설', 'SAVED234')");
    jdbc.update(
        "INSERT INTO member (id, company_id, email, password_hash, name, role, status, member_type)"
            + " VALUES (1, 10, 'owner@a.com', 'x', '이름', 'OWNER', 'ACTIVE', 'COMPANY')");
  }

  @AfterEach
  void tearDown() {
    clean();
  }

  private void clean() {
    jdbc.update("DELETE FROM refresh_token");
    jdbc.update("DELETE FROM member");
    jdbc.update("DELETE FROM company");
  }

  // 8 (회귀 보호 후보: 코드가 이미 있으면 읽기 경로)
  @Test
  void 이미_저장된_코드가_있으면_생성기_값으로_덮지_않고_저장된_코드를_돌려준다() {
    // Given 생성기는 다른 값을 낼 수 있지만 저장값이 이미 있다 ("없을 때만 저장"이 0행)
    when(generator.next()).thenReturn("OTHER567");

    // When
    String code = service.getOrCreate(1);

    // Then
    assertThat(code).isEqualTo("SAVED234");
    assertThat(jdbc.queryForObject("SELECT invite_code FROM company WHERE id = 10", String.class))
        .isEqualTo("SAVED234");
    verify(generator, never()).next();
  }

  // 8 (진짜 0행 경로)
  @Test
  void 없을_때만_저장이_0행이면_먼저_저장된_코드를_돌려준다() {
    // Given 코드 없는 회사. 생성기가 불리는 순간 동시 GET이 먼저 WINNER23을 저장한다
    jdbc.update("UPDATE company SET invite_code = NULL WHERE id = 10");
    doAnswer(
            inv -> {
              jdbc.update("UPDATE company SET invite_code = 'WINNER23' WHERE id = 10");
              return "LOSER234";
            })
        .when(generator)
        .next();

    // When
    String code = service.getOrCreate(1);

    // Then
    assertThat(code).isEqualTo("WINNER23");
    assertThat(jdbc.queryForObject("SELECT invite_code FROM company WHERE id = 10", String.class))
        .isEqualTo("WINNER23");
  }
}
