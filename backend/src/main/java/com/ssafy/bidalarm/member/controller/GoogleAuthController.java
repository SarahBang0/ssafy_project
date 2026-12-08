package com.ssafy.bidalarm.member.controller;

import com.ssafy.bidalarm.global.response.ApiResponse;
import com.ssafy.bidalarm.member.dto.GoogleLinkRequest;
import com.ssafy.bidalarm.member.dto.GoogleLoginRequest;
import com.ssafy.bidalarm.member.dto.GoogleLoginResponse;
import com.ssafy.bidalarm.member.dto.GoogleSignupRequest;
import com.ssafy.bidalarm.member.dto.LoginResponse;
import com.ssafy.bidalarm.member.service.GoogleLinkService;
import com.ssafy.bidalarm.member.service.GoogleLoginResult;
import com.ssafy.bidalarm.member.service.GoogleLoginService;
import com.ssafy.bidalarm.member.service.GoogleSignupService;
import com.ssafy.bidalarm.member.service.LoginResult;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.ExampleObject;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/** 구글 로그인·가입 API. FR-USER-10.2 · 10.3 · 10.4 */
@RestController
@RequestMapping("/api/auth/google")
public class GoogleAuthController {

  private final GoogleLoginService googleLoginService;
  private final GoogleSignupService googleSignupService;
  private final GoogleLinkService googleLinkService;
  private final RefreshCookies refreshCookies;

  public GoogleAuthController(
      GoogleLoginService googleLoginService,
      GoogleSignupService googleSignupService,
      GoogleLinkService googleLinkService,
      RefreshCookies refreshCookies) {
    this.googleLoginService = googleLoginService;
    this.googleSignupService = googleSignupService;
    this.googleLinkService = googleLinkService;
    this.refreshCookies = refreshCookies;
  }

  @Operation(
      summary = "구글 로그인: 구글 code·nonce → 로그인 또는 다음 단계",
      description =
          "구글 확인에 성공하면 200과 data.status로 네 가지 중 하나를 돌려준다. "
              + "LOGGED_IN(이어진 회원: accessToken·member, Refresh 쿠키), "
              + "SIGNUP_REQUIRED(처음 온 사람: ticket·email·name), "
              + "PASSWORD_REQUIRED(같은 이메일의 회원이 있음: ticket·email), "
              + "WITHDRAWN(탈퇴한 회원: rejoinableOn, 없을 수 있음). "
              + "code·nonce가 비면 400 INVALID_INPUT, 구글 확인 실패는 400 GOOGLE_AUTH_FAILED·"
              + "GOOGLE_EMAIL_NOT_VERIFIED, 구글에 연결하지 못하면 503 GOOGLE_UNAVAILABLE, "
              + "같은 이메일의 회원이 다른 구글 계정과 이어져 있으면 409 GOOGLE_ACCOUNT_CONFLICT.",
      responses = {
        @io.swagger.v3.oas.annotations.responses.ApiResponse(
            responseCode = "200",
            description = "성공",
            content =
                @Content(
                    mediaType = "application/json",
                    examples =
                        @ExampleObject(
                            name = "LOGGED_IN",
                            value =
                                """
                                {"success": true,
                                 "data": {
                                   "status": "LOGGED_IN",
                                   "accessToken": "eyJhbGciOiJIUzI1NiJ9...",
                                   "member": {"id": 1, "name": "홍길동", "email": "name@company.com",
                                              "role": "OWNER", "companyId": 10, "companyName": "가나다건설", "admin": false}},
                                 "error": null}
                                """)))
      })
  @PostMapping
  public ApiResponse<GoogleLoginResponse> login(
      @RequestBody GoogleLoginRequest request, HttpServletResponse response) {
    GoogleLoginResult result = googleLoginService.login(request);
    if (result.refreshToken() != null) {
      refreshCookies.add(response, result.refreshToken());
    }
    return ApiResponse.ok(result.response());
  }

  @Operation(
      summary = "구글로 가입: 확인표 + 이름 + 회사명 → 가입 후 바로 로그인",
      description =
          "로그인 응답의 SIGNUP_REQUIRED 확인표(ticket)로 가입한다. 비밀번호 없는 회원이 만들어지고, "
              + "Refresh 토큰은 HttpOnly 쿠키 refresh_token(Path /api/auth, 14일)으로 내려간다. "
              + "이름·회사명 형식 오류는 400 INVALID_INPUT, 확인표가 없거나 만료·변조·용도 불일치면 400 INVALID_GOOGLE_TICKET, "
              + "같은 이메일의 회원이 있으면 409 EMAIL_ALREADY_EXISTS, 그 구글 계정이 이미 이어져 있으면 409 GOOGLE_ACCOUNT_CONFLICT.",
      responses =
          @io.swagger.v3.oas.annotations.responses.ApiResponse(
              responseCode = "201",
              description = "가입 성공",
              content =
                  @Content(
                      mediaType = "application/json",
                      examples =
                          @ExampleObject(
                              name = "구글 가입",
                              value =
                                  """
                                  {"success": true,
                                   "data": {
                                     "accessToken": "eyJhbGciOiJIUzI1NiJ9...",
                                     "member": {"id": 1, "name": "홍길동", "email": "name@company.com",
                                                "role": "OWNER", "companyId": 10, "companyName": "가나다건설", "admin": false}},
                                   "error": null}
                                  """))))
  @PostMapping("/signup")
  @ResponseStatus(HttpStatus.CREATED)
  public ApiResponse<LoginResponse> signup(
      @RequestBody GoogleSignupRequest request, HttpServletResponse response) {
    LoginResult result = googleSignupService.signup(request);
    refreshCookies.add(response, result.refreshToken());
    return ApiResponse.ok(result.response());
  }

  @Operation(
      summary = "구글 잇기: 확인표 + 비밀번호 → 이미 가입한 회원에 구글을 잇고 바로 로그인",
      description =
          "로그인 응답의 PASSWORD_REQUIRED 확인표(ticket)와 그 회원의 비밀번호로 구글 계정을 잇는다. "
              + "Refresh 토큰은 HttpOnly 쿠키 refresh_token(Path /api/auth, 14일)으로 내려간다. "
              + "비밀번호가 비면 400 INVALID_INPUT, 확인표가 없거나 만료·변조·용도 불일치면 400 INVALID_GOOGLE_TICKET, "
              + "회원이 없거나 탈퇴했거나 비밀번호가 없거나 틀리면 401 INVALID_CREDENTIALS, "
              + "이미 다른 구글 계정이 이어졌거나 그 구글 계정이 다른 회원에 이어져 있으면 409 GOOGLE_ACCOUNT_CONFLICT.",
      responses =
          @io.swagger.v3.oas.annotations.responses.ApiResponse(
              responseCode = "200",
              description = "성공",
              content =
                  @Content(
                      mediaType = "application/json",
                      examples =
                          @ExampleObject(
                              name = "구글 잇기",
                              value =
                                  """
                                  {"success": true,
                                   "data": {
                                     "accessToken": "eyJhbGciOiJIUzI1NiJ9...",
                                     "member": {"id": 1, "name": "홍길동", "email": "name@company.com",
                                                "role": "OWNER", "companyId": 10, "companyName": "가나다건설", "admin": false}},
                                   "error": null}
                                  """))))
  @PostMapping("/link")
  public ApiResponse<LoginResponse> link(
      @RequestBody GoogleLinkRequest request, HttpServletResponse response) {
    LoginResult result = googleLinkService.link(request);
    refreshCookies.add(response, result.refreshToken());
    return ApiResponse.ok(result.response());
  }
}
