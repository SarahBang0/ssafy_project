package com.ssafy.bidalarm.member.client;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.method;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withStatus;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

import ch.qos.logback.classic.Level;
import ch.qos.logback.classic.Logger;
import ch.qos.logback.classic.spi.ILoggingEvent;
import ch.qos.logback.classic.spi.IThrowableProxy;
import ch.qos.logback.classic.spi.ThrowableProxyUtil;
import ch.qos.logback.core.read.ListAppender;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.ssafy.bidalarm.global.exception.BusinessException;
import com.ssafy.bidalarm.global.exception.ErrorCode;
import com.ssafy.bidalarm.member.service.MemberInputValidator;
import jakarta.validation.Validation;
import java.io.IOException;
import java.net.ConnectException;
import java.net.SocketTimeoutException;
import java.net.URLDecoder;
import java.net.http.HttpTimeoutException;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.Duration;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.util.Base64;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.Consumer;
import java.util.stream.Stream;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.mock.http.client.MockClientHttpRequest;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.test.web.client.ResponseCreator;
import org.springframework.web.client.RestClient;

/** FR-USER-10.1 구글 확인 케이스 1~8·10. 케이스 9(설정)는 GoogleClientConfigTest. HTTP는 가짜다. */
class GoogleClientTest {

  private static final String TOKEN_URL = "https://oauth2.googleapis.com/token";
  private static final String CLIENT_ID = "test-client-id.apps.googleusercontent.com";
  private static final String CLIENT_SECRET = "SECRET-VALUE-xyz";
  private static final String REDIRECT = "http://localhost:5173/auth/google/callback";
  private static final String CODE = "4/0AfJoh+Xn=CODE%1";
  private static final String NONCE = "nonce-abc-123";
  private static final String ACCESS_TOKEN = "ACCESS-TOKEN-qwerty";
  private static final String GOOGLE_EMAIL = "Hong.Gildong@Example.com";
  private static final String NORMALIZED_EMAIL = "hong.gildong@example.com";
  private static final OffsetDateTime NOW = OffsetDateTime.parse("2026-12-03T12:00:00+09:00");
  private static final long NOW_EPOCH = NOW.toEpochSecond();
  private static final ObjectMapper MAPPER = new ObjectMapper();
  private static final MemberInputValidator VALIDATOR =
      new MemberInputValidator(Validation.buildDefaultValidatorFactory().getValidator());

  private RestClient.Builder builder;
  private MockRestServiceServer server;
  private final ListAppender<ILoggingEvent> appender = new ListAppender<>();
  private Logger root;
  private Level rootLevel;

  @BeforeEach
  void setUp() {
    builder = RestClient.builder();
    server = MockRestServiceServer.bindTo(builder).build();
    root = (Logger) LoggerFactory.getLogger(Logger.ROOT_LOGGER_NAME);
    rootLevel = root.getLevel();
    root.setLevel(Level.DEBUG);
    appender.start();
    root.addAppender(appender);
  }

  @AfterEach
  void tearDown() {
    root.detachAppender(appender);
    root.setLevel(rootLevel);
  }

  // ---------- 도우미 ----------

  private GoogleClient client() {
    return client(CLIENT_ID, CLIENT_SECRET);
  }

  private GoogleClient client(String clientId, String clientSecret) {
    GoogleClientProperties props =
        new GoogleClientProperties(
            clientId, clientSecret, REDIRECT, Duration.ofSeconds(5), Duration.ofSeconds(5));
    Clock clock = Clock.fixed(NOW.toInstant(), ZoneId.of("Asia/Seoul"));
    return new GoogleClient(builder, props, VALIDATOR, MAPPER, clock);
  }

  private static Map<String, Object> validClaims() {
    Map<String, Object> claims = new LinkedHashMap<>();
    claims.put("iss", "https://accounts.google.com");
    claims.put("aud", CLIENT_ID);
    claims.put("sub", "110169484474386276334");
    claims.put("email", GOOGLE_EMAIL);
    claims.put("email_verified", true);
    claims.put("name", "홍길동");
    claims.put("nonce", NONCE);
    claims.put("iat", NOW_EPOCH);
    claims.put("exp", NOW_EPOCH + 3600);
    return claims;
  }

  private static String b64(String text) {
    return Base64.getUrlEncoder()
        .withoutPadding()
        .encodeToString(text.getBytes(StandardCharsets.UTF_8));
  }

