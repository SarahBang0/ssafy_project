package com.ssafy.bidalarm.member.service;

import com.ssafy.bidalarm.global.auth.GoogleTicket;
import com.ssafy.bidalarm.global.auth.GoogleTicketProvider;
import com.ssafy.bidalarm.global.auth.GoogleTicketProvider.Purpose;
import com.ssafy.bidalarm.global.exception.BusinessException;
import com.ssafy.bidalarm.global.exception.ErrorCode;
import com.ssafy.bidalarm.member.dto.GeneratedId;
import com.ssafy.bidalarm.member.dto.GoogleSignupRequest;
import com.ssafy.bidalarm.member.dto.MemberInfo;
import com.ssafy.bidalarm.member.mapper.MemberMapper;
import com.ssafy.bidalarm.member.mapper.MemberOauthMapper;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

/** 구글로 처음 온 사람의 가입. 저장은 한 트랜잭션, 토큰 발급은 커밋 뒤. FR-USER-10.3 */
@Service
public class GoogleSignupService {

  private final MemberMapper memberMapper;
  private final MemberOauthMapper memberOauthMapper;
  private final MemberInputValidator inputValidator;
  private final GoogleTicketProvider ticketProvider;
  private final AuthService authService;
  private final TransactionTemplate transactionTemplate;

  public GoogleSignupService(
      MemberMapper memberMapper,
      MemberOauthMapper memberOauthMapper,
      MemberInputValidator inputValidator,
      GoogleTicketProvider ticketProvider,
      AuthService authService,
      PlatformTransactionManager transactionManager) {
    this.memberMapper = memberMapper;
    this.memberOauthMapper = memberOauthMapper;
    this.inputValidator = inputValidator;
    this.ticketProvider = ticketProvider;
    this.authService = authService;
    this.transactionTemplate = new TransactionTemplate(transactionManager);
  }

  public LoginResult signup(GoogleSignupRequest request) {
    String name = inputValidator.normalizeName(request.name());
    String companyName = inputValidator.normalizeCompanyName(request.companyName());
    GoogleTicket ticket =
        ticketProvider
            .parse(request.ticket(), Purpose.SIGNUP)
            .orElseThrow(() -> new BusinessException(ErrorCode.INVALID_GOOGLE_TICKET));

    MemberInfo member =
        transactionTemplate.execute(status -> saveMember(ticket, name, companyName));
    return authService.issueLogin(member);
  }

  private MemberInfo saveMember(GoogleTicket ticket, String name, String companyName) {
    if (memberMapper.existsByEmail(ticket.email())) {
      throw new BusinessException(ErrorCode.EMAIL_ALREADY_EXISTS);
    }
    if (memberOauthMapper.existsByGoogleSub(ticket.sub())) {
      throw new BusinessException(ErrorCode.GOOGLE_ACCOUNT_CONFLICT);
    }

    GeneratedId companyId = new GeneratedId();
    memberMapper.insertCompany(companyName, companyId);
    GeneratedId memberId = new GeneratedId();
    try {
      memberMapper.insertMember(companyId.getId(), ticket.email(), null, name, memberId);
    } catch (DuplicateKeyException e) {
      throw new BusinessException(ErrorCode.EMAIL_ALREADY_EXISTS);
    }
    try {
      memberOauthMapper.insertGoogle(memberId.getId(), ticket.sub());
    } catch (DuplicateKeyException e) {
      throw new BusinessException(ErrorCode.GOOGLE_ACCOUNT_CONFLICT);
    }
    return new MemberInfo(
        memberId.getId(), name, ticket.email(), "OWNER", companyId.getId(), companyName, false);
  }
}
