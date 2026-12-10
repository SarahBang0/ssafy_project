package com.ssafy.bidalarm.member.service;

import com.ssafy.bidalarm.global.auth.NaverTicketProvider;
import com.ssafy.bidalarm.global.auth.NaverTicketProvider.Purpose;
import com.ssafy.bidalarm.global.exception.BusinessException;
import com.ssafy.bidalarm.global.exception.ErrorCode;
import com.ssafy.bidalarm.member.client.NaverAccount;
import com.ssafy.bidalarm.member.client.NaverClient;
import com.ssafy.bidalarm.member.dto.MemberRow;
import com.ssafy.bidalarm.member.dto.NaverLoginRequest;
import com.ssafy.bidalarm.member.dto.NaverLoginResponse;
import com.ssafy.bidalarm.member.mapper.MemberMapper;
import com.ssafy.bidalarm.member.mapper.MemberOauthMapper;
import java.time.LocalDate;
import org.springframework.stereotype.Service;

/** 네이버 로그인. 네이버 확인은 트랜잭션 밖에서 한다. FR-USER-10.12 */
@Service
public class NaverLoginService {

  private final NaverClient naverClient;
  private final MemberOauthMapper memberOauthMapper;
  private final MemberMapper memberMapper;
  private final AuthService authService;
  private final NaverTicketProvider ticketProvider;

  public NaverLoginService(
      NaverClient naverClient,
      MemberOauthMapper memberOauthMapper,
      MemberMapper memberMapper,
      AuthService authService,
      NaverTicketProvider ticketProvider) {
    this.naverClient = naverClient;
    this.memberOauthMapper = memberOauthMapper;
    this.memberMapper = memberMapper;
    this.authService = authService;
    this.ticketProvider = ticketProvider;
  }

  public NaverLoginResult login(NaverLoginRequest request) {
    if (request == null || isBlank(request.code()) || isBlank(request.state())) {
      throw new BusinessException(ErrorCode.INVALID_INPUT);
    }
    NaverAccount account = naverClient.verify(request.code(), request.state());

    MemberRow linked = memberOauthMapper.findMemberByNaverId(account.id());
    if (linked != null) {
      return linked.status().equals("ACTIVE") ? loggedIn(linked) : withdrawn(linked);
    }
    MemberRow sameEmail = memberMapper.findByEmail(account.email());
    if (sameEmail == null) {
      String ticket = ticketProvider.issue(Purpose.SIGNUP, account.id(), account.email());
      return body(NaverLoginResponse.signupRequired(ticket, account.email(), account.name()));
    }
    if (!sameEmail.status().equals("ACTIVE")) {
      return withdrawn(sameEmail);
    }
    if (memberOauthMapper.existsNaverByMemberId(sameEmail.id())) {
      throw new BusinessException(ErrorCode.NAVER_ACCOUNT_CONFLICT);
    }
    if (sameEmail.passwordHash() == null) {
      String other = memberOauthMapper.findProviderByMemberId(sameEmail.id());
      if (other != null) {
        return body(NaverLoginResponse.otherProvider(other));
      }
    }
    String ticket = ticketProvider.issue(Purpose.LINK, account.id(), account.email());
    return body(NaverLoginResponse.passwordRequired(ticket, account.email()));
  }

  private NaverLoginResult loggedIn(MemberRow member) {
    LoginResult login = authService.issueLogin(authService.toMemberInfo(member));
    return new NaverLoginResult(
        NaverLoginResponse.loggedIn(login.response().accessToken(), login.response().member()),
        login.refreshToken());
  }

  private NaverLoginResult withdrawn(MemberRow member) {
    LocalDate withdrawnOn = memberMapper.findWithdrawnOnById(member.id());
    LocalDate rejoinableOn =
        withdrawnOn == null ? null : withdrawnOn.plusDays(WithdrawService.REJOIN_WAIT_DAYS);
    return body(NaverLoginResponse.withdrawn(rejoinableOn));
  }

  private static NaverLoginResult body(NaverLoginResponse response) {
    return new NaverLoginResult(response, null);
  }

  private static boolean isBlank(String value) {
    return value == null || value.isBlank();
  }
}