  private static String idToken(Map<String, Object> claims) {
    try {
      return b64("{\"alg\":\"RS256\",\"typ\":\"JWT\"}")
          + "."
          + b64(MAPPER.writeValueAsString(claims))
          + "."
          + b64("not-checked-signature");
    } catch (IOException e) {
      throw new IllegalStateException(e);
    }
  }

  private static String tokenResponse(String idToken) {
    return "{\"access_token\":\""
        + ACCESS_TOKEN
        + "\",\"expires_in\":3599,\"token_type\":\"Bearer\",\"id_token\":\""
        + idToken
        + "\"}";
  }

  private static ResponseCreator ok(Map<String, Object> claims) {
    return withSuccess(tokenResponse(idToken(claims)), MediaType.APPLICATION_JSON);
  }

  private static ResponseCreator errorBody(HttpStatus status, String error) {
    return withStatus(status)
        .contentType(MediaType.APPLICATION_JSON)
        .body(
            "{\"error\":\""
                + error
                + "\",\"error_description\":\"Unauthorized "
                + NORMALIZED_EMAIL
                + " "
                + CODE
                + "\"}");
  }

  private void respondWith(ResponseCreator creator) {
    server.expect(requestTo(TOKEN_URL)).andRespond(creator);
  }

  private GoogleAccount verifyOk(Map<String, Object> claims) {
    respondWith(ok(claims));
    GoogleAccount account = client().verify(CODE, NONCE);
    server.verify();
    return account;
  }

  private void assertFails(ErrorCode expected, Runnable call) {
    assertThatThrownBy(call::run)
        .isInstanceOfSatisfying(
            BusinessException.class, e -> assertThat(e.getErrorCode()).isEqualTo(expected));
  }

  private void assertClaimsFail(ErrorCode expected, Map<String, Object> claims) {
    respondWith(ok(claims));
    assertFails(expected, () -> client().verify(CODE, NONCE));
    server.verify();
  }

  private static String repeat(String s, int n) {
    return s.repeat(n);
  }

  private static String emailOfLength(int total) {
    String local = repeat("a", 64);
    int domainLen = total - local.length() - 1;
    String email = local + "@" + repeat("b", domainLen - 4) + ".com";
    assertThat(email.codePointCount(0, email.length())).isEqualTo(total);
    return email;
  }

  private static Map<String, String> parseForm(String raw) {
    Map<String, String> form = new LinkedHashMap<>();
    for (String pair : raw.split("&")) {
      String[] kv = pair.split("=", 2);
      form.put(
          URLDecoder.decode(kv[0], StandardCharsets.UTF_8),
          URLDecoder.decode(kv.length > 1 ? kv[1] : "", StandardCharsets.UTF_8));
    }
    return form;
  }

  private String allLogText() {
    StringBuilder text = new StringBuilder();
    for (ILoggingEvent event : appender.list) {
      text.append(event.getFormattedMessage()).append('\n');
      IThrowableProxy proxy = event.getThrowableProxy();
      if (proxy != null) {
        text.append(ThrowableProxyUtil.asString(proxy)).append('\n');
      }
    }
    return text.toString();
  }

  private static String throwableText(Throwable t) {
    StringBuilder text = new StringBuilder();
    for (Throwable c = t; c != null; c = c.getCause()) {
      text.append(c).append('\n').append(c.getMessage()).append('\n');
      for (Throwable s : c.getSuppressed()) {
        text.append(s).append('\n');
      }
    }
    return text.toString();
  }

  private static void assertNoSecrets(String text, String idToken) {
    assertThat(text)
        .doesNotContain(CODE)
        .doesNotContain("CODE%1")
        .doesNotContain(CLIENT_SECRET)
        .doesNotContain("client_secret")
        .doesNotContain("id_token")
        .doesNotContain("access_token")
        .doesNotContain(ACCESS_TOKEN)
        .doesNotContain(idToken)
        .doesNotContain(NORMALIZED_EMAIL)
        .doesNotContain(GOOGLE_EMAIL);
    for (String part : idToken.split("\\.")) {
      assertThat(text).doesNotContain(part);
    }
  }

  // ---------- 1 정상 ----------

  // 1
  @Test
  void 올바른_토큰이면_sub와_소문자_이메일과_이름을_돌려준다() {
    // Given & When
    GoogleAccount account = verifyOk(validClaims());

    // Then
    assertThat(account.sub()).isEqualTo("110169484474386276334");
    assertThat(account.email()).isEqualTo(NORMALIZED_EMAIL);
    assertThat(account.name()).isEqualTo("홍길동");
  }

