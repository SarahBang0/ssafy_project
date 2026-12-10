package com.ssafy.bidalarm.member.client;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.header;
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
import java.time.Duration;
import java.util.LinkedHashMap;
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
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.mock.http.client.MockClientHttpRequest;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.test.web.client.ResponseCreator;
import org.springframework.web.client.RestClient;

/** FR-USER-10.10 네이버 확인 케이스 1~8·9(앞 둘)·10. 컨텍스트·ErrorCode(9)는 NaverClientConfigTest. HTTP는 가짜다. */
class NaverClientTest {

  private static final String TOKEN_URL = "https://nid.naver.com/oauth2.0/token";
  private static final String ME_URL = "https://openapi.naver.com/v1/nid/me";
  private static final String CLIENT_ID = "test-naver-client-id";
  private static final String CLIENT_SECRET = "NAVER-SECRET-xyz";
  private static final String CODE = "CODE-abc123";
  private static final String STATE = "a&b+c=d 한글";
  private static final String ACCESS_TOKEN = "ACCESS-TOKEN-qwerty";
  private static final String NAVER_EMAIL = "Hong.Gildong@Naver.com";
  private static final String NORMALIZED_EMAIL = "hong.gildong@naver.com";
  private static final String NAVER_ID = "AbCdEf0123456789-_xyz";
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

  private NaverClient client() {
    return client(CLIENT_ID, CLIENT_SECRET);
  }

  private NaverClient client(String clientId, String clientSecret) {
    NaverClientProperties props =
        new NaverClientProperties(
            clientId, clientSecret, Duration.ofSeconds(5), Duration.ofSeconds(5));
    return new NaverClient(builder, props, VALIDATOR, MAPPER);
  }

  private static String json(Object value) {
    try {
      return MAPPER.writeValueAsString(value);
    } catch (IOException e) {
      throw new IllegalStateException(e);
    }
  }

  private static ResponseCreator tokenOk() {
    return withSuccess(
        "{\"access_token\":\""
            + ACCESS_TOKEN
            + "\",\"refresh_token\":\"REFRESH-zzz\",\"token_type\":\"bearer\",\"expires_in\":\"3600\"}",
        MediaType.APPLICATION_JSON);
  }

  private static Map<String, Object> validProfile() {
    Map<String, Object> response = new LinkedHashMap<>();
    response.put("id", NAVER_ID);
    response.put("email", NAVER_EMAIL);
    response.put("name", "홍길동");
    return response;
  }

  private static ResponseCreator meOk(Map<String, Object> response) {
    Map<String, Object> body = new LinkedHashMap<>();
    body.put("resultcode", "00");
    body.put("message", "success");
    body.put("response", response);
    return withSuccess(json(body), MediaType.APPLICATION_JSON);
  }

  private static ResponseCreator tokenError(String error, String description) {
    return withSuccess(
        "{\"error\":\"" + error + "\",\"error_description\":\"" + description + "\"}",
        MediaType.APPLICATION_JSON);
  }

  private void expectToken(ResponseCreator creator) {
    server.expect(requestTo(TOKEN_URL)).andExpect(method(HttpMethod.POST)).andRespond(creator);
  }

  private void expectMe(ResponseCreator creator) {
    server.expect(requestTo(ME_URL)).andExpect(method(HttpMethod.GET)).andRespond(creator);
  }

  private NaverAccount verifyOk(Map<String, Object> profile) {
    expectToken(tokenOk());
    expectMe(meOk(profile));
    NaverAccount account = client().verify(CODE, STATE);
    server.verify();
    return account;
  }

  private void assertFails(ErrorCode expected, Runnable call) {
    assertThatThrownBy(call::run)
        .isInstanceOfSatisfying(
            BusinessException.class, e -> assertThat(e.getErrorCode()).isEqualTo(expected));
  }

  private void assertProfileFails(ErrorCode expected, Map<String, Object> profile) {
    expectToken(tokenOk());
    expectMe(meOk(profile));
    assertFails(expected, () -> client().verify(CODE, STATE));
    server.verify();
  }

