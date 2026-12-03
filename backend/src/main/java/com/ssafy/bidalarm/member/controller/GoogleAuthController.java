package com.ssafy.bidalarm.member.controller;

import com.ssafy.bidalarm.global.response.ApiResponse;
import com.ssafy.bidalarm.member.dto.GoogleLoginRequest;
import com.ssafy.bidalarm.member.dto.GoogleLoginResponse;
import com.ssafy.bidalarm.member.dto.GoogleSignupRequest;
import com.ssafy.bidalarm.member.dto.LoginResponse;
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

/** 구글 로그인 API. FR-USER-10.2 */
@RestController
@RequestMapping("/api/auth/google")
public class GoogleAuthController {

  private final GoogleLoginService googleLoginService;
  private final GoogleSignupService googleSignupService;
  private final RefreshCookies refreshCookies;

  public GoogleAuthController(
      GoogleLoginService googleLoginService,
      GoogleSignupService googleSignupService,
      RefreshCookies refreshCookies) {
    this.googleLoginService = googleLoginService;
    this.googleSignupService = googleSignupService;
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

  /** 구글로 처음 온 사람의 가입. FR-USER-10.3 (빈 껍데기) */
  @PostMapping("/signup")
  @ResponseStatus(HttpStatus.CREATED)
  public ApiResponse<LoginResponse> signup(
      @RequestBody GoogleSignupRequest request, HttpServletResponse response) {
    LoginResult result = googleSignupService.signup(request);
    refreshCookies.add(response, result.refreshToken());
    return ApiResponse.ok(result.response());
  }
}
