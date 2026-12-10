package com.ssafy.bidalarm.member.client;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.ssafy.bidalarm.global.exception.BusinessException;
import com.ssafy.bidalarm.global.exception.ErrorCode;
import com.ssafy.bidalarm.member.service.MemberInputValidator;
import java.io.IOException;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.regex.Pattern;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.MediaType;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

/** 네이버 코드를 토큰으로 바꾸고 회원 정보를 확인한다. FR-USER-10.10 */
public class NaverClient {

  private static final Logger log = LoggerFactory.getLogger(NaverClient.class);
  private static final String TOKEN_URL = "https://nid.naver.com/oauth2.0/token";
  private static final String ME_URL = "https://openapi.naver.com/v1/nid/me";
  private static final Pattern SAFE_ERROR_NAME = Pattern.compile("[a-z_]{1,50}");
  private static final Pattern SAFE_DESCRIPTION = Pattern.compile("[A-Za-z0-9 /_.,-]{1,100}");
  private static final Pattern ASCII_ID = Pattern.compile("\\p{ASCII}{1,255}");
  private static final String WRONG_SECRET = "wrong client id / client secret pair";
  private static final int NAME_MAX = 50;

  private final RestClient restClient;
  private final NaverClientProperties properties;
  private final MemberInputValidator validator;
  private final ObjectMapper objectMapper;

  public NaverClient(
      RestClient.Builder builder,
      NaverClientProperties properties,
      MemberInputValidator validator,
      ObjectMapper objectMapper) {
    this.restClient = builder.build();
    this.properties = properties;
    this.validator = validator;
    this.objectMapper = objectMapper;
  }

  public NaverAccount verify(String code, String state) {
    if (isBlank(properties.clientId()) || isBlank(properties.clientSecret())) {
      log.warn("네이버 설정(client 값)이 비어 있어요");
      throw unavailable();
    }
    String accessToken = requestToken(code, state);
    JsonNode profile = requestProfile(accessToken);
    JsonNode idNode = profile.get("id");
    if (idNode == null || !idNode.isTextual() || !ASCII_ID.matcher(idNode.asText()).matches()) {
      throw malformed();
    }
    String email = email(profile);
    return new NaverAccount(idNode.asText(), email, name(profile));
  }

  // ---------- 네이버 호출 ----------

  private record Response(int status, byte[] body) {}

  private Response call(RestClient.RequestHeadersSpec<?> spec) {
    try {
      return spec.exchange(
          (request, res) ->
              new Response(res.getStatusCode().value(), res.getBody().readAllBytes()));
    } catch (RestClientException e) {
      Throwable cause = e.getCause() != null ? e.getCause() : e;
      log.warn("네이버 호출 실패: {}", cause.getClass().getSimpleName());
      throw unavailable();
    }
  }

  private String requestToken(String code, String state) {
    byte[] form = formBody(code, state).getBytes(StandardCharsets.UTF_8);
    Response response =
        call(
            restClient
                .post()
                .uri(TOKEN_URL)
                .contentType(MediaType.APPLICATION_FORM_URLENCODED)
                .body(form));
    if (response.status() / 100 != 2) {
      log.warn("네이버 응답 오류: status={}", response.status());
      throw unavailable();
    }
    JsonNode json = readJson(response.body());
    checkTokenError(json);
    JsonNode token = json.get("access_token");
    if (token == null || !token.isTextual() || token.asText().isBlank()) {
      throw malformed();
    }
    return token.asText();
  }

  private String formBody(String code, String state) {
    return "grant_type=authorization_code"
        + "&client_id="
        + encode(properties.clientId())
        + "&client_secret="
        + encode(properties.clientSecret())
        + "&code="
        + encode(code)
        + "&state="
        + encode(state);
  }

  private static String encode(String value) {
    return URLEncoder.encode(value, StandardCharsets.UTF_8);
  }

  private void checkTokenError(JsonNode json) {
    String error = text(json.get("error"));
    if (error == null) {
      return;
    }
    String description = text(json.get("error_description"));
    boolean safeError = SAFE_ERROR_NAME.matcher(error).matches();
    boolean safeDescription =
        description != null && SAFE_DESCRIPTION.matcher(description).matches();
    if (safeError && safeDescription) {
      log.warn("네이버 응답 오류: error={}, description={}", error, description);
    } else if (safeError) {
      log.warn("네이버 응답 오류: error={}", error);
    } else {
      log.warn("네이버 응답 오류가 있어요");
    }
    if ("invalid_request".equals(error) && !WRONG_SECRET.equals(description)) {
      throw new BusinessException(ErrorCode.NAVER_AUTH_FAILED);
    }
    throw unavailable();
  }

  private JsonNode requestProfile(String accessToken) {
    Response response =
        call(restClient.get().uri(ME_URL).header("Authorization", "Bearer " + accessToken));
    if (response.status() / 100 != 2) {
      log.warn("네이버 회원 정보 응답 오류: status={}", response.status());
      throw unavailable();
    }
    JsonNode json = readJson(response.body());
    JsonNode resultCode = json.get("resultcode");
    JsonNode profile = json.get("response");
    if (resultCode == null
        || !"00".equals(resultCode.asText())
        || profile == null
        || !profile.isObject()) {
      throw malformed();
    }
    return profile;
  }

  private JsonNode readJson(byte[] body) {
    try {
      JsonNode json = objectMapper.readTree(body);
      if (json == null || !json.isObject()) {
        throw malformed();
      }
      return json;
    } catch (IOException e) {
      throw malformed();
    }
  }

  private BusinessException malformed() {
    log.warn("네이버 응답 형식이 올바르지 않아요");
    return unavailable();
  }

  // ---------- 이메일·이름 ----------

  private String email(JsonNode profile) {
    String email = text(profile.get("email"));
    if (email == null) {
      throw new BusinessException(ErrorCode.NAVER_EMAIL_NOT_PROVIDED);
    }
    try {
      return validator.normalizeEmail(email);
    } catch (BusinessException e) {
      throw new BusinessException(ErrorCode.NAVER_EMAIL_NOT_PROVIDED);
    }
  }

  private static String name(JsonNode profile) {
    String name = text(profile.get("name"));
    if (name == null) {
      return "";
    }
    String stripped = name.strip();
    if (stripped.codePointCount(0, stripped.length()) > NAME_MAX) {
      stripped = stripped.substring(0, stripped.offsetByCodePoints(0, NAME_MAX));
    }
    return stripped.strip();
  }

  // ---------- 도우미 ----------

  private static String text(JsonNode node) {
    return node != null && node.isTextual() ? node.asText() : null;
  }

  private static boolean isBlank(String value) {
    return value == null || value.isBlank();
  }

  private static BusinessException unavailable() {
    return new BusinessException(ErrorCode.NAVER_UNAVAILABLE);
  }
}
