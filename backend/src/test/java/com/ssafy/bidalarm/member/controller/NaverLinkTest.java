package com.ssafy.bidalarm.member.controller;

import static com.ssafy.bidalarm.member.controller.GoogleSignupFixtures.T1200;
import static com.ssafy.bidalarm.member.controller.GoogleSignupFixtures.counts;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.BDDMockito.given;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.cookie;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.ssafy.bidalarm.global.auth.GoogleTicketProvider;
import com.ssafy.bidalarm.global.auth.NaverTicketProvider;
import com.ssafy.bidalarm.global.auth.NaverTicketProvider.Purpose;
import com.ssafy.bidalarm.member.client.GoogleAccount;
import com.ssafy.bidalarm.member.client.GoogleClient;
import com.ssafy.bidalarm.member.client.NaverAccount;
import com.ssafy.bidalarm.member.client.NaverClient;
import com.ssafy.bidalarm.member.controller.GoogleSignupFixtures.MutableClock;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Date;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

/** FR-USER-10.14 이미 가입한 회원에 네이버 잇기 API (케이스 1~10). H2 + 움직이는 KST 시계 + 가짜 Client. */
@SpringBootTest
@AutoConfigureMockMvc
class NaverLinkTest {

  private static final String PASSWORD = "Passw0rd!";
  private static final String SUB = "naver-id-1";
  private static final String EMAIL = "newbie@naver.com";
  private static final String TEST_SECRET =
      "test-only-fake-jwt-secret-key-not-for-production-0123456789";
  private static final String LINK_URL = "/api/auth/naver/link";

  @TestConfiguration
  static class TestBeans {
    @Bean
    @Primary
    MutableClock mutableClock() {
      return new MutableClock();
    }
  }

  @MockitoBean GoogleClient googleClient;
  @MockitoBean NaverClient naverClient;

  @Autowired MockMvc mockMvc;
  @Autowired ObjectMapper objectMapper;
  @Autowired JdbcTemplate jdbc;
  @Autowired MutableClock clock;
  @Autowired NaverTicketProvider ticketProvider;
  @Autowired GoogleTicketProvider googleTicketProvider;
  @Autowired PasswordEncoder encoder;

  @BeforeEach
  void setUp() {
    GoogleSignupFixtures.clean(jdbc);
    clock.set(T1200);
    jdbc.update("INSERT INTO company (id, name) VALUES (10, '가나다건설')");
  }

  @AfterEach
  void tearDown() {
    GoogleSignupFixtures.clean(jdbc);
  }

  // ---------- 도우미 ----------

  private String linkTicket() {
    return ticketProvider.issue(Purpose.LINK, SUB, EMAIL);
  }

  private void insertMember(long id, String email, String hash, String status, String withdrawnOn) {
    jdbc.update(
        "INSERT INTO member (id, company_id, email, password_hash, name, role, status, withdrawn_on)"
            + " VALUES (?, 10, ?, ?, '홍길동', 'OWNER', ?, ?)",
        id,
        email,
        hash,
        status,
        withdrawnOn);
  }

  private void insertActiveMember() {
    insertMember(1, EMAIL, encoder.encode(PASSWORD), "ACTIVE", null);
  }

  private void insertOauth(long memberId, String provider, String sub) {
    jdbc.update(
        "INSERT INTO member_oauth (member_id, provider, provider_user_id) VALUES (?, ?, ?)",
        memberId,
        provider,
        sub);
  }

  private ResultActions link(String ticket, String password) throws Exception {
    Map<String, Object> body = new HashMap<>();
    body.put("ticket", ticket);
    body.put("password", password);
    return mockMvc.perform(
        post(LINK_URL)
            .contentType(MediaType.APPLICATION_JSON)
            .content(objectMapper.writeValueAsString(body)));
  }

  private JsonNode json(ResultActions result) throws Exception {
    return objectMapper.readTree(result.andReturn().getResponse().getContentAsString());
  }

  private static List<String> keys(JsonNode node) {
    List<String> keys = new ArrayList<>();
    node.fieldNames().forEachRemaining(keys::add);
    return keys;
  }

  private void assertNothingLinked(ResultActions result, Map<String, Integer> before)
      throws Exception {
    result.andExpect(header().doesNotExist("Set-Cookie"));
    assertThat(counts(jdbc)).isEqualTo(before);
  }

  // ---------- 1 ----------