  private static String emailOfLength(int total) {
    String local = "a".repeat(64);
    int domainLen = total - local.length() - 1;
    String email = local + "@" + "b".repeat(domainLen - 4) + ".com";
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

  private static void assertNoSecrets(String text) {
    assertThat(text)
        .doesNotContain(CODE)
        .doesNotContain(STATE)
        .doesNotContain(CLIENT_SECRET)
        .doesNotContain("client_secret")
        .doesNotContain("access_token")
        .doesNotContain(ACCESS_TOKEN)
        .doesNotContain(NORMALIZED_EMAIL)
        .doesNotContain(NAVER_EMAIL);
  }

  private static Arguments mutation(String name, Consumer<Map<String, Object>> change) {
    return Arguments.of(name, change);
  }

  // ---------- 1 정상 ----------

  // 1
  @Test
  void 올바른_응답이면_id와_소문자_이메일과_이름을_돌려준다() {
    // Given & When
    NaverAccount account = verifyOk(validProfile());

    // Then
    assertThat(account.id()).isEqualTo(NAVER_ID);
    assertThat(account.email()).isEqualTo(NORMALIZED_EMAIL);
    assertThat(account.name()).isEqualTo("홍길동");
  }

  // 1
  @Test
  void 토큰_주소에_폼_다섯_값을_한_번_POST하고_state가_그대로_풀린다() {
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
        .andRespond(tokenOk());
    expectMe(meOk(validProfile()));

    // When
    client().verify(CODE, STATE);

    // Then
    server.verify();
    assertThat(contentType.get().isCompatibleWith(MediaType.APPLICATION_FORM_URLENCODED)).isTrue();
    assertThat(parseForm(body.get()))
        .containsOnlyKeys("grant_type", "client_id", "client_secret", "code", "state")
        .containsEntry("grant_type", "authorization_code")
        .containsEntry("client_id", CLIENT_ID)
        .containsEntry("client_secret", CLIENT_SECRET)
        .containsEntry("code", CODE)
        .containsEntry("state", STATE);
  }

  // 1
  @Test
  void 회원_정보_주소에_Bearer_토큰으로_한_번_GET한다() {
    // Given
    expectToken(tokenOk());
    server
        .expect(requestTo(ME_URL))
        .andExpect(method(HttpMethod.GET))
        .andExpect(header("Authorization", "Bearer " + ACCESS_TOKEN))
        .andRespond(meOk(validProfile()));

    // When
    client().verify(CODE, STATE);

    // Then
    server.verify();
  }

  // ---------- 2 id 경계 ----------

  // 2
  @Test
  void id가_255자면_성공한다() {
    // Given
    Map<String, Object> profile = validProfile();
    profile.put("id", "a".repeat(255));

    // When
    NaverAccount account = verifyOk(profile);

    // Then
    assertThat(account.id()).isEqualTo("a".repeat(255));
  }

  // 2
  @Test
  void id의_대문자는_소문자로_바꾸지_않는다() {
    // Given
    Map<String, Object> profile = validProfile();
    profile.put("id", "AbC");

    // When
    NaverAccount account = verifyOk(profile);

    // Then
    assertThat(account.id()).isEqualTo("AbC");
  }

  static Stream<Arguments> badIds() {
    return Stream.of(
        mutation("id 256자", p -> p.put("id", "a".repeat(256))),
        mutation("id 빈 글자", p -> p.put("id", "")),
        mutation("id 없음", p -> p.remove("id")),
        mutation("id ASCII 밖", p -> p.put("id", "아이디1")));
  }

  // 2
  @ParameterizedTest(name = "{0}")
  @MethodSource("badIds")
  void id가_이상하면_NAVER_UNAVAILABLE이다(String name, Consumer<Map<String, Object>> change) {
    // Given
    Map<String, Object> profile = validProfile();
    change.accept(profile);

    // When & Then
    assertProfileFails(ErrorCode.NAVER_UNAVAILABLE, profile);
  }

  // ---------- 3 이메일 경계 ----------

  // 3
  @Test
  void 이메일이_100자면_성공한다() {
    // Given
    Map<String, Object> profile = validProfile();
    profile.put("email", emailOfLength(100));

    // When
    NaverAccount account = verifyOk(profile);

    // Then
    assertThat(account.email()).isEqualTo(emailOfLength(100));
  }

  static Stream<Arguments> badEmails() {
    return Stream.of(
        mutation("이메일 101자", p -> p.put("email", emailOfLength(101))),
        mutation("이메일 빈 글자", p -> p.put("email", "")),
        mutation("이메일 없음", p -> p.remove("email")),
        mutation("이메일 null", p -> p.put("email", null)),
        mutation("이메일 모양 아님", p -> p.put("email", "abc")));
  }

  // 3
  @ParameterizedTest(name = "{0}")
  @MethodSource("badEmails")
  void 이메일을_쓸_수_없으면_NAVER_EMAIL_NOT_PROVIDED다(String name, Consumer<Map<String, Object>> change) {
    // Given
    Map<String, Object> profile = validProfile();
    change.accept(profile);

    // When & Then
    assertProfileFails(ErrorCode.NAVER_EMAIL_NOT_PROVIDED, profile);
  }

  // ---------- 4 id가 먼저 ----------

  // 4
  @Test
  void id도_이상하고_이메일도_없으면_NAVER_UNAVAILABLE이_먼저다() {
    // Given
    Map<String, Object> profile = validProfile();
    profile.put("id", "");
    profile.remove("email");

    // When & Then
    assertProfileFails(ErrorCode.NAVER_UNAVAILABLE, profile);
  }

  // ---------- 5 이름 ----------

  static Stream<Arguments> names() {
    String emoji51 = "😀".repeat(51);
    String spaceAtCut = "가".repeat(49) + " " + "나";
    return Stream.of(
        Arguments.of("앞뒤 공백", "  홍길동  ", "홍길동"),
        Arguments.of("이모지 51자", emoji51, "😀".repeat(50)),
        Arguments.of("자른 끝이 공백", spaceAtCut, "가".repeat(49)),
        Arguments.of("공백뿐", "   ", ""));
  }

  // 5
  @ParameterizedTest(name = "{0}")
  @MethodSource("names")
  void 이름은_공백을_빼고_50자까지만_쓴다(String label, String raw, String expected) {
    // Given
    Map<String, Object> profile = validProfile();
    profile.put("name", raw);

    // When
    NaverAccount account = verifyOk(profile);

    // Then
    assertThat(account.name()).isEqualTo(expected);
  }

  // 5
  @Test
  void 이름이_없으면_빈_글자이고_실패가_아니다() {
    // Given
    Map<String, Object> profile = validProfile();
    profile.remove("name");

    // When
    NaverAccount account = verifyOk(profile);

    // Then
    assertThat(account.name()).isEmpty();
  }

  // ---------- 6 토큰 단계: 우리 쪽 실패 ----------

  // 6
  @Test
  void 토큰_응답이_no_valid_data_in_session이면_NAVER_AUTH_FAILED이고_회원_정보는_안_부른다() {
    // Given (회원 정보 기대 없음: 부르면 가짜 서버가 실패시킨다)
    expectToken(tokenError("invalid_request", "no valid data in session"));

    // When & Then
    assertFails(ErrorCode.NAVER_AUTH_FAILED, () -> client().verify(CODE, STATE));
    server.verify();
  }

  // ---------- 7 토큰 단계: 설정·네이버 쪽 문제 ----------

  static Stream<Arguments> unavailableTokenResponses() {
    return Stream.of(
        Arguments.of(
            "시크릿 틀림", tokenError("invalid_request", "wrong client id / client secret pair")),
        Arguments.of("server_error", tokenError("server_error", "temporary failure")),
        Arguments.of("HTTP 500", withStatus(HttpStatus.INTERNAL_SERVER_ERROR)),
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
            "access_token 없음",
            withSuccess("{\"token_type\":\"bearer\"}", MediaType.APPLICATION_JSON)),
        Arguments.of(
            "access_token 빈 글자",
            withSuccess(
                "{\"access_token\":\"\",\"token_type\":\"bearer\"}", MediaType.APPLICATION_JSON)));
  }

