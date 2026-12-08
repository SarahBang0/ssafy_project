package com.ssafy.bidalarm.member.controller;

import com.ssafy.bidalarm.global.auth.AuthMember;
import com.ssafy.bidalarm.global.auth.IssuedToken;
import com.ssafy.bidalarm.global.response.ApiResponse;
import com.ssafy.bidalarm.member.dto.MemberInfo;
import com.ssafy.bidalarm.member.dto.MemberMeInfo;
import com.ssafy.bidalarm.member.dto.MemberUpdateRequest;
import com.ssafy.bidalarm.member.dto.PasswordChangeRequest;
import com.ssafy.bidalarm.member.dto.WithdrawRequest;
import com.ssafy.bidalarm.member.dto.WithdrawResponse;
import com.ssafy.bidalarm.member.service.MemberService;
import com.ssafy.bidalarm.member.service.PasswordChangeService;
import com.ssafy.bidalarm.member.service.WithdrawService;
import jakarta.servlet.http.HttpServletResponse;
import java.time.LocalDate;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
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
  private final PasswordChangeService passwordChangeService;
  private final WithdrawService withdrawService;
  private final RefreshCookies refreshCookies;

  public MemberController(
      MemberService memberService,
      PasswordChangeService passwordChangeService,
      WithdrawService withdrawService,
      RefreshCookies refreshCookies) {
    this.memberService = memberService;
    this.passwordChangeService = passwordChangeService;
    this.withdrawService = withdrawService;
    this.refreshCookies = refreshCookies;
  }

  @GetMapping("/me")
  public ApiResponse<MemberMeInfo> me(@AuthenticationPrincipal AuthMember authMember) {
    return ApiResponse.ok(memberService.getMyProfile(authMember.memberId()));
  }

  @PatchMapping("/me")
  public ApiResponse<MemberInfo> updateMe(
      @AuthenticationPrincipal AuthMember authMember, @RequestBody MemberUpdateRequest request) {
    return ApiResponse.ok(memberService.updateName(authMember.memberId(), request.name()));
  }

  @PatchMapping("/me/password")
  public ApiResponse<Void> changePassword(
      @AuthenticationPrincipal AuthMember authMember,
      @RequestBody PasswordChangeRequest request,
      HttpServletResponse response) {
    IssuedToken refresh =
        passwordChangeService.changePassword(
            authMember.memberId(), request.currentPassword(), request.newPassword());
    refreshCookies.add(response, refresh);
    return ApiResponse.ok(null);
  }

  @DeleteMapping("/me")
  public ApiResponse<WithdrawResponse> withdraw(
      @AuthenticationPrincipal AuthMember authMember,
      @RequestBody(required = false) WithdrawRequest request,
      HttpServletResponse response) {
    LocalDate rejoinableOn =
        withdrawService.withdraw(
            authMember.memberId(),
            request == null ? null : request.password(),
            request == null ? null : request.email());
    refreshCookies.clear(response);
    return ApiResponse.ok(new WithdrawResponse(rejoinableOn));
  }

  @GetMapping("/me/rejoin-date")
  public ApiResponse<WithdrawResponse> rejoinDate(@AuthenticationPrincipal AuthMember authMember) {
    return ApiResponse.ok(
        new WithdrawResponse(withdrawService.rejoinableOn(authMember.memberId())));
  }
}