  // 1
  @Test
  void 맞는_비밀번호로_잇으면_200이고_data는_accessToken_member뿐이며_member에_status가_없다() throws Exception {
    // Given
    insertActiveMember();

    // When
    ResultActions result = link(linkTicket(), PASSWORD);

    // Then
    result.andExpect(status().isOk()).andExpect(jsonPath("$.success").value(true));
    JsonNode data = json(result).get("data");
    assertThat(keys(data)).containsExactlyInAnyOrder("accessToken", "member");
    assertThat(keys(data.get("member")))
        .containsExactlyInAnyOrder(
            "id", "name", "email", "role", "companyId", "companyName", "admin");
  }

  // 1
  @Test
  void 잇으면_Refresh_쿠키가_로그인과_같은_모양으로_내려온다() throws Exception {
    // Given
    insertActiveMember();

    // When
    ResultActions result = link(linkTicket(), PASSWORD);

    // Then
    result
        .andExpect(status().isOk())
        .andExpect(cookie().exists("refresh_token"))
        .andExpect(cookie().httpOnly("refresh_token", true))
        .andExpect(cookie().path("refresh_token", "/api/auth"))
        .andExpect(cookie().maxAge("refresh_token", 1209600));
  }

  // 1
  @Test
  void 잇으면_member_oauth에_NAVER와_id가_그_회원으로_한_행_생긴다() throws Exception {
    // Given
    insertActiveMember();

    // When
    link(linkTicket(), PASSWORD).andExpect(status().isOk());

    // Then
    Map<String, Object> oauth =
        jdbc.queryForMap("SELECT member_id, provider, provider_user_id FROM member_oauth");
    assertThat(((Number) oauth.get("member_id")).longValue()).isEqualTo(1L);
    assertThat(oauth.get("provider")).isEqualTo("NAVER");
    assertThat(oauth.get("provider_user_id")).isEqualTo(SUB);
  }

  // 1
  @Test
  void 잇기_전후로_회원_id_회사_비밀번호_해시는_그대로다() throws Exception {
    // Given
    insertActiveMember();
    String hashBefore = jdbc.queryForObject("SELECT password_hash FROM member", String.class);

    // When
    link(linkTicket(), PASSWORD).andExpect(status().isOk());

    // Then
    Map<String, Object> member =
        jdbc.queryForMap("SELECT id, company_id, password_hash FROM member");
    assertThat(((Number) member.get("id")).longValue()).isEqualTo(1L);
    assertThat(((Number) member.get("company_id")).longValue()).isEqualTo(10L);
    assertThat(member.get("password_hash")).isEqualTo(hashBefore);
    assertThat(counts(jdbc))
        .containsEntry("company", 1)
        .containsEntry("member", 1)
        .containsEntry("member_oauth", 1)
        .containsEntry("refresh_token", 1);
  }

  // ---------- 2 ----------

  // 2
  @Test
  void 이은_뒤에도_비밀번호_로그인이_200이다() throws Exception {
    // Given
    insertActiveMember();
    link(linkTicket(), PASSWORD).andExpect(status().isOk());

    // When
    ResultActions result =
        mockMvc.perform(
            post("/api/auth/login")
                .contentType(MediaType.APPLICATION_JSON)
                .content(
                    objectMapper.writeValueAsString(Map.of("email", EMAIL, "password", PASSWORD))));

    // Then
    result.andExpect(status().isOk());
  }

  // 2
  @Test
  void 이은_네이버_계정으로_네이버_로그인을_하면_LOGGED_IN이다() throws Exception {
    // Given
    insertActiveMember();
    link(linkTicket(), PASSWORD).andExpect(status().isOk());
    given(naverClient.verify("code-1", "state-1")).willReturn(new NaverAccount(SUB, EMAIL, "네이버"));

    // When
    ResultActions result =
        mockMvc.perform(
            post("/api/auth/naver")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"code\":\"code-1\",\"state\":\"state-1\"}"));

