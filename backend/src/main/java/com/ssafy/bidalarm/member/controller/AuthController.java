package com.ssafy.bidalarm.member.controller;

import com.ssafy.bidalarm.global.response.ApiResponse;
import com.ssafy.bidalarm.member.dto.EmailCheckResponse;
import com.ssafy.bidalarm.member.dto.LoginRequest;
import com.ssafy.bidalarm.member.dto.LoginResponse;
import com.ssafy.bidalarm.member.dto.SignupRequest;
import com.ssafy.bidalarm.member.service.AuthService;
import com.ssafy.bidalarm.member.service.LoginResult;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.ExampleObject;
import jakarta.servlet.http.HttpServletResponse;
import java.time.Duration;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseCookie;
import org.springframework.web.bind.annotation.CookieValue;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/** 로그인 API. FR-USER-02.2 */
@RestController
@RequestMapping("/api/auth")
public class AuthController {

  private static final String LOGIN_EXAMPLE =
      """
      {"success": true,
       "data": {
         "accessToken": "eyJhbGciOiJIUzI1NiJ9...",
         "member": {"id": 1, "name": "홍길동", "email": "name@company.com",
                    "role": "OWNER", "companyId": 10, "companyName": "가나다건설"}},
       "error": null}
      """;

  private static final String REFRESH_COOKIE = "refresh_token";
  private static final String REFRESH_COOKIE_PATH = "/api/auth";

  private final AuthService authService;

  public AuthController(AuthService authService) {
    this.authService = authService;
  }

  @Operation(
      summary = "로그인: 이메일·비밀번호 → Access 토큰 + 회원 정보, Refresh는 쿠키",
      description = "Refresh 토큰은 HttpOnly 쿠키 refresh_token(Path /api/auth, 14일)으로 내려간다.",
      responses =
          @io.swagger.v3.oas.annotations.responses.ApiResponse(
              responseCode = "200",
              description = "성공",
              content =
                  @Content(
                      mediaType = "application/json",
                      examples = @ExampleObject(name = "로그인", value = LOGIN_EXAMPLE))))
  @PostMapping("/login")
  public ApiResponse<LoginResponse> login(
      @RequestBody LoginRequest request, HttpServletResponse response) {
    return loginResponse(authService.login(request), response);
  }

  private ApiResponse<LoginResponse> loginResponse(
      LoginResult result, HttpServletResponse response) {
    ResponseCookie cookie =
        ResponseCookie.from(REFRESH_COOKIE, result.refreshToken().token())
            .httpOnly(true)
            .path(REFRESH_COOKIE_PATH)
            .maxAge(Duration.ofDays(14))
            .build();
    response.addHeader(HttpHeaders.SET_COOKIE, cookie.toString());
    return ApiResponse.ok(result.response());
  }

  /** 재발급: Refresh 쿠키 → 새 Access (쿠키·행은 그대로). FR-USER-02.4 */
  @PostMapping("/refresh")
  public ApiResponse<LoginResponse> refresh(
      @CookieValue(name = REFRESH_COOKIE, required = false) String refreshToken) {
    return ApiResponse.ok(authService.refresh(refreshToken));
  }

  /** 로그아웃: 행 삭제 + 쿠키 지우기. 항상 200. FR-USER-02.5 */
  @PostMapping("/logout")
  public ApiResponse<Void> logout(
      @CookieValue(name = REFRESH_COOKIE, required = false) String refreshToken,
      HttpServletResponse response) {
    authService.logout(refreshToken);
    ResponseCookie cleared =
        ResponseCookie.from(REFRESH_COOKIE, "")
            .httpOnly(true)
            .path(REFRESH_COOKIE_PATH)
            .maxAge(Duration.ZERO)
            .build();
    response.addHeader(HttpHeaders.SET_COOKIE, cleared.toString());
    return ApiResponse.ok(null);
  }

  /** 이메일 중복 확인. FR-USER-01.2 */
  @GetMapping("/email-check")
  public ApiResponse<EmailCheckResponse> emailCheck(
      @RequestParam(name = "email", required = false) String email) {
    return ApiResponse.ok(authService.checkEmail(email));
  }

  /** 가입 후 바로 로그인. FR-USER-01.3 · FR-USER-01.4 */
  @PostMapping("/signup")
  @ResponseStatus(HttpStatus.CREATED)
  public ApiResponse<LoginResponse> signup(
      @RequestBody SignupRequest request, HttpServletResponse response) {
    return loginResponse(authService.signup(request), response);
  }
}