  // 1
  @Test
  void 구글_토큰_주소에_폼_다섯_값을_한_번_POST하고_code는_인코딩된다() {
    // Given
    AtomicReference<String> body = new AtomicReference<>();
    AtomicReference<MediaType> contentType = new AtomicReference<>();
    server
        .expect(requestTo(TOKEN_URL))
        .andExpect(method(HttpMethod.POST))
        .andExpect(
            request -> {
              body.set(((MockClientHttpRequest) request).getBodyAsString());
              contentType.set(request.getHeaders().getContentType());
            })
        .andRespond(ok(validClaims()));

    // When
    client().verify(CODE, NONCE);

    // Then
    server.verify();
    assertThat(contentType.get().isCompatibleWith(MediaType.APPLICATION_FORM_URLENCODED)).isTrue();
    assertThat(parseForm(body.get()))
        .containsOnlyKeys("grant_type", "code", "client_id", "client_secret", "redirect_uri")
        .containsEntry("grant_type", "authorization_code")
        .containsEntry("code", CODE)
        .containsEntry("client_id", CLIENT_ID)
        .containsEntry("client_secret", CLIENT_SECRET)
        .containsEntry("redirect_uri", REDIRECT);
    assertThat(body.get().split("&")).anyMatch(p -> p.equals("code=4%2F0AfJoh%2BXn%3DCODE%251"));
  }

  // ---------- 2 토큰 검사 ----------

  static Stream<Arguments> brokenClaims() {
    return Stream.of(
        mutation("aud가 다름", c -> c.put("aud", "other-client-id")),
        mutation("aud가 목록", c -> c.put("aud", List.of(CLIENT_ID))),
        mutation("iss가 다름", c -> c.put("iss", "https://evil.example.com")),
        mutation("exp 없음", c -> c.remove("exp")),
        mutation("sub 없음", c -> c.remove("sub")),
        mutation("sub가 빈 글자", c -> c.put("sub", "")),
        mutation("nonce 없음", c -> c.remove("nonce")),
        mutation("nonce 다름", c -> c.put("nonce", "other-nonce")));
  }

  private static Arguments mutation(String name, Consumer<Map<String, Object>> change) {
    return Arguments.of(name, change);
  }

  // 2
  @ParameterizedTest(name = "{0}")
  @MethodSource("brokenClaims")
  void 토큰_검사가_어긋나면_GOOGLE_AUTH_FAILED다(String name, Consumer<Map<String, Object>> change) {
    // Given
    Map<String, Object> claims = validClaims();
    change.accept(claims);

    // When & Then
    assertClaimsFail(ErrorCode.GOOGLE_AUTH_FAILED, claims);
  }

  // 2
  @Test
  void 토큰도_어긋나고_이메일도_확인되지_않았으면_GOOGLE_AUTH_FAILED가_먼저다() {
    // Given
    Map<String, Object> claims = validClaims();
    claims.put("aud", "other-client-id");
    claims.put("email_verified", false);
    claims.remove("email");

    // When & Then
    assertClaimsFail(ErrorCode.GOOGLE_AUTH_FAILED, claims);
  }

  // ---------- 3 exp · iss 경계 ----------

  // 3
  @Test
  void exp가_지금과_같은_초면_만료라_GOOGLE_AUTH_FAILED다() {
    // Given
    Map<String, Object> claims = validClaims();
    claims.put("exp", NOW_EPOCH);

    // When & Then
    assertClaimsFail(ErrorCode.GOOGLE_AUTH_FAILED, claims);
  }

  // 3
  @Test
  void exp가_지금보다_1초_뒤면_성공한다() {
    // Given
    Map<String, Object> claims = validClaims();
    claims.put("exp", NOW_EPOCH + 1);

    // When
    GoogleAccount account = verifyOk(claims);

    // Then
    assertThat(account.sub()).isEqualTo("110169484474386276334");
  }

  // 3
  @ParameterizedTest
  @ValueSource(strings = {"https://accounts.google.com", "accounts.google.com"})
  void iss는_두_가지_모양_모두_성공한다(String iss) {
    // Given
    Map<String, Object> claims = validClaims();
    claims.put("iss", iss);

    // When
    GoogleAccount account = verifyOk(claims);

    // Then
    assertThat(account.email()).isEqualTo(NORMALIZED_EMAIL);
  }

  // ---------- 4 이메일 ----------

  static Stream<Arguments> verifiedValues() {
    return Stream.of(Arguments.of(true), Arguments.of("true"));
  }

