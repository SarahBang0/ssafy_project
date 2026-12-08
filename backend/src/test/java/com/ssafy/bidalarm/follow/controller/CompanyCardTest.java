package com.ssafy.bidalarm.follow.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.ssafy.bidalarm.global.auth.AccessTokenProvider;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

/** FR-FOLLOW-01.9 회사 카드 GET /api/companies/{companyId}. H2 + 고정 시계(KST 2026-12-08 12:00). */
@SpringBootTest
@AutoConfigureMockMvc
class CompanyCardTest {

  private static final ZoneId KST = ZoneId.of("Asia/Seoul");
  private static final long ME = 10; // 보는 사람의 회사
  private static final long TARGET = 20; // 카드의 회사
  private static final long BARE = 25; // 값이 모두 비어 있는 회사
  private static final long DORMANT = 30; // 회원이 모두 탈퇴한 회사

  @TestConfiguration
  static class TestBeans {
    @Bean
    @Primary
    Clock fixedClock() {
      return Clock.fixed(Instant.parse("2026-12-08T03:00:00Z"), KST);
    }
  }

  @Autowired MockMvc mockMvc;
  @Autowired ObjectMapper objectMapper;
  @Autowired JdbcTemplate jdbc;
  @Autowired AccessTokenProvider accessTokenProvider;

  @Value("${auth.jwt.secret}")
  String secret;

  @BeforeEach
  void setUp() {
    clean();
    jdbc.update("INSERT INTO company (id, name) VALUES (10, '가나다건설')");
    jdbc.update(
        "INSERT INTO company (id, name, business_no, region, industry, scale, direct_production,"
            + " direct_production_items, created_at)"
            + " VALUES (20, '라마바설비', '9876543210', '부산광역시', '설비 공사', 'SME', TRUE,"
            + " '배관', '2026-11-03 10:00:00')");
    jdbc.update("INSERT INTO company (id, name) VALUES (25, '빈값전기')");
    jdbc.update("INSERT INTO company (id, name) VALUES (30, '사아자전기')");
    insertMember(1, ME, "me@member.test", "홍길동", "OWNER", "ACTIVE");
    insertMember(3, TARGET, "third@member.test", "최셋째", "OWNER", "ACTIVE");
    insertMember(4, ME, "gone@member.test", "김탈퇴", "MEMBER", "INACTIVE");
    insertMember(5, DORMANT, "dormant@member.test", "정휴면", "OWNER", "INACTIVE");
    insertMember(6, BARE, "bare@member.test", "한빈값", "OWNER", "ACTIVE");
    insertMember(7, ME, "peer@member.test", "박동료", "MEMBER", "ACTIVE");
  }

  @AfterEach
  void tearDown() {
    clean();
  }

  private void clean() {
    jdbc.update("DELETE FROM follow");
    jdbc.update("DELETE FROM company_license");
    jdbc.update("DELETE FROM refresh_token");
    jdbc.update("DELETE FROM member");
    jdbc.update("DELETE FROM company");
  }

  private void insertMember(
      long id, long companyId, String email, String name, String role, String status) {
    jdbc.update(
        "INSERT INTO member (id, company_id, email, password_hash, name, role, status)"
            + " VALUES (?, ?, ?, 'x', ?, ?, ?)",
        id,
        companyId,
        email,
        name,
        role,
        status);
  }

  private void insertCompany(long id, String name) {
    jdbc.update("INSERT INTO company (id, name) VALUES (?, ?)", id, name);
  }

  private void insertFollow(long memberId, long companyId) {
    jdbc.update(
        "INSERT INTO follow (member_id, company_id, created_at) VALUES (?, ?, '2026-12-01 09:00:00')",
        memberId,
        companyId);
  }

  private void insertLicense(long companyId, String code, String name) {
    jdbc.update(
        "INSERT INTO company_license (company_id, license_code, license_name) VALUES (?, ?, ?)",
        companyId,
        code,
        name);
  }

  private String access(long memberId, long companyId) {
    return accessTokenProvider.issue(memberId, companyId, "OWNER").token();
  }

  private ResultActions card(String companyId, String accessToken) throws Exception {
    var request = get("/api/companies/" + companyId);
    if (accessToken != null) {
      request.header("Authorization", "Bearer " + accessToken);
    }
    return mockMvc.perform(request);
  }

