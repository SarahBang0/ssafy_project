package com.ssafy.bidalarm.global.auth;

import com.ssafy.bidalarm.global.response.ApiResponse;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

/** 보호 API 인증 테스트 전용 컨트롤러. 받은 로그인 회원(없으면 null)을 그대로 돌려준다. */
@RestController
class TestAuthController {

  @GetMapping("/api/test-auth/me")
  ApiResponse<AuthMember> me(@AuthenticationPrincipal AuthMember member) {
    return ApiResponse.ok(member);
  }

  @GetMapping("/test-auth/optional")
  ApiResponse<AuthMember> optional(@AuthenticationPrincipal AuthMember member) {
    return ApiResponse.ok(member);
  }

  @GetMapping("/api/auth/test-echo")
  ApiResponse<AuthMember> echo(@AuthenticationPrincipal AuthMember member) {
    return ApiResponse.ok(member);
  }
}