  // 4
  @ParameterizedTest
  @MethodSource("verifiedValues")
  void email_verified가_true나_문자열_true면_성공한다(Object verified) {
    // Given
    Map<String, Object> claims = validClaims();
    claims.put("email_verified", verified);

    // When
    GoogleAccount account = verifyOk(claims);

    // Then
    assertThat(account.email()).isEqualTo(NORMALIZED_EMAIL);
  }

  static Stream<Arguments> unverifiedMutations() {
    return Stream.of(
        mutation("email_verified false", c -> c.put("email_verified", false)),
        mutation("email_verified 문자열 false", c -> c.put("email_verified", "false")),
        mutation("email_verified 없음", c -> c.remove("email_verified")),
        mutation("이메일 없음", c -> c.remove("email")),
        mutation("이메일 101자", c -> c.put("email", emailOfLength(101))));
  }

  // 4
  @ParameterizedTest(name = "{0}")
  @MethodSource("unverifiedMutations")
  void 이메일을_확인할_수_없으면_GOOGLE_EMAIL_NOT_VERIFIED다(
      String name, Consumer<Map<String, Object>> change) {
    // Given
    Map<String, Object> claims = validClaims();
    change.accept(claims);

    // When & Then
    assertClaimsFail(ErrorCode.GOOGLE_EMAIL_NOT_VERIFIED, claims);
  }

  // 4
  @Test
  void 이메일이_100자면_성공한다() {
    // Given
    Map<String, Object> claims = validClaims();
    claims.put("email", emailOfLength(100));

    // When
    GoogleAccount account = verifyOk(claims);

    // Then
    assertThat(account.email()).isEqualTo(emailOfLength(100));
  }

  // ---------- 5 이름 ----------

  static Stream<Arguments> names() {
    String emoji51 = repeat("😀", 51);
    String mixed51 = repeat("가", 49) + "😀" + "나";
    String spaceAtCut = repeat("가", 49) + " " + "나";
    return Stream.of(
        Arguments.of("앞뒤 공백", "  홍길동  ", "홍길동"),
        Arguments.of("이모지 51자", emoji51, repeat("😀", 50)),
        Arguments.of("글자와 이모지 섞어 51자", mixed51, repeat("가", 49) + "😀"),
        Arguments.of("자른 끝이 공백", spaceAtCut, repeat("가", 49)),
        Arguments.of("공백뿐", "   ", ""));
  }

  // 5
  @ParameterizedTest(name = "{0}")
  @MethodSource("names")
  void 이름은_공백을_빼고_50자까지만_쓴다(String label, String raw, String expected) {
    // Given
    Map<String, Object> claims = validClaims();
    claims.put("name", raw);
    if (raw.codePointCount(0, raw.length()) > 50) {
      assertThat(raw.codePointCount(0, raw.length())).isEqualTo(51);
    }

    // When
    GoogleAccount account = verifyOk(claims);

    // Then
    assertThat(account.name()).isEqualTo(expected);
  }

  // 5
  @Test
  void 이름이_없으면_빈_글자이고_실패가_아니다() {
    // Given
    Map<String, Object> claims = validClaims();
    claims.remove("name");

    // When
    GoogleAccount account = verifyOk(claims);

    // Then
    assertThat(account.name()).isEmpty();
  }

  // ---------- 6 · 7 구글 응답 오류 ----------

  // 6
  @Test
  void 구글이_400_invalid_grant면_GOOGLE_AUTH_FAILED이고_한_번만_부른다() {
    // Given
    respondWith(errorBody(HttpStatus.BAD_REQUEST, "invalid_grant"));

    // When & Then
    assertFails(ErrorCode.GOOGLE_AUTH_FAILED, () -> client().verify(CODE, NONCE));
    server.verify();
  }

