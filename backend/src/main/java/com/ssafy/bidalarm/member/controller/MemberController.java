package com.ssafy.bidalarm.member.controller;

import com.ssafy.bidalarm.global.auth.AuthMember;
import com.ssafy.bidalarm.global.response.ApiResponse;
import com.ssafy.bidalarm.member.dto.MemberInfo;
import com.ssafy.bidalarm.member.dto.MemberUpdateRequest;
import com.ssafy.bidalarm.member.dto.PasswordChangeRequest;
import com.ssafy.bidalarm.member.service.MemberService;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** 내 정보 API. FR-USER-05.1 */
@RestController
@RequestMapping("/api/members")
public class MemberController {

  private final MemberService memberService;

  public MemberController(MemberService memberService) {
    this.memberService = memberService;
  }

  @GetMapping("/me")
  public ApiResponse<MemberInfo> me(@AuthenticationPrincipal AuthMember authMember) {
    return ApiResponse.ok(memberService.getMyInfo(authMember.memberId()));
  }

  @PatchMapping("/me")
  public ApiResponse<MemberInfo> updateMe(
      @AuthenticationPrincipal AuthMember authMember, @RequestBody MemberUpdateRequest request) {
    return ApiResponse.ok(memberService.updateName(authMember.memberId(), request.name()));
  }

  @PatchMapping("/me/password")
  public ApiResponse<Void> changePassword(
      @AuthenticationPrincipal AuthMember authMember, @RequestBody PasswordChangeRequest request) {
    memberService.changePassword(
        authMember.memberId(), request.currentPassword(), request.newPassword());
    return ApiResponse.ok(null);
  }
}
