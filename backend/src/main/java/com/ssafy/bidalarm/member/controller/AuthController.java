package com.ssafy.bidalarm.member.controller;

import com.ssafy.bidalarm.global.response.ApiResponse;
import com.ssafy.bidalarm.member.dto.LoginRequest;
import com.ssafy.bidalarm.member.dto.LoginResponse;
import com.ssafy.bidalarm.member.service.AuthService;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** 로그인 API. FR-USER-02.2 (Red 단계 껍데기) */
@RestController
@RequestMapping("/api/auth")
public class AuthController {

  private final AuthService authService;

  public AuthController(AuthService authService) {
    this.authService = authService;
  }

  @PostMapping("/login")
  public ApiResponse<LoginResponse> login(@RequestBody LoginRequest request) {
    return ApiResponse.ok(authService.login(request).response());
  }
}
