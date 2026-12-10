package com.ssafy.bidalarm.member.controller;

import com.ssafy.bidalarm.global.response.ApiResponse;
import com.ssafy.bidalarm.member.dto.NaverLoginRequest;
import com.ssafy.bidalarm.member.dto.NaverLoginResponse;
import com.ssafy.bidalarm.member.service.NaverLoginResult;
import com.ssafy.bidalarm.member.service.NaverLoginService;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** 네이버 로그인 API. FR-USER-10.12 (Red 껍데기) */
@RestController
@RequestMapping("/api/auth/naver")
public class NaverAuthController {

  private final NaverLoginService naverLoginService;
  private final RefreshCookies refreshCookies;

  public NaverAuthController(NaverLoginService naverLoginService, RefreshCookies refreshCookies) {
    this.naverLoginService = naverLoginService;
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
}