    // Then
    result
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.data.status").value("LOGGED_IN"))
        .andExpect(jsonPath("$.data.member.id").value(1));
  }

  // 3
  @Test
  void 구글이_이어진_회원에_네이버를_이으면_행이_둘이고_세_방법_모두_로그인된다() throws Exception {
    // Given
    insertActiveMember();
    insertOauth(1, "GOOGLE", "google-sub-1");

    // When
    link(linkTicket(), PASSWORD).andExpect(status().isOk());

    // Then
    List<String> providers =
        jdbc.queryForList("SELECT provider FROM member_oauth WHERE member_id = 1", String.class);
    assertThat(providers).containsExactlyInAnyOrder("GOOGLE", "NAVER");
    given(googleClient.verify("g-code", "g-nonce"))
        .willReturn(new GoogleAccount("google-sub-1", EMAIL, "구글이름"));
    mockMvc
        .perform(
            post("/api/auth/google")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"code\":\"g-code\",\"nonce\":\"g-nonce\"}"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.data.status").value("LOGGED_IN"));
    given(naverClient.verify("n-code", "n-state")).willReturn(new NaverAccount(SUB, EMAIL, "네이버"));
    mockMvc
        .perform(
            post("/api/auth/naver")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"code\":\"n-code\",\"state\":\"n-state\"}"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.data.status").value("LOGGED_IN"));
    mockMvc
        .perform(
            post("/api/auth/login")
                .contentType(MediaType.APPLICATION_JSON)
                .content(
                    objectMapper.writeValueAsString(Map.of("email", EMAIL, "password", PASSWORD))))
        .andExpect(status().isOk());
  }

  // ---------- 3 ----------

  // 3
  @Test
  void 틀린_비밀번호면_401_INVALID_CREDENTIALS이고_행과_쿠키가_없다() throws Exception {
    // Given
    insertActiveMember();
    Map<String, Integer> before = counts(jdbc);

    // When
    ResultActions result = link(linkTicket(), "Wrong-pass1");

    // Then
    result
        .andExpect(status().isUnauthorized())
        .andExpect(jsonPath("$.error.code").value("INVALID_CREDENTIALS"));
    assertNothingLinked(result, before);
  }

  // 3
  @Test
  void 틀린_비밀번호로_401을_받아도_같은_확인표로_맞는_비밀번호를_보내면_200이다() throws Exception {
    // Given
    insertActiveMember();
    String ticket = linkTicket();
    link(ticket, "Wrong-pass1").andExpect(status().isUnauthorized());

    // When
    ResultActions retry = link(ticket, PASSWORD);

    // Then
    retry.andExpect(status().isOk());
  }

  // ---------- 4 ----------

  // 4
  @ParameterizedTest(name = "비밀번호 [{0}]")
  @ValueSource(strings = {"null", "빈_문자열", "공백뿐"})
  void 비밀번호가_비었으면_400_INVALID_INPUT이고_행과_쿠키가_없다(String kind) throws Exception {
    // Given
    insertActiveMember();
    Map<String, Integer> before = counts(jdbc);
    String password =
        switch (kind) {
          case "null" -> null;
          case "빈_문자열" -> "";
          default -> "   ";
        };

    // When
    ResultActions result = link(linkTicket(), password);

    // Then
    result
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.error.code").value("INVALID_INPUT"));
    assertNothingLinked(result, before);
  }

  // ---------- 5 ----------

  // 5
  @ParameterizedTest(name = "확인표 [{0}]")
  @ValueSource(
      strings = {"null", "빈_문자열", "위조", "만료_10분_00초", "용도_signup", "구글_확인표", "provider_없음"})
  void 못_쓰는_확인표는_400_INVALID_NAVER_TICKET이고_행과_쿠키가_없다(String kind) throws Exception {
    // Given
    insertActiveMember();
    Map<String, Integer> before = counts(jdbc);
    String ticket =
        switch (kind) {
          case "null" -> null;
          case "빈_문자열" -> "";
          case "위조" -> {
            String[] parts = linkTicket().split("\\.");
            yield parts[0] + "." + parts[1] + "." + "A".repeat(parts[2].length());
          }
          case "구글_확인표" ->
              googleTicketProvider.issue(GoogleTicketProvider.Purpose.LINK, SUB, EMAIL);
          case "provider_없음" ->
              Jwts.builder()
                  .claim("purpose", "link")
                  .subject(SUB)
                  .claim("email", EMAIL)
                  .issuedAt(Date.from(T1200))
                  .expiration(Date.from(T1200.plusSeconds(600)))
                  .signWith(Keys.hmacShaKeyFor(TEST_SECRET.getBytes(StandardCharsets.UTF_8)))
                  .compact();
          case "용도_signup" -> ticketProvider.issue(Purpose.SIGNUP, SUB, EMAIL);
          default -> {
            String issued = linkTicket();
            clock.set(Instant.parse("2026-12-03T03:10:00Z"));
            yield issued;
          }
        };

    // When
    ResultActions result = link(ticket, PASSWORD);

    // Then
    result
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.error.code").value("INVALID_NAVER_TICKET"));
    assertNothingLinked(result, before);
  }

  // ---------- 6 ----------

  // 6
  @Test
  void 본문이_없으면_400_INVALID_INPUT이고_행과_쿠키가_없다() throws Exception {
    // Given
    insertActiveMember();
    Map<String, Integer> before = counts(jdbc);

    // When
    ResultActions result = mockMvc.perform(post(LINK_URL));

    // Then
    result
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.error.code").value("INVALID_INPUT"));
    assertNothingLinked(result, before);
  }

  // 6
  @Test
  void JSON이_깨졌으면_400_INVALID_INPUT이고_행과_쿠키가_없다() throws Exception {
    // Given
    insertActiveMember();
    Map<String, Integer> before = counts(jdbc);

    // When
    ResultActions result =
        mockMvc.perform(
            post(LINK_URL).contentType(MediaType.APPLICATION_JSON).content("{\"ticket\": "));

    // Then
    result
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.error.code").value("INVALID_INPUT"));
    assertNothingLinked(result, before);
  }

  // ---------- 7 ----------

  static Stream<Arguments> 이을_수_없는_회원() {
    return Stream.of(Arguments.of("확인표 뒤 탈퇴함"), Arguments.of("회원 없음"), Arguments.of("비밀번호 없는 회원"));
  }

  // 7
  @ParameterizedTest(name = "{0}")
  @MethodSource("이을_수_없는_회원")
  void 이을_수_없는_회원이면_401_INVALID_CREDENTIALS이고_행과_쿠키가_없다(String kind) throws Exception {
    // Given
    switch (kind) {
      case "확인표 뒤 탈퇴함" ->
          insertMember(1, EMAIL, encoder.encode(PASSWORD), "INACTIVE", "2026-12-03");
      case "비밀번호 없는 회원" -> insertMember(1, EMAIL, null, "ACTIVE", null);
      default -> {
        // 회원 없음: 아무것도 넣지 않는다
      }
    }
    Map<String, Integer> before = counts(jdbc);

    // When
    ResultActions result = link(linkTicket(), PASSWORD);

    // Then
    result
        .andExpect(status().isUnauthorized())
        .andExpect(jsonPath("$.error.code").value("INVALID_CREDENTIALS"));
    assertNothingLinked(result, before);
  }

  // ---------- 8 ----------

  // 8
  @Test
  void 그_회원에_다른_네이버_계정이_이어져_있으면_409_NAVER_ACCOUNT_CONFLICT이고_행이_그대로다() throws Exception {
    // Given
    insertActiveMember();
    insertOauth(1, "NAVER", "naver-other-9");
    Map<String, Integer> before = counts(jdbc);

    // When
    ResultActions result = link(linkTicket(), PASSWORD);

    // Then
    result
        .andExpect(status().isConflict())
        .andExpect(jsonPath("$.error.code").value("NAVER_ACCOUNT_CONFLICT"));
    assertNothingLinked(result, before);
  }

  // 8
  @Test
  void 그_네이버_계정이_다른_회원에_이어져_있으면_409_NAVER_ACCOUNT_CONFLICT이고_행이_그대로다() throws Exception {
    // Given
    insertActiveMember();
    insertMember(2, "other@company.com", "hash", "ACTIVE", null);
    insertOauth(2, "NAVER", SUB);
    Map<String, Integer> before = counts(jdbc);

    // When
    ResultActions result = link(linkTicket(), PASSWORD);

    // Then
    result
        .andExpect(status().isConflict())
        .andExpect(jsonPath("$.error.code").value("NAVER_ACCOUNT_CONFLICT"));
    assertNothingLinked(result, before);
  }

  // ---------- 9 ----------

  // 9
  @Test
  void 비밀번호가_비었으면_확인표가_위조여도_400_INVALID_INPUT이_먼저다() throws Exception {
    // Given
    insertActiveMember();

    // When
    ResultActions result = link("not-a-ticket", "");

    // Then
    result
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.error.code").value("INVALID_INPUT"));
  }

  // 9
  @Test
  void 틀린_비밀번호면_이미_이어진_회원이어도_401이_409보다_먼저다() throws Exception {
    // Given
    insertActiveMember();
    insertOauth(1, "NAVER", "naver-other-9");

    // When
    ResultActions result = link(linkTicket(), "Wrong-pass1");

    // Then
    result
        .andExpect(status().isUnauthorized())
        .andExpect(jsonPath("$.error.code").value("INVALID_CREDENTIALS"));
  }
}