  private ResultActions card(long companyId, String accessToken) throws Exception {
    return card(String.valueOf(companyId), accessToken);
  }

  private JsonNode data(ResultActions result) throws Exception {
    return objectMapper
        .readTree(result.andReturn().getResponse().getContentAsString())
        .path("data");
  }

  // 1
  @Test
  void 값이_모두_있는_회사의_카드는_200이고_키_11개와_원값이_온다() throws Exception {
    // Given 면허 둘 (license_code가 큰 것을 먼저 넣음)
    insertLicense(TARGET, "9999", "철강구조물공사업");
    insertLicense(TARGET, "1111", "기계설비공사업");

    // When 비로그인
    ResultActions result = card(TARGET, null);

    // Then
    result.andExpect(status().isOk()).andExpect(jsonPath("$.success").value(true));
    JsonNode data = data(result);
    List<String> keys = new ArrayList<>();
    data.fieldNames().forEachRemaining(keys::add);
    assertThat(keys)
        .containsExactlyInAnyOrder(
            "companyId",
            "companyName",
            "industry",
            "regionName",
            "scale",
            "directProduction",
            "licenses",
            "joinedAt",
            "followerCount",
            "followingCount",
            "following");
    assertThat(data.path("companyId").asLong()).isEqualTo(TARGET);
    assertThat(data.path("companyName").asText()).isEqualTo("라마바설비");
    assertThat(data.path("industry").asText()).isEqualTo("설비 공사");
    assertThat(data.path("regionName").asText()).isEqualTo("부산광역시");
    assertThat(data.path("scale").asText()).isEqualTo("SME");
    assertThat(data.path("directProduction").isBoolean()).isTrue();
    assertThat(data.path("directProduction").asBoolean()).isTrue();
    assertThat(data.path("licenses").size()).isEqualTo(2);
    // company_license.id 오름차순 = 넣은 순서
    assertThat(data.path("licenses").get(0).asText()).isEqualTo("철강구조물공사업");
    assertThat(data.path("licenses").get(1).asText()).isEqualTo("기계설비공사업");
    assertThat(data.path("joinedAt").asText()).isEqualTo("2026-11-03T10:00:00+09:00");
    assertThat(data.has("businessNo")).isFalse();
    assertThat(data.has("name")).isFalse();
    assertThat(data.has("email")).isFalse();
    assertThat(data.has("memberId")).isFalse();
  }

  // 2
  @Test
  void 업종_지역_규모_직접생산이_비어_있어도_키는_있고_null이며_licenses는_빈_배열이다() throws Exception {
    // When
    ResultActions result = card(BARE, null);

    // Then
    result.andExpect(status().isOk());
    JsonNode data = data(result);
    for (String key : new String[] {"industry", "regionName", "scale", "directProduction"}) {
      assertThat(data.has(key)).as(key + " 키 있음").isTrue();
      assertThat(data.path(key).isNull()).as(key + " null").isTrue();
    }
    assertThat(data.path("licenses").isArray()).isTrue();
    assertThat(data.path("licenses")).isEmpty();
  }

  // 3
  @Test
  void 팔로워_수와_팔로잉_수는_회사_단위로_센다() throws Exception {
    // Given 회사 10(동료 1·7)과 회사 30이 아닌 회사 40이 회사 20을 팔로우: 회사 둘
    insertCompany(40, "자차카토목");
    insertMember(8, 40, "c@member.test", "윤씨", "OWNER", "ACTIVE");
    insertFollow(1, TARGET);
    insertFollow(7, TARGET);
    insertFollow(8, TARGET);
    // 회사 20의 회원이 D·E를 팔로우
    insertCompany(50, "D회사");
    insertCompany(60, "E회사");
    insertFollow(3, 50);
    insertFollow(3, 60);

    // When
    ResultActions result = card(TARGET, null);

    // Then
    result.andExpect(status().isOk());
    JsonNode data = data(result);
    assertThat(data.path("followerCount").asInt()).isEqualTo(2);
    assertThat(data.path("followingCount").asInt()).isEqualTo(2);
  }

