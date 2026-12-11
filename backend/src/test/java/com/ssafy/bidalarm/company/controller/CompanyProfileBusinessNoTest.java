package com.ssafy.bidalarm.company.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.ssafy.bidalarm.global.auth.AccessTokenProvider;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

/** FR-REVIEW-04.1 사업자번호 중복 불가와 번호가 바뀔 때 참가 이력 지우기. H2. */
@SpringBootTest
@AutoConfigureMockMvc
class CompanyProfileBusinessNoTest {

  private static final String PATH = "/api/companies/me";

  @Autowired MockMvc mockMvc;
  @Autowired JdbcTemplate jdbc;
  @Autowired AccessTokenProvider accessTokenProvider;
  @Autowired PasswordEncoder passwordEncoder;

  @BeforeEach
  void setUp() {
    clean();
    // A(10)는 번호 있음, B(20)는 번호 있음, C(30)·D(40)는 번호 없음
    insertCompany(10, "A건설", "1234567890");
    insertCompany(20, "B설비", "9876543210");
    insertCompany(30, "C전기", null);
    insertCompany(40, "D통신", null);
    insertMember(1, 10, "a@a.com");
    insertMember(2, 20, "b@b.com");
    insertMember(3, 30, "c@c.com");
    insertMember(4, 40, "d@d.com");
  }

  @AfterEach
  void tearDown() {
    clean();
  }

  private void clean() {
    jdbc.update("DELETE FROM company_bid_participation");
    jdbc.update("DELETE FROM company_license");
    jdbc.update("DELETE FROM refresh_token");
    jdbc.update("DELETE FROM member");
    jdbc.update("DELETE FROM company");
  }

  private void insertCompany(long id, String name, String businessNo) {
    jdbc.update(
        "INSERT INTO company (id, name, business_no) VALUES (?, ?, ?)", id, name, businessNo);
  }

  private void insertMember(long id, long companyId, String email) {
    jdbc.update(
        "INSERT INTO member (id, company_id, email, password_hash, name, role, status)"
            + " VALUES (?, ?, ?, ?, '대표', 'OWNER', 'ACTIVE')",
        id,
        companyId,
        email,
        passwordEncoder.encode("abcd1234"));
  }

  private void insertParticipation(long companyId, String bidNo) {
    jdbc.update(
        "INSERT INTO company_bid_participation (company_id, bid_no, agency_code, verified_at)"
            + " VALUES (?, ?, 'AG001', TIMESTAMP '2026-12-01 10:00:00')",
        companyId,
        bidNo);
  }

  private int participationCount(long companyId) {
    return jdbc.queryForObject(
        "SELECT COUNT(*) FROM company_bid_participation WHERE company_id = ?",
        Integer.class,
        companyId);
  }

  private String businessNo(long companyId) {
    return jdbc.queryForObject(
        "SELECT business_no FROM company WHERE id = ?", String.class, companyId);
  }

  private ResultActions putAs(long memberId, long companyId, String body) throws Exception {
    String token = accessTokenProvider.issue(memberId, companyId, "OWNER").token();
    return mockMvc.perform(
        put(PATH)
            .header("Authorization", "Bearer " + token)
            .contentType(MediaType.APPLICATION_JSON)
            .content(body));
  }

  private void 응답은_409_중복(ResultActions r) throws Exception {
    r.andExpect(status().isConflict())
        .andExpect(jsonPath("$.success").value(false))
        .andExpect(jsonPath("$.error.code").value("BUSINESS_NO_DUPLICATED"))
        .andExpect(jsonPath("$.error.message").value("이미 등록된 사업자번호예요"));
  }

  // 1
  @Test
  void 다른_회사가_쓰는_번호로_저장하면_409이고_우리_번호는_그대로다() throws Exception {
    // Given B(20)는 번호가 없는 상태
    jdbc.update("UPDATE company SET business_no = NULL WHERE id = 20");

    // When B가 A(10)의 번호로 저장
    ResultActions result = putAs(2, 20, "{\"name\":\"B설비\",\"businessNo\":\"1234567890\"}");

    // Then
    응답은_409_중복(result);
    assertThat(businessNo(20)).isNull();
  }

  // 2
  @Test
  void 하이픈이_섞인_번호도_정리한_뒤_비교해_409다() throws Exception {
    // When B(20)가 A(10)의 번호를 하이픈 형식으로 저장
    ResultActions result = putAs(2, 20, "{\"name\":\"B설비\",\"businessNo\":\"123-45-67890\"}");

    // Then
    응답은_409_중복(result);
    assertThat(businessNo(20)).isEqualTo("9876543210");
  }

