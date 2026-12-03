package com.ssafy.bidalarm.member.controller;

import com.ssafy.bidalarm.global.response.ApiResponse;
import com.ssafy.bidalarm.member.dto.GoogleLoginRequest;
import com.ssafy.bidalarm.member.dto.GoogleLoginResponse;
import com.ssafy.bidalarm.member.service.GoogleLoginResult;
import com.ssafy.bidalarm.member.service.GoogleLoginService;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** 구글 로그인 API. FR-USER-10.2 */
@RestController
@RequestMapping("/api/auth/google")
public class GoogleAuthController {

  private final GoogleLoginService googleLoginService;
  private final RefreshCookies refreshCookies;

  public GoogleAuthController(
      GoogleLoginService googleLoginService, RefreshCookies refreshCookies) {
    this.googleLoginService = googleLoginService;
    this.refreshCookies = refreshCookies;
  }

  @PostMapping
  public ApiResponse<GoogleLoginResponse> login(
      @RequestBody GoogleLoginRequest request, HttpServletResponse response) {
    GoogleLoginResult result = googleLoginService.login(request);
    if (result.refreshToken() != null) {
      refreshCookies.add(response, result.refreshToken());
    }
    return ApiResponse.ok(result.response());
  }
}
