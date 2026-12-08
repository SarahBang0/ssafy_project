package com.ssafy.bidalarm.bid.controller;

import static org.hamcrest.Matchers.hasKey;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.nullValue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.ssafy.bidalarm.global.auth.AccessTokenProvider;
import java.net.URI;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

/** FR-BID-06.4 GET /api/bids/{bidNo}/qualification. H2 + MockMvc. */
@SpringBootTest
@AutoConfigureMockMvc
class BidQualificationControllerTest {

  private static final String NO = "X000000000001";
  private static final String URL = "/api/bids/" + NO + "/qualification";

  @Autowired MockMvc mockMvc;
  @Autowired JdbcTemplate jdbc;
  @Autowired AccessTokenProvider accessTokenProvider;
  @Autowired PasswordEncoder passwordEncoder;

  @BeforeEach
  void setUp() {
    clean();
    // 회사 10: 지역 부산광역시, 면허 없음
    jdbc.update(
        "INSERT INTO company (id, name, business_no, region, industry)"
            + " VALUES (10, '가나다건설', '1234567890', '부산광역시', '소프트웨어 개발')");
    insertMember(1, 10, "kim@a.com", "OWNER", "ACTIVE");
    insertMember(3, 10, "gone@a.com", "OWNER", "INACTIVE");
    insertMember(4, 10, "park@a.com", "MEMBER", "ACTIVE");
    // 기본: BID_LIMIT SUCCESS 구간 12/07 00:00 ~ 12/07 12:00
    jdbc.update(
        "INSERT INTO collect_log (job_type, range_start, range_end, status, started_at)"
            + " VALUES ('BID_LIMIT', '2026-12-07 00:00:00', '2026-12-07 12:00:00', 'SUCCESS',"
            + " '2026-12-07 12:00:00')");
    // 기본: 공고 X 000 (등록 12/07 09:00)
    insertNotice(NO, "000", "ACTIVE", "2026-12-07 09:00:00");
  }

  @AfterEach
  void tearDown() {
    clean();
  }

  private void clean() {
    jdbc.update("DELETE FROM bid_region_limit");
    jdbc.update("DELETE FROM bid_license_limit");
    jdbc.update("DELETE FROM collect_log");
    jdbc.update("DELETE FROM bid_notice");
    jdbc.update("DELETE FROM bid");
    jdbc.update("DELETE FROM company_license");
    jdbc.update("DELETE FROM refresh_token");
    jdbc.update("DELETE FROM member");
    jdbc.update("DELETE FROM company");
  }

  private void insertMember(long id, long companyId, String email, String role, String status) {
    jdbc.update(
        "INSERT INTO member (id, company_id, email, password_hash, name, role, status)"
            + " VALUES (?, ?, ?, ?, ?, ?, ?)",
        id,
        companyId,
        email,
        passwordEncoder.encode("abcd1234"),
        "이름" + id,
        role,
        status);
  }

  private void insertNotice(String bidNo, String ord, String status, String registeredAt) {
    jdbc.update(
        "INSERT INTO bid (bid_no) SELECT ? WHERE NOT EXISTS (SELECT 1 FROM bid WHERE bid_no = ?)",
        bidNo,
        bidNo);
    jdbc.update(
        "INSERT INTO bid_notice (bid_no, bid_ord, status, notice_kind, title, registered_at,"
            + " raw_json, collected_at) VALUES (?, ?, ?, '일반공고', '제목', ?, '{}',"
            + " '2026-12-07 10:00:00')",
        bidNo,
        ord,
        status,
        registeredAt);
  }

  private void region(String bidNo, String ord, int limitNo, String name) {
    jdbc.update(
        "INSERT INTO bid_region_limit (bid_no, bid_ord, limit_no, region_name, collected_at)"
            + " VALUES (?, ?, ?, ?, '2026-12-07 10:00:00')",
        bidNo,
        ord,
        limitNo,
        name);
  }

  private void license(String bidNo, String ord, int groupNo, int limitNo, String code, String n) {
    jdbc.update(
        "INSERT INTO bid_license_limit (bid_no, bid_ord, group_no, limit_no, license_code,"
            + " license_name, collected_at) VALUES (?, ?, ?, ?, ?, ?, '2026-12-07 10:00:00')",
        bidNo,
        ord,
        groupNo,
        limitNo,
        code,
        n);
  }

  private String token(long memberId, String role) {
    return accessTokenProvider.issue(memberId, 10, role).token();
  }

  private ResultActions call(String url, String token) throws Exception {
    return mockMvc.perform(get(url).header("Authorization", "Bearer " + token));
  }

  private void 일번_상황을_준비한다() {
    region(NO, "000", 1, "부산광역시");
    license(NO, "000", 1, 1, "1468", "소프트웨어사업자");
  }