  // 4-1
  @Test
  void 내가_팔로우_중인_회사의_카드는_following_true다() throws Exception {
    // Given
    insertFollow(1, TARGET);

    // When
    ResultActions result = card(TARGET, access(1, ME));

    // Then
    result.andExpect(status().isOk());
    assertThat(data(result).path("following").asBoolean(false)).isTrue();
  }

  // 4-2
  @Test
  void 동료만_팔로우_중이면_following_false다() throws Exception {
    // Given 같은 회사 동료(7)만 팔로우
    insertFollow(7, TARGET);

    // When
    ResultActions result = card(TARGET, access(1, ME));

    // Then
    result.andExpect(status().isOk());
    JsonNode data = data(result);
    assertThat(data.path("following").isBoolean()).isTrue();
    assertThat(data.path("following").asBoolean(true)).isFalse();
    assertThat(data.path("followerCount").asInt()).isEqualTo(1);
  }

  // 5
  @Test
  void 비로그인이나_탈퇴한_회원의_남은_Access로_봐도_200이고_following_false다() throws Exception {
    // Given 탈퇴한 회원(4)이 팔로우한 행이 있어도
    insertFollow(4, TARGET);

    // When / Then
    for (String token : new String[] {null, access(4, ME)}) {
      ResultActions result = card(TARGET, token);
      result.andExpect(status().isOk());
      JsonNode data = data(result);
      assertThat(data.path("following").isBoolean()).isTrue();
      assertThat(data.path("following").asBoolean(true)).isFalse();
    }
  }

  // 6
  @Test
  void 내_회사_카드는_200이고_following_false다() throws Exception {
    // When
    ResultActions result = card(ME, access(1, ME));

    // Then
    result.andExpect(status().isOk());
    JsonNode data = data(result);
    assertThat(data.path("companyId").asLong()).isEqualTo(ME);
    assertThat(data.path("following").isBoolean()).isTrue();
    assertThat(data.path("following").asBoolean(true)).isFalse();
  }

  // 7
  @Test
  void 없는_회사_번호나_회원이_모두_탈퇴한_회사는_404_COMPANY_NOT_FOUND다() throws Exception {
    // When / Then
    for (String id :
        new String[] {"9999", "0", "-1", "9223372036854775807", String.valueOf(DORMANT)}) {
      card(id, null)
          .andExpect(status().isNotFound())
          .andExpect(jsonPath("$.success").value(false))
          .andExpect(jsonPath("$.error.code").value("COMPANY_NOT_FOUND"));
    }
  }

  // 8
  @Test
  void 번호가_숫자가_아니거나_Long을_넘으면_400_INVALID_INPUT이다() throws Exception {
    // When / Then
    for (String id : new String[] {"abc", "99999999999999999999"}) {
      card(id, null)
          .andExpect(status().isBadRequest())
          .andExpect(jsonPath("$.error.code").value("INVALID_INPUT"));
    }
  }

  // 9
  @Test
  void 만료된_Access로_카드를_보면_401이다() throws Exception {
    // Given 어제 발급해 이미 만료된 Access
    Clock past = Clock.fixed(Instant.parse("2026-12-07T00:30:00Z"), KST);
    String expired = new AccessTokenProvider(secret, past).issue(1L, ME, "OWNER").token();

    // When / Then
    card(TARGET, expired)
        .andExpect(status().isUnauthorized())
        .andExpect(jsonPath("$.error.code").value("UNAUTHORIZED"));
  }

  // 10 (회귀 보호)
  @Test
  void 회사_프로필_주소_me는_카드가_아니라_프로필로_가고_비로그인은_401이다() throws Exception {
    // When 로그인
    ResultActions result =
        mockMvc.perform(
            get("/api/companies/me").header("Authorization", "Bearer " + access(1, ME)));

    // Then 프로필 모양 (사업자번호 칸이 있는 USER-03 응답)
    result.andExpect(status().isOk());
    JsonNode data = data(result);
    assertThat(data.path("id").asLong()).isEqualTo(ME);
    assertThat(data.has("businessNo")).isTrue();
    assertThat(data.has("companyId")).isFalse();

    // 비로그인
    mockMvc.perform(get("/api/companies/me")).andExpect(status().isUnauthorized());
  }
}
