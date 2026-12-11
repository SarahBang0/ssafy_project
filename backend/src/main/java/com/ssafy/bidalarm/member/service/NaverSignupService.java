package com.ssafy.bidalarm.member.service;

import com.ssafy.bidalarm.global.auth.NaverTicket;
import com.ssafy.bidalarm.global.auth.NaverTicketProvider;
import com.ssafy.bidalarm.global.auth.NaverTicketProvider.Purpose;
import com.ssafy.bidalarm.global.exception.BusinessException;
import com.ssafy.bidalarm.global.exception.ErrorCode;
import com.ssafy.bidalarm.member.dto.GeneratedId;
import com.ssafy.bidalarm.member.dto.MemberInfo;
import com.ssafy.bidalarm.member.dto.NaverSignupRequest;
import com.ssafy.bidalarm.member.dto.SignupRoute;
import com.ssafy.bidalarm.member.mapper.MemberMapper;
import com.ssafy.bidalarm.member.mapper.MemberOauthMapper;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

/** 네이버로 처음 온 사람의 가입. 저장은 한 트랜잭션, 토큰 발급은 커밋 뒤. FR-USER-10.13 */
@Service
public class NaverSignupService {

  private final MemberMapper memberMapper;
  private final MemberOauthMapper memberOauthMapper;
  private final MemberInputValidator inputValidator;
  private final NaverTicketProvider ticketProvider;
  private final AuthService authService;
  private final TransactionTemplate transactionTemplate;

  public NaverSignupService(
      MemberMapper memberMapper,
      MemberOauthMapper memberOauthMapper,
      MemberInputValidator inputValidator,
      NaverTicketProvider ticketProvider,
      AuthService authService,
      PlatformTransactionManager transactionManager) {
    this.memberMapper = memberMapper;
    this.memberOauthMapper = memberOauthMapper;
    this.inputValidator = inputValidator;
    this.ticketProvider = ticketProvider;
    this.authService = authService;
    this.transactionTemplate = new TransactionTemplate(transactionManager);
  }

  public LoginResult signup(NaverSignupRequest request) {
    SignupRoute route =
        inputValidator.validateRoute(
            request.name(), request.memberType(), request.companyName(), request.inviteCode());
    NaverTicket ticket =
        ticketProvider
            .parse(request.ticket(), Purpose.SIGNUP)
            .orElseThrow(() -> new BusinessException(ErrorCode.INVALID_NAVER_TICKET));

    MemberInfo member = transactionTemplate.execute(status -> saveMember(ticket, route));
    authService.notifyJoined(member);
    return authService.issueLogin(member);
  }

  private MemberInfo saveMember(NaverTicket ticket, SignupRoute route) {
    String name = route.name();
    if (memberMapper.existsByEmail(ticket.email())) {
      throw new BusinessException(ErrorCode.EMAIL_ALREADY_EXISTS);
    }
    if (memberOauthMapper.existsByNaverId(ticket.id())) {
      throw new BusinessException(ErrorCode.NAVER_ACCOUNT_CONFLICT);
    }

    SignupCompany.Result company = SignupCompany.resolve(memberMapper, route);
    GeneratedId memberId = new GeneratedId();
    try {
      memberMapper.insertMemberWithRole(
          company.companyId(),
          ticket.email(),
          null,
          name,
          company.role(),
          company.memberType(),
          memberId);
    } catch (DuplicateKeyException e) {
      throw new BusinessException(ErrorCode.EMAIL_ALREADY_EXISTS);
    }
    try {
      memberOauthMapper.insertNaver(memberId.getId(), ticket.id());
    } catch (DuplicateKeyException e) {
      throw new BusinessException(ErrorCode.NAVER_ACCOUNT_CONFLICT);
    }
    return new MemberInfo(
        memberId.getId(),
        name,
        ticket.email(),
        company.role(),
        company.companyId(),
        company.companyName(),
        false);
  }
}
