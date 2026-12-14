package com.ssafy.bidalarm.member.controller;

import com.ssafy.bidalarm.global.response.ApiResponse;
import com.ssafy.bidalarm.member.dto.EmailCheckResponse;
import com.ssafy.bidalarm.member.dto.LoginRequest;
import com.ssafy.bidalarm.member.dto.LoginResponse;
import com.ssafy.bidalarm.member.dto.PasswordResetConfirmRequest;
import com.ssafy.bidalarm.member.dto.PasswordResetRequest;
import com.ssafy.bidalarm.member.dto.SignupRequest;
import com.ssafy.bidalarm.member.service.AuthService;
import com.ssafy.bidalarm.member.service.LoginResult;
import com.ssafy.bidalarm.member.service.PasswordResetService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.ExampleObject;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.http.HttpStatus;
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
                    "role": "OWNER", "companyId": 10, "companyName": "가나다건설", "admin": false}},
       "error": null}
      """;

  private final AuthService authService;
  private final RefreshCookies refreshCookies;

  private final PasswordResetService passwordResetService;

  public AuthController(
      AuthService authService,
      RefreshCookies refreshCookies,
      PasswordResetService passwordResetService) {
    this.authService = authService;
    this.refreshCookies = refreshCookies;
    this.passwordResetService = passwordResetService;
  }

  @Operation(
      summary = "비밀번호 재설정 메일 요청: 이메일 → 재설정 링크 메일",
      description =
          "가입된 이메일이면 200(data null)과 함께 링크 메일을 보낸다. 탈퇴한 회원은 200이지만 메일이 없다. "
              + "가입되지 않은 이메일은 404 EMAIL_NOT_REGISTERED, 이메일 형식 오류는 400 INVALID_INPUT. "
              + "같은 회원이 60초 안에 다시 요청하면 429 TOO_MANY_REQUESTS, 메일 발송에 실패하면 503 MAIL_SEND_FAILED.",
      responses = {
        @io.swagger.v3.oas.annotations.responses.ApiResponse(
            responseCode = "200",
            description = "성공",
            content =
                @Content(
                    mediaType = "application/json",
                    examples =
                        @ExampleObject(
                            name = "요청 성공",
                            value = "{\"success\": true, \"data\": null, \"error\": null}"))),
        @io.swagger.v3.oas.annotations.responses.ApiResponse(
            responseCode = "404",
            description = "가입되지 않은 이메일",
            content =
                @Content(
                    mediaType = "application/json",
                    examples =
                        @ExampleObject(
                            name = "EMAIL_NOT_REGISTERED",
                            value =
                                "{\"success\": false, \"data\": null, \"error\": "
                                    + "{\"code\": \"EMAIL_NOT_REGISTERED\", "
                                    + "\"message\": \"가입되지 않은 이메일이에요\"}}"))),
        @io.swagger.v3.oas.annotations.responses.ApiResponse(
            responseCode = "429",
            description = "60초 안에 다시 요청 (탈퇴 회원 포함)",
            content =
                @Content(
                    mediaType = "application/json",
                    examples =
                        @ExampleObject(
                            name = "TOO_MANY_REQUESTS",
                            value =
                                "{\"success\": false, \"data\": null, \"error\": "
                                    + "{\"code\": \"TOO_MANY_REQUESTS\", "
                                    + "\"message\": \"잠시 후 다시 요청해 주세요\"}}"))),
        @io.swagger.v3.oas.annotations.responses.ApiResponse(
            responseCode = "503",
            description = "메일 발송 실패 (바로 다시 요청할 수 있음)",
            content =
                @Content(
                    mediaType = "application/json",
                    examples =
                        @ExampleObject(
                            name = "MAIL_SEND_FAILED",
                            value =
                                "{\"success\": false, \"data\": null, \"error\": "
                                    + "{\"code\": \"MAIL_SEND_FAILED\", "
                                    + "\"message\": \"메일을 보내지 못했어요. 잠시 후 다시 시도해 주세요\"}}")))
      })
  @PostMapping("/password-reset/request")
  public ApiResponse<Void> passwordResetRequest(@RequestBody PasswordResetRequest request) {
    passwordResetService.request(request.email());
    return ApiResponse.ok(null);
  }

  @Operation(
      summary = "새 비밀번호 저장: 메일 링크의 토큰 + 새 비밀번호",
      description =
          "토큰이 유효하면 비밀번호를 바꾸고 모든 기기의 Refresh Token을 지운다 (200, data null, 새 토큰·쿠키 없음). "
              + "비밀번호 형식 오류와 지금 비밀번호와 같은 값은 400 INVALID_INPUT, "
              + "토큰이 없거나 만료·사용됨·탈퇴 회원이면 400 INVALID_RESET_TOKEN.",
      responses = {
        @io.swagger.v3.oas.annotations.responses.ApiResponse(
            responseCode = "200",
            description = "성공",
            content =
                @Content(
                    mediaType = "application/json",
                    examples =
                        @ExampleObject(
                            name = "저장 성공",
                            value = "{\"success\": true, \"data\": null, \"error\": null}"))),
        @io.swagger.v3.oas.annotations.responses.ApiResponse(
            responseCode = "400",
            description = "토큰 무효 또는 입력 오류",
            content =
                @Content(
                    mediaType = "application/json",
                    examples = {
                      @ExampleObject(
                          name = "INVALID_RESET_TOKEN",
                          value =
                              "{\"success\": false, \"data\": null, \"error\": "
                                  + "{\"code\": \"INVALID_RESET_TOKEN\", "
                                  + "\"message\": \"링크가 만료되었거나 이미 사용됐어요\"}}"),
                      @ExampleObject(
                          name = "INVALID_INPUT",
                          value =
                              "{\"success\": false, \"data\": null, \"error\": "
                                  + "{\"code\": \"INVALID_INPUT\", "
                                  + "\"message\": \"이전과 다른 비밀번호를 입력해 주세요\"}}")
                    }))
      })
  @PostMapping("/password-reset/confirm")
  public ApiResponse<Void> passwordResetConfirm(@RequestBody PasswordResetConfirmRequest request) {
    passwordResetService.confirm(request.token(), request.newPassword());
    return ApiResponse.ok(null);
  }

  @Operation(
      summary = "로그인: 이메일·비밀번호 → Access 토큰 + 회원 정보, Refresh는 쿠키",
      description = "Refresh 토큰은 HttpOnly 쿠키 refresh_token(Path /api/auth, 2시간)으로 내려간다.",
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
    refreshCookies.add(response, result.refreshToken());
    return ApiResponse.ok(result.response());
  }

  /** 재발급: Refresh 쿠키 → 새 Access, Refresh 만료를 미루고 쿠키를 다시 쓴다. FR-USER-02.4 · 02.14 */
  @Operation(
      summary = "재발급: Refresh 쿠키 → 새 Access 토큰",
      description =
          "Refresh 만료를 지금부터 2시간 뒤로 미루고(로그인 시각부터 24시간까지만) 같은 토큰으로 쿠키를 다시 쓴다. "
              + "쿠키가 없거나 만료·무효이면 401이고 쿠키는 내려가지 않는다.")
  @PostMapping("/refresh")
  public ApiResponse<LoginResponse> refresh(
      @CookieValue(name = RefreshCookies.NAME, required = false) String refreshToken,
      HttpServletResponse response) {
    LoginResult result = authService.refresh(refreshToken);
    refreshCookies.add(response, result.refreshToken());
    return ApiResponse.ok(result.response());
  }

  /** 로그아웃: 행 삭제 + 쿠키 지우기. 항상 200. FR-USER-02.5 */
  @PostMapping("/logout")
  public ApiResponse<Void> logout(
      @CookieValue(name = RefreshCookies.NAME, required = false) String refreshToken,
      HttpServletResponse response) {
    authService.logout(refreshToken);
    refreshCookies.clear(response);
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
