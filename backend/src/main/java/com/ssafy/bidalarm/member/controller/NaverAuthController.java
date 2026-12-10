package com.ssafy.bidalarm.member.controller;

import com.ssafy.bidalarm.global.response.ApiResponse;
import com.ssafy.bidalarm.member.dto.LoginResponse;
import com.ssafy.bidalarm.member.dto.NaverLinkRequest;
import com.ssafy.bidalarm.member.dto.NaverLoginRequest;
import com.ssafy.bidalarm.member.dto.NaverLoginResponse;
import com.ssafy.bidalarm.member.dto.NaverSignupRequest;
import com.ssafy.bidalarm.member.service.LoginResult;
import com.ssafy.bidalarm.member.service.NaverLinkService;
import com.ssafy.bidalarm.member.service.NaverLoginResult;
import com.ssafy.bidalarm.member.service.NaverLoginService;
import com.ssafy.bidalarm.member.service.NaverSignupService;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/** 네이버 로그인 API. FR-USER-10.12 · 10.13 · 10.14 */
@RestController
@RequestMapping("/api/auth/naver")
public class NaverAuthController {

  private final NaverLoginService naverLoginService;
  private final NaverSignupService naverSignupService;
  private final NaverLinkService naverLinkService;
  private final RefreshCookies refreshCookies;

  public NaverAuthController(
      NaverLoginService naverLoginService,
      NaverSignupService naverSignupService,
      NaverLinkService naverLinkService,
      RefreshCookies refreshCookies) {
    this.naverLoginService = naverLoginService;
    this.naverSignupService = naverSignupService;
    this.naverLinkService = naverLinkService;
    this.refreshCookies = refreshCookies;
  }

  @PostMapping
  public ApiResponse<NaverLoginResponse> login(
      @RequestBody NaverLoginRequest request, HttpServletResponse response) {
    NaverLoginResult result = naverLoginService.login(request);
    if (result.refreshToken() != null) {
      refreshCookies.add(response, result.refreshToken());
    }
    return ApiResponse.ok(result.response());
  }

  @PostMapping("/signup")
  @ResponseStatus(HttpStatus.CREATED)
  public ApiResponse<LoginResponse> signup(
      @RequestBody NaverSignupRequest request, HttpServletResponse response) {
    LoginResult result = naverSignupService.signup(request);
    refreshCookies.add(response, result.refreshToken());
    return ApiResponse.ok(result.response());
  }

  @PostMapping("/link")
  public ApiResponse<LoginResponse> link(
      @RequestBody NaverLinkRequest request, HttpServletResponse response) {
    LoginResult result = naverLinkService.link(request);
    refreshCookies.add(response, result.refreshToken());
    return ApiResponse.ok(result.response());
  }
}