  // 7
  @ParameterizedTest(name = "{0}")
  @MethodSource("unavailableTokenResponses")
  void 토큰_단계가_설정이나_네이버_쪽_문제면_NAVER_UNAVAILABLE이고_한_번만_부른다(String name, ResponseCreator response) {
    // Given
    expectToken(response);

    // When & Then
    assertFails(ErrorCode.NAVER_UNAVAILABLE, () -> client().verify(CODE, STATE));
    server.verify();
  }

  // ---------- 8 회원 정보 단계 ----------

  static Stream<Arguments> unavailableMeResponses() {
    return Stream.of(
        Arguments.of(
            "401 resultcode 024",
            withStatus(HttpStatus.UNAUTHORIZED)
                .contentType(MediaType.APPLICATION_JSON)
                .body(
                    "{\"resultcode\":\"024\",\"message\":\"Authentication failed (인증 실패하였습니다.)\"}")),
        Arguments.of(
            "200인데 resultcode 024",
            withSuccess(
                "{\"resultcode\":\"024\",\"message\":\"Authentication failed\"}",
                MediaType.APPLICATION_JSON)),
        Arguments.of("HTTP 500", withStatus(HttpStatus.INTERNAL_SERVER_ERROR)),
        Arguments.of("깨진 JSON", withSuccess("{not json", MediaType.APPLICATION_JSON)),
        Arguments.of(
            "response 없음",
            withSuccess(
                "{\"resultcode\":\"00\",\"message\":\"success\"}", MediaType.APPLICATION_JSON)),
        Arguments.of(
            "시간 초과",
            (ResponseCreator)
                request -> {
                  throw new SocketTimeoutException("Read timed out");
                }));
  }