  private void 일번_판정을_확인한다(ResultActions r) throws Exception {
    r.andExpect(status().isOk())
        .andExpect(jsonPath("$.success").value(true))
        .andExpect(jsonPath("$.data.bidNoticeNo").value(NO))
        .andExpect(jsonPath("$.data.bidNoticeOrd").value("000"))
        .andExpect(jsonPath("$.data.canceled").value(false))
        .andExpect(jsonPath("$.data.status").value("UNKNOWN"))
        .andExpect(jsonPath("$.data.region.status").value("MET"))
        .andExpect(jsonPath("$.data.region.limits[0]").value("부산광역시"))
        .andExpect(jsonPath("$.data.region.limits", hasSize(1)))
        .andExpect(jsonPath("$.data.region.reasons", hasSize(0)))
        .andExpect(jsonPath("$.data.license.status").value("UNKNOWN"))
        .andExpect(jsonPath("$.data.license.groups", hasSize(1)))
        .andExpect(jsonPath("$.data.license.groups[0].groupNo").value(1))
        .andExpect(jsonPath("$.data.license.groups[0].licenses", hasSize(1)))
        .andExpect(jsonPath("$.data.license.groups[0].licenses[0].code").value("1468"))
        .andExpect(jsonPath("$.data.license.groups[0].licenses[0].name").value("소프트웨어사업자"))
        .andExpect(jsonPath("$.data.license.reasons", hasSize(1)))
        .andExpect(jsonPath("$.data.license.reasons[0].code").value("COMPANY_LICENSE_EMPTY"));
  }

  // 1
  @Test
  void 지역은_충족이고_면허는_회사_면허가_비어_확인_필요면_종합_확인_필요로_모든_키가_나온다() throws Exception {
    // Given 지역 부산광역시, 면허 묶음 1 1468, 회사 면허 없음
    일번_상황을_준비한다();

    // When
    ResultActions result = call(URL, token(1, "OWNER"));

    // Then
    일번_판정을_확인한다(result);
    result
        .andExpect(jsonPath("$.data.collectedAt").value("2026-12-07T12:00:00+09:00"))
        .andExpect(jsonPath("$.data.license.reasons[0]").value(hasKey("groupNo")))
        .andExpect(jsonPath("$.data.license.reasons[0].groupNo").value(nullValue()))
        .andExpect(jsonPath("$.data.license.reasons[0]").value(hasKey("required")))
        .andExpect(jsonPath("$.data.license.reasons[0].required").value(nullValue()))
        .andExpect(jsonPath("$.data.license.reasons[0]").value(hasKey("missing")))
        .andExpect(jsonPath("$.data.license.reasons[0].missing").value(nullValue()))
        .andExpect(jsonPath("$.data.license.reasons[0]").value(hasKey("limits")))
        .andExpect(jsonPath("$.data.license.reasons[0].limits").value(nullValue()))
        .andExpect(jsonPath("$.data.license.reasons[0]").value(hasKey("companyRegion")))
        .andExpect(jsonPath("$.data.license.reasons[0].companyRegion").value(nullValue()));
  }

  // 2
  @Test
  void 지역이_미충족이고_면허가_확인_필요면_종합은_미충족이다() throws Exception {
    // Given 지역 서울특별시 제한, 면허 1468 (회사는 부산, 면허 없음)
    region(NO, "000", 1, "서울특별시");
    license(NO, "000", 1, 1, "1468", "소프트웨어사업자");

    // When
    ResultActions result = call(URL, token(1, "OWNER"));

    // Then
    result
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.data.status").value("NOT_MET"))
        .andExpect(jsonPath("$.data.region.status").value("NOT_MET"))
        .andExpect(jsonPath("$.data.license.status").value("UNKNOWN"));
  }

  // 3
  @Test
  void 제한_행이_없고_등록_시각이_구간_안이면_회사_지역_면허가_비어도_모두_충족이다() throws Exception {
    // Given 제한 행 없음, 회사 지역 비어 있음, 면허 없음
    jdbc.update("UPDATE company SET region = NULL WHERE id = 10");

    // When
    ResultActions result = call(URL, token(1, "OWNER"));

    // Then
    result
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.data.status").value("MET"))
        .andExpect(jsonPath("$.data.region.status").value("MET"))
        .andExpect(jsonPath("$.data.region.limits", hasSize(0)))
        .andExpect(jsonPath("$.data.region.reasons", hasSize(0)))
        .andExpect(jsonPath("$.data.license.status").value("MET"))
        .andExpect(jsonPath("$.data.license.groups", hasSize(0)))
        .andExpect(jsonPath("$.data.license.reasons", hasSize(0)));
  }