  static Stream<Arguments> unavailableResponses() {
    return Stream.of(
        Arguments.of(
            "400 redirect_uri_mismatch",
            errorBody(HttpStatus.BAD_REQUEST, "redirect_uri_mismatch")),
        Arguments.of("401 invalid_client", errorBody(HttpStatus.UNAUTHORIZED, "invalid_client")),
        Arguments.of("500", errorBody(HttpStatus.INTERNAL_SERVER_ERROR, "backend_error")),
        Arguments.of(
            "연결 실패",
            (ResponseCreator)
                request -> {
                  throw new ConnectException("Connection refused");
                }),
        Arguments.of(
            "시간 초과(HttpTimeout)",
            (ResponseCreator)
                request -> {
                  throw new HttpTimeoutException("request timed out");
                }),
        Arguments.of(
            "시간 초과(SocketTimeout)",
            (ResponseCreator)
                request -> {
                  throw new SocketTimeoutException("Read timed out");
                }),
        Arguments.of("깨진 JSON", withSuccess("{not json", MediaType.APPLICATION_JSON)),
        Arguments.of(
            "id_token 없음",
            withSuccess(
                "{\"access_token\":\"" + ACCESS_TOKEN + "\",\"token_type\":\"Bearer\"}",
                MediaType.APPLICATION_JSON)),
        Arguments.of(
            "id_token 점이 두 개가 아님",
            withSuccess(tokenResponse("abc.def"), MediaType.APPLICATION_JSON)),
        Arguments.of(
            "id_token 내용이 base64가 아님",
            withSuccess(tokenResponse("aaa.!!!.ccc"), MediaType.APPLICATION_JSON)),
        Arguments.of(
            "id_token 내용이 JSON이 아님",
            withSuccess(
                tokenResponse("aaa." + b64("not json") + ".ccc"), MediaType.APPLICATION_JSON)));
  }

  // 7
  @ParameterizedTest(name = "{0}")
  @MethodSource("unavailableResponses")
  void 우리_설정이나_구글_쪽_문제면_GOOGLE_UNAVAILABLE이고_한_번만_부른다(String name, ResponseCreator response) {
    // Given
    respondWith(response);

    // When & Then
    assertFails(ErrorCode.GOOGLE_UNAVAILABLE, () -> client().verify(CODE, NONCE));
    server.verify();
  }

  // ---------- 8 빈 설정 ----------

  // 8
  @Test
  void client_id가_비어_있으면_구글을_부르지_않고_GOOGLE_UNAVAILABLE이다() {
    // Given (기대 호출 없음: 부르면 가짜 서버가 실패시킨다)
    GoogleClient emptyId = client("", CLIENT_SECRET);

    // When & Then
    assertFails(ErrorCode.GOOGLE_UNAVAILABLE, () -> emptyId.verify(CODE, NONCE));
    server.verify();
  }

  // 8
  @Test
  void client_secret이_비어_있으면_구글을_부르지_않고_GOOGLE_UNAVAILABLE이다() {
    // Given
    GoogleClient emptySecret = client(CLIENT_ID, "");

    // When & Then
    assertFails(ErrorCode.GOOGLE_UNAVAILABLE, () -> emptySecret.verify(CODE, NONCE));
    server.verify();
  }

  // ---------- 10 로그·예외에 비밀 없음 ----------

  // 10
  @Test
  void 성공과_실패_뒤_로그와_예외에_비밀이_없고_구글_에러_이름은_로그에_있다() {
    // Given
    String token = idToken(validClaims());
    respondWith(withSuccess(tokenResponse(token), MediaType.APPLICATION_JSON));
    server
        .expect(requestTo(TOKEN_URL))
        .andRespond(errorBody(HttpStatus.UNAUTHORIZED, "invalid_client"));
    GoogleClient client = client();

    // When
    client.verify(CODE, NONCE);
    Throwable failure = null;
    try {
      client.verify(CODE, NONCE);
    } catch (BusinessException e) {
      failure = e;
    }

    // Then
    server.verify();
    assertThat(failure).isNotNull();
    assertNoSecrets(allLogText(), token);
    assertNoSecrets(throwableText(failure), token);
    assertThat(allLogText()).contains("invalid_client");
  }

  static Stream<String> unsafeErrorNames() {
    return Stream.of(
        "bad.hong.gildong@example.com", "Invalid_Client", "invalid client", repeat("a", 51));
  }

  // 10
  @ParameterizedTest
  @MethodSource("unsafeErrorNames")
  void 구글_에러_이름이_소문자와_밑줄_50자_이하가_아니면_로그에_남지_않는다(String error) {
    // Given
    respondWith(errorBody(HttpStatus.UNAUTHORIZED, error));

    // When
    assertFails(ErrorCode.GOOGLE_UNAVAILABLE, () -> client().verify(CODE, NONCE));

    // Then
    assertThat(allLogText()).doesNotContain(error).doesNotContain("hong.gildong");
  }

  // 10
  @Test
  void 구글_에러_이름이_소문자와_밑줄_50자면_로그에_남는다() {
    // Given
    String error = repeat("a", 49) + "_";
    respondWith(errorBody(HttpStatus.UNAUTHORIZED, error));

    // When
    assertFails(ErrorCode.GOOGLE_UNAVAILABLE, () -> client().verify(CODE, NONCE));

    // Then
    assertThat(allLogText()).contains(error);
  }
}
