package com.ssafy.bidalarm.member.client;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.ssafy.bidalarm.global.exception.BusinessException;
import com.ssafy.bidalarm.global.exception.ErrorCode;
import com.ssafy.bidalarm.member.service.MemberInputValidator;
import java.io.IOException;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.util.Base64;
import java.util.regex.Pattern;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.MediaType;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

/** 구글 코드를 ID 토큰으로 바꾸고 검사한다. FR-USER-10.1 */
public class GoogleClient {

  private static final Logger log = LoggerFactory.getLogger(GoogleClient.class);
  private static final String TOKEN_URL = "https://oauth2.googleapis.com/token";
  private static final Pattern SAFE_ERROR_NAME = Pattern.compile("[a-z_]{1,50}");
  private static final int NAME_MAX = 50;

  private final RestClient restClient;
  private final GoogleClientProperties properties;
  private final MemberInputValidator validator;
  private final ObjectMapper objectMapper;
  private final Clock clock;

  public GoogleClient(
      RestClient.Builder builder,
      GoogleClientProperties properties,
      MemberInputValidator validator,
      ObjectMapper objectMapper,
      Clock clock) {
    this.restClient = builder.build();
    this.properties = properties;
    this.validator = validator;
    this.objectMapper = objectMapper;
    this.clock = clock;
  }

  public GoogleAccount verify(String code, String nonce) {
    if (isBlank(properties.clientId()) || isBlank(properties.clientSecret())) {
      log.warn("구글 설정(client 값)이 비어 있어요");
      throw unavailable();
    }
    JsonNode claims = readClaims(requestToken(code));
    checkToken(claims, nonce);
    String email = verifiedEmail(claims);
    return new GoogleAccount(claims.get("sub").asText(), email, name(claims));
  }

  // ---------- 구글 호출 ----------

  private record Response(int status, byte[] body) {}

  private byte[] requestToken(String code) {
    byte[] form = formBody(code).getBytes(StandardCharsets.UTF_8);
    Response response;
    try {
      response =
          restClient
              .post()
              .uri(TOKEN_URL)
              .contentType(MediaType.APPLICATION_FORM_URLENCODED)
              .body(form)
              .exchange(
                  (request, res) ->
                      new Response(res.getStatusCode().value(), res.getBody().readAllBytes()));
    } catch (RestClientException e) {
      Throwable cause = e.getCause() != null ? e.getCause() : e;
      log.warn("구글 호출 실패: {}", cause.getClass().getSimpleName());
      throw unavailable();
    }
    if (response.status() / 100 != 2) {
      throw failedResponse(response);
    }
    return response.body();
  }

  private String formBody(String code) {
    return "grant_type=authorization_code"
        + "&code="
        + encode(code)
        + "&client_id="
        + encode(properties.clientId())
        + "&client_secret="
        + encode(properties.clientSecret())
        + "&redirect_uri="
        + encode(properties.redirectUri());
  }

  private static String encode(String value) {
    return URLEncoder.encode(value, StandardCharsets.UTF_8);
  }

  private BusinessException failedResponse(Response response) {
    String error = errorName(response.body());
    if (response.status() == 400 && "invalid_grant".equals(error)) {
      return new BusinessException(ErrorCode.GOOGLE_AUTH_FAILED);
    }
    if (error != null && SAFE_ERROR_NAME.matcher(error).matches()) {
      log.warn("구글 응답 오류: status={}, error={}", response.status(), error);
    } else {
      log.warn("구글 응답 오류: status={}", response.status());
    }
    return unavailable();
  }

  private String errorName(byte[] body) {
    try {
      JsonNode error = objectMapper.readTree(body).get("error");
      return error != null && error.isTextual() ? error.asText() : null;
    } catch (IOException e) {
      return null;
    }
  }

  // ---------- 토큰 읽기·검사 ----------

  private JsonNode readClaims(byte[] responseBody) {
    try {
      JsonNode idToken = objectMapper.readTree(responseBody).get("id_token");
      if (idToken == null || !idToken.isTextual()) {
        throw malformed();
      }
      String[] parts = idToken.asText().split("\\.", -1);
      if (parts.length != 3) {
        throw malformed();
      }
      JsonNode claims = objectMapper.readTree(Base64.getUrlDecoder().decode(parts[1]));
      if (!claims.isObject()) {
        throw malformed();
      }
      return claims;
    } catch (IOException | IllegalArgumentException e) {
      throw malformed();
    }
  }

  private BusinessException malformed() {
    log.warn("구글 응답 형식이 올바르지 않아요");
    return unavailable();
  }

  private void checkToken(JsonNode claims, String nonce) {
    boolean ok =
        textEquals(claims.get("aud"), properties.clientId())
            && (textEquals(claims.get("iss"), "https://accounts.google.com")
                || textEquals(claims.get("iss"), "accounts.google.com"))
            && notExpired(claims.get("exp"))
            && isNonBlankText(claims.get("sub"))
            && nonce != null
            && textEquals(claims.get("nonce"), nonce);
    if (!ok) {
      throw new BusinessException(ErrorCode.GOOGLE_AUTH_FAILED);
    }
  }

  private boolean notExpired(JsonNode exp) {
    return exp != null
        && exp.isIntegralNumber()
        && exp.canConvertToLong()
        && exp.asLong() > clock.instant().getEpochSecond();
  }

  private static boolean textEquals(JsonNode node, String expected) {
    return node != null && node.isTextual() && node.asText().equals(expected);
  }

  private static boolean isNonBlankText(JsonNode node) {
    return node != null && node.isTextual() && !node.asText().isBlank();
  }

  // ---------- 이메일·이름 ----------

  private String verifiedEmail(JsonNode claims) {
    JsonNode verified = claims.get("email_verified");
    boolean isVerified =
        verified != null
            && (verified.isBoolean() ? verified.asBoolean() : textEquals(verified, "true"));
    JsonNode email = claims.get("email");
    if (!isVerified || email == null || !email.isTextual()) {
      throw new BusinessException(ErrorCode.GOOGLE_EMAIL_NOT_VERIFIED);
    }
    try {
      return validator.normalizeEmail(email.asText());
    } catch (BusinessException e) {
      throw new BusinessException(ErrorCode.GOOGLE_EMAIL_NOT_VERIFIED);
    }
  }

  private static String name(JsonNode claims) {
    JsonNode name = claims.get("name");
    if (name == null || !name.isTextual()) {
      return "";
    }
    String stripped = name.asText().strip();
    if (stripped.codePointCount(0, stripped.length()) > NAME_MAX) {
      stripped = stripped.substring(0, stripped.offsetByCodePoints(0, NAME_MAX));
    }
    return stripped.strip();
  }

  // ---------- 도우미 ----------

  private static boolean isBlank(String value) {
    return value == null || value.isBlank();
  }

  private static BusinessException unavailable() {
    return new BusinessException(ErrorCode.GOOGLE_UNAVAILABLE);
  }
}
