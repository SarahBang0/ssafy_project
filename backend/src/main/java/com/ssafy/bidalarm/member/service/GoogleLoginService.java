package com.ssafy.bidalarm.member.service;

import com.ssafy.bidalarm.global.auth.GoogleTicketProvider;
import com.ssafy.bidalarm.global.auth.GoogleTicketProvider.Purpose;
import com.ssafy.bidalarm.global.exception.BusinessException;
import com.ssafy.bidalarm.global.exception.ErrorCode;
import com.ssafy.bidalarm.member.client.GoogleAccount;
import com.ssafy.bidalarm.member.client.GoogleClient;
import com.ssafy.bidalarm.member.dto.GoogleLoginRequest;
import com.ssafy.bidalarm.member.dto.GoogleLoginResponse;
import com.ssafy.bidalarm.member.dto.MemberRow;
import com.ssafy.bidalarm.member.mapper.MemberMapper;
import com.ssafy.bidalarm.member.mapper.MemberOauthMapper;
import java.time.LocalDate;
import org.springframework.stereotype.Service;

/** 구글 로그인. 구글 확인은 트랜잭션 밖에서 한다. FR-USER-10.2 */
@Service
public class GoogleLoginService {

  private final GoogleClient googleClient;
  private final MemberOauthMapper memberOauthMapper;
  private final MemberMapper memberMapper;
  private final AuthService authService;
  private final GoogleTicketProvider ticketProvider;

  public GoogleLoginService(
      GoogleClient googleClient,
      MemberOauthMapper memberOauthMapper,
      MemberMapper memberMapper,
      AuthService authService,
      GoogleTicketProvider ticketProvider) {
    this.googleClient = googleClient;
    this.memberOauthMapper = memberOauthMapper;
    this.memberMapper = memberMapper;
    this.authService = authService;
    this.ticketProvider = ticketProvider;
  }

  public GoogleLoginResult login(GoogleLoginRequest request) {
    if (request == null || isBlank(request.code()) || isBlank(request.nonce())) {
      throw new BusinessException(ErrorCode.INVALID_INPUT);
    }
    GoogleAccount account = googleClient.verify(request.code(), request.nonce());

    MemberRow linked = memberOauthMapper.findMemberByGoogleSub(account.sub());
    if (linked != null) {
      return linked.status().equals("ACTIVE") ? loggedIn(linked) : withdrawn(linked);
    }
    MemberRow sameEmail = memberMapper.findByEmail(account.email());
    if (sameEmail == null) {
      String ticket = ticketProvider.issue(Purpose.SIGNUP, account.sub(), account.email());
      return body(GoogleLoginResponse.signupRequired(ticket, account.email(), account.name()));
    }
    if (!sameEmail.status().equals("ACTIVE")) {
      return withdrawn(sameEmail);
    }
    if (memberOauthMapper.existsGoogleByMemberId(sameEmail.id())) {
      throw new BusinessException(ErrorCode.GOOGLE_ACCOUNT_CONFLICT);
    }
    if (sameEmail.passwordHash() == null) {
      String other = memberOauthMapper.findProviderByMemberId(sameEmail.id());
      if (other != null) {
        return body(GoogleLoginResponse.otherProvider(other));
      }
    }
    String ticket = ticketProvider.issue(Purpose.LINK, account.sub(), account.email());
    return body(GoogleLoginResponse.passwordRequired(ticket, account.email()));
  }

  private GoogleLoginResult loggedIn(MemberRow member) {
    LoginResult login = authService.issueLogin(authService.toMemberInfo(member));
    return new GoogleLoginResult(
        GoogleLoginResponse.loggedIn(login.response().accessToken(), login.response().member()),
        login.refreshToken());
  }

  private GoogleLoginResult withdrawn(MemberRow member) {
    LocalDate withdrawnOn = memberMapper.findWithdrawnOnById(member.id());
    LocalDate rejoinableOn =
        withdrawnOn == null ? null : withdrawnOn.plusDays(WithdrawService.REJOIN_WAIT_DAYS);
    return body(GoogleLoginResponse.withdrawn(rejoinableOn));
  }

  private static GoogleLoginResult body(GoogleLoginResponse response) {
    return new GoogleLoginResult(response, null);
  }

  private static boolean isBlank(String value) {
    return value == null || value.isBlank();
  }
}