  // 4
  @Test
  void 제한_행이_없고_등록_시각이_구간_밖이면_지역_면허_모두_확인_필요_LIMIT_NOT_COLLECTED다() throws Exception {
    // Given 등록 시각이 BID_LIMIT 성공 구간(12/07 12:00 끝) 밖
    jdbc.update("UPDATE bid_notice SET registered_at = '2026-12-07 13:00:00'");

    // When
    ResultActions result = call(URL, token(1, "OWNER"));

    // Then
    result
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.data.status").value("UNKNOWN"))
        .andExpect(jsonPath("$.data.region.status").value("UNKNOWN"))
        .andExpect(jsonPath("$.data.region.reasons", hasSize(1)))
        .andExpect(jsonPath("$.data.region.reasons[0].code").value("LIMIT_NOT_COLLECTED"))
        .andExpect(jsonPath("$.data.license.status").value("UNKNOWN"))
        .andExpect(jsonPath("$.data.license.reasons", hasSize(1)))
        .andExpect(jsonPath("$.data.license.reasons[0].code").value("LIMIT_NOT_COLLECTED"));
  }

  // 5
  @Test
  void 최신_차수의_제한으로_판정하고_이전_차수의_제한은_섞이지_않는다() throws Exception {
    // Given 000에는 서울특별시 제한, 최신 001은 제한 행 없음 (등록 시각 구간 안)
    region(NO, "000", 1, "서울특별시");
    insertNotice(NO, "001", "ACTIVE", "2026-12-07 09:00:00");

    // When
    ResultActions result = call(URL, token(1, "OWNER"));

    // Then
    result
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.data.bidNoticeOrd").value("001"))
        .andExpect(jsonPath("$.data.region.status").value("MET"))
        .andExpect(jsonPath("$.data.region.limits", hasSize(0)));
  }

  // 6
  @Test
  void 최신_차수가_취소면_canceled_true로_200이고_판정은_그대로_계산한다() throws Exception {
    // Given 최신 차수 001 CANCELED, 지역 부산광역시 제한
    insertNotice(NO, "001", "CANCELED", "2026-12-07 09:00:00");
    region(NO, "001", 1, "부산광역시");

    // When
    ResultActions result = call(URL, token(1, "OWNER"));

    // Then
    result
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.data.canceled").value(true))
        .andExpect(jsonPath("$.data.bidNoticeOrd").value("001"))
        .andExpect(jsonPath("$.data.region.status").value("MET"))
        .andExpect(jsonPath("$.data.region.limits[0]").value("부산광역시"));
  }

  // 7-1
  @Test
  void 공고번호가_공백만이면_400_INVALID_INPUT이다() throws Exception {
    // When / Then
    mockMvc
        .perform(
            get(URI.create("/api/bids/%20/qualification"))
                .header("Authorization", "Bearer " + token(1, "OWNER")))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.success").value(false))
        .andExpect(jsonPath("$.error.code").value("INVALID_INPUT"));
  }

  // 7-2
  @Test
  void 공고번호가_21자면_400_INVALID_INPUT이다() throws Exception {
    // When / Then
    call("/api/bids/" + "A".repeat(21) + "/qualification", token(1, "OWNER"))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.error.code").value("INVALID_INPUT"));
  }

  // 7-3
  @Test
  void 없는_공고번호면_404_BID_NOT_FOUND다() throws Exception {
    // When / Then
    call("/api/bids/NOSUCH0000001/qualification", token(1, "OWNER"))
        .andExpect(status().isNotFound())
        .andExpect(jsonPath("$.error.code").value("BID_NOT_FOUND"));
  }

  // 8-1 (회귀 보호: 보안 설정이 이미 막는다)
  @Test
  void 토큰이_없으면_401_UNAUTHORIZED다() throws Exception {
    // When / Then
    mockMvc
        .perform(get(URL))
        .andExpect(status().isUnauthorized())
        .andExpect(jsonPath("$.success").value(false))
        .andExpect(jsonPath("$.error.code").value("UNAUTHORIZED"));
  }

  // 8-2
  @Test
  void 탈퇴_회원의_토큰이면_401_UNAUTHORIZED다() throws Exception {
    // When / Then
    call(URL, token(3, "OWNER"))
        .andExpect(status().isUnauthorized())
        .andExpect(jsonPath("$.success").value(false))
        .andExpect(jsonPath("$.error.code").value("UNAUTHORIZED"));
  }

  // 9
  @Test
  void 같은_회사_구성원이_부르면_대표와_같은_판정을_받는다() throws Exception {
    // Given 1번 상황, 구성원(대표 아님) 로그인
    일번_상황을_준비한다();

    // When
    ResultActions result = call(URL, token(4, "MEMBER"));

    // Then
    일번_판정을_확인한다(result);
  }

  // 10
  @Test
  void 제한_수집_성공_기록이_없으면_collectedAt은_null이고_판정은_그대로다() throws Exception {
    // Given 1번 제한 행은 그대로, BID_LIMIT SUCCESS 행 없음
    일번_상황을_준비한다();
    jdbc.update("DELETE FROM collect_log");

    // When
    ResultActions result = call(URL, token(1, "OWNER"));

    // Then
    일번_판정을_확인한다(result);
    result
        .andExpect(jsonPath("$.data").value(hasKey("collectedAt")))
        .andExpect(jsonPath("$.data.collectedAt").value(nullValue()));
  }
}