  // 8
  @ParameterizedTest(name = "{0}")
  @MethodSource("unavailableMeResponses")
  void 회원_정보_단계가_실패하면_NAVER_UNAVAILABLE이고_한_번만_부른다(String name, ResponseCreator response) {
    // Given
    expectToken(tokenOk());
    expectMe(response);

    // When & Then
    assertFails(ErrorCode.NAVER_UNAVAILABLE, () -> client().verify(CODE, STATE));
    server.verify();
  }

  // ---------- 9 빈 설정 ----------

  // 9
  @Test
  void client_id가_비어_있으면_네이버를_부르지_않고_NAVER_UNAVAILABLE이다() {
    // Given (기대 호출 없음)
    NaverClient emptyId = client("", CLIENT_SECRET);

    // When & Then
    assertFails(ErrorCode.NAVER_UNAVAILABLE, () -> emptyId.verify(CODE, STATE));
    server.verify();
  }

  // 9
  @Test
  void client_secret이_비어_있으면_네이버를_부르지_않고_NAVER_UNAVAILABLE이다() {
    // Given
    NaverClient emptySecret = client(CLIENT_ID, "");

    // When & Then
    assertFails(ErrorCode.NAVER_UNAVAILABLE, () -> emptySecret.verify(CODE, STATE));
    server.verify();
  }

  // ---------- 10 로그·예외에 비밀 없음 ----------

  // 10
  @Test
  void 성공과_실패_뒤_로그와_예외에_비밀이_없고_에러_이름과_설명은_로그에_있다() {
    // Given
    expectToken(tokenOk());
    expectMe(meOk(validProfile()));
    expectToken(tokenError("invalid_request", "wrong client id / client secret pair"));
    NaverClient client = client();

    // When
    client.verify(CODE, STATE);
    Throwable failure = null;
    try {
      client.verify(CODE, STATE);
    } catch (BusinessException e) {
      failure = e;
    }

    // Then
    server.verify();
    assertThat(failure).isNotNull();
    assertNoSecrets(allLogText());
    assertNoSecrets(throwableText(failure));
    assertThat(allLogText())
        .contains("invalid_request")
        .contains("wrong client id / client secret pair");
  }

  static Stream<String> unsafeDescriptions() {
    return Stream.of("bad hong.gildong@naver.com", "a".repeat(101), "한글 설명", "has <tag>");
  }

  // 10
  @ParameterizedTest
  @MethodSource("unsafeDescriptions")
  void 안전하지_않은_error_description은_로그에_남지_않는다(String description) {
    // Given
    expectToken(tokenError("server_error", description));

    // When
    assertFails(ErrorCode.NAVER_UNAVAILABLE, () -> client().verify(CODE, STATE));

    // Then
    assertThat(allLogText()).doesNotContain(description).doesNotContain("hong.gildong");
  }

  // 10
  @Test
  void 안전한_error_description이_100자면_로그에_남는다() {
    // Given
    String description = "a".repeat(100);
    expectToken(tokenError("server_error", description));

    // When
    assertFails(ErrorCode.NAVER_UNAVAILABLE, () -> client().verify(CODE, STATE));

    // Then
    assertThat(allLogText()).contains("server_error").contains(description);
  }
}
