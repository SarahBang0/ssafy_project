package com.ssafy.bidalarm.member.service;

import com.ssafy.bidalarm.global.auth.GoogleTicket;
import com.ssafy.bidalarm.global.auth.GoogleTicketProvider;
import com.ssafy.bidalarm.global.auth.GoogleTicketProvider.Purpose;
import com.ssafy.bidalarm.global.exception.BusinessException;
import com.ssafy.bidalarm.global.exception.ErrorCode;
import com.ssafy.bidalarm.member.dto.GoogleLinkRequest;
import com.ssafy.bidalarm.member.dto.MemberRow;
import com.ssafy.bidalarm.member.mapper.MemberMapper;
import com.ssafy.bidalarm.member.mapper.MemberOauthMapper;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

/** 이미 가입한 회원에 구글 잇기. 저장은 한 트랜잭션, 토큰 발급은 커밋 뒤. FR-USER-10.4 */
@Service
public class GoogleLinkService {

  /** 회원이 없거나 비밀번호가 없을 때도 BCrypt 비교를 한 번 하도록 쓰는 고정 해시 (D-56). */
  private static final String DUMMY_HASH =
      "$2a$10$N9qo8uLOickgx2ZMRZoMyeIjZAgcfl7p92ldGxad68LJZdL17lhWy";

  private final MemberMapper memberMapper;
  private final MemberOauthMapper memberOauthMapper;
  private final GoogleTicketProvider ticketProvider;
  private final PasswordEncoder passwordEncoder;
  private final AuthService authService;
  private final TransactionTemplate transactionTemplate;

  public GoogleLinkService(
      MemberMapper memberMapper,
      MemberOauthMapper memberOauthMapper,
      GoogleTicketProvider ticketProvider,
      PasswordEncoder passwordEncoder,
      AuthService authService,
      PlatformTransactionManager transactionManager) {
    this.memberMapper = memberMapper;
    this.memberOauthMapper = memberOauthMapper;
    this.ticketProvider = ticketProvider;
    this.passwordEncoder = passwordEncoder;
    this.authService = authService;
    this.transactionTemplate = new TransactionTemplate(transactionManager);
  }

  public LoginResult link(GoogleLinkRequest request) {
    if (request == null || request.password() == null || request.password().isBlank()) {
      throw new BusinessException(ErrorCode.INVALID_INPUT);
    }
    GoogleTicket ticket =
        ticketProvider
            .parse(request.ticket(), Purpose.LINK)
            .orElseThrow(() -> new BusinessException(ErrorCode.INVALID_GOOGLE_TICKET));

    MemberRow member = memberMapper.findByEmail(ticket.email());
    String hash = member == null ? null : member.passwordHash();
    boolean matches = passwordEncoder.matches(request.password(), hash == null ? DUMMY_HASH : hash);
    if (member == null || hash == null || !matches || !"ACTIVE".equals(member.status())) {
      throw new BusinessException(ErrorCode.INVALID_CREDENTIALS);
    }

    transactionTemplate.executeWithoutResult(status -> saveLink(member.id(), ticket.sub()));
    return authService.issueLogin(authService.toMemberInfo(member));
  }

  private void saveLink(long memberId, String sub) {
    if (memberOauthMapper.existsGoogleByMemberId(memberId)
        || memberOauthMapper.existsByGoogleSub(sub)) {
      throw new BusinessException(ErrorCode.GOOGLE_ACCOUNT_CONFLICT);
    }
    try {
      if (memberOauthMapper.insertGoogleIfActive(memberId, sub) == 0) {
        throw new BusinessException(ErrorCode.INVALID_CREDENTIALS);
      }
    } catch (DuplicateKeyException e) {
      throw new BusinessException(ErrorCode.GOOGLE_ACCOUNT_CONFLICT);
    }
  }
}