  // 3
  @Test
  void 자기_번호_그대로_다시_저장하면_200이다() throws Exception {
    // When
    ResultActions result = putAs(1, 10, "{\"name\":\"A건설2\",\"businessNo\":\"123-45-67890\"}");

    // Then
    result.andExpect(status().isOk());
    assertThat(businessNo(10)).isEqualTo("1234567890");
  }

  // 4, 11
  @Test
  void 번호_없는_회사_둘이_각각_번호_없이_저장하면_둘_다_200이다() throws Exception {
    // When
    ResultActions c = putAs(3, 30, "{\"name\":\"C전기\"}");
    ResultActions d = putAs(4, 40, "{\"name\":\"D통신\"}");

    // Then
    c.andExpect(status().isOk());
    d.andExpect(status().isOk());
    assertThat(businessNo(30)).isNull();
    assertThat(businessNo(40)).isNull();
  }

  // 5
  @Test
  void 앞_9자리가_같은_9자리_번호는_409가_아니라_400이다() throws Exception {
    // When B(20)가 A의 앞 9자리만 보냄
    ResultActions result = putAs(2, 20, "{\"name\":\"B설비\",\"businessNo\":\"123456789\"}");

    // Then
    result
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.error.code").value("INVALID_INPUT"));
  }

  // 6 (회귀 보호: DB UNIQUE)
  @Test
  void DB에_다른_회사_번호와_같은_값을_바로_넣으면_UNIQUE_위반이다() {
    // When / Then
    assertThatThrownBy(
            () -> jdbc.update("UPDATE company SET business_no = '1234567890' WHERE id = 20"))
        .isInstanceOf(DataIntegrityViolationException.class);
  }

  // 7
  @Test
  void 번호를_다른_번호로_바꾸면_우리_참가_이력이_모두_지워진다() throws Exception {
    // Given
    insertParticipation(10, "R26BK0000001");
    insertParticipation(10, "R26BK0000002");

    // When
    ResultActions result = putAs(1, 10, "{\"name\":\"A건설\",\"businessNo\":\"5555555555\"}");

    // Then
    result.andExpect(status().isOk());
    assertThat(participationCount(10)).isZero();
  }

  // 8
  @Test
  void 번호를_비우면_우리_참가_이력이_지워진다() throws Exception {
    // Given
    insertParticipation(10, "R26BK0000001");

    // When 키 없음 = 비움
    ResultActions result = putAs(1, 10, "{\"name\":\"A건설\"}");

    // Then
    result.andExpect(status().isOk());
    assertThat(businessNo(10)).isNull();
    assertThat(participationCount(10)).isZero();
  }

  // 9
  @Test
  void 같은_번호_그대로_회사명만_바꾸면_참가_이력은_그대로다() throws Exception {
    // Given
    insertParticipation(10, "R26BK0000001");
    insertParticipation(10, "R26BK0000002");

    // When
    ResultActions result = putAs(1, 10, "{\"name\":\"새이름\",\"businessNo\":\"123-45-67890\"}");

    // Then
    result.andExpect(status().isOk());
    assertThat(participationCount(10)).isEqualTo(2);
  }

  // 10
  @Test
  void 번호를_바꾸면서_면허_검사에서_400이면_번호와_이력이_그대로다() throws Exception {
    // Given
    insertParticipation(10, "R26BK0000001");
    String body =
        "{\"name\":\"A건설\",\"businessNo\":\"5555555555\",\"licenses\":[{\"code\":\"ABCD\"}]}";

    // When
    ResultActions result = putAs(1, 10, body);

    // Then
    result
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.error.message").value("면허는 목록에서 골라 주세요"));
    assertThat(businessNo(10)).isEqualTo("1234567890");
    assertThat(participationCount(10)).isEqualTo(1);
  }

  // 11
  @Test
  void 우리가_번호를_바꿔도_다른_회사의_참가_이력은_그대로다() throws Exception {
    // Given
    insertParticipation(10, "R26BK0000001");
    insertParticipation(20, "R26BK0000001");
    insertParticipation(20, "R26BK0000002");

    // When
    putAs(1, 10, "{\"name\":\"A건설\",\"businessNo\":\"5555555555\"}").andExpect(status().isOk());

    // Then
    assertThat(participationCount(10)).isZero();
    assertThat(participationCount(20)).isEqualTo(2);
  }
}
