package com.ssafy.bidalarm.member.service;

import com.ssafy.bidalarm.global.exception.BusinessException;
import com.ssafy.bidalarm.global.exception.ErrorCode;
import com.ssafy.bidalarm.member.dto.MemberRow;
import com.ssafy.bidalarm.member.mapper.MemberMapper;
import com.ssafy.bidalarm.member.mapper.MemberOauthMapper;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

/** 비밀번호 재설정 요청(08.3)과 새 비밀번호 저장(08.5). 클래스에 @Transactional을 달지 않는다. */
@Service
public class PasswordResetService {

  private final MemberInputValidator inputValidator;
  private final MemberMapper memberMapper;
  private final MemberOauthMapper memberOauthMapper;
  private final PasswordResetTokenService tokenService;
  private final PasswordResetMailer mailer;
  private final PasswordEncoder passwordEncoder;
  private final RefreshTokenService refreshTokenService;
  private final TransactionTemplate transactionTemplate;

  public PasswordResetService(
      MemberInputValidator inputValidator,
      MemberMapper memberMapper,
      MemberOauthMapper memberOauthMapper,
      PasswordResetTokenService tokenService,
      PasswordResetMailer mailer,
      PasswordEncoder passwordEncoder,
      RefreshTokenService refreshTokenService,
      PlatformTransactionManager transactionManager) {
    this.inputValidator = inputValidator;
    this.memberMapper = memberMapper;
    this.memberOauthMapper = memberOauthMapper;
    this.tokenService = tokenService;
    this.mailer = mailer;
    this.passwordEncoder = passwordEncoder;
    this.refreshTokenService = refreshTokenService;
    this.transactionTemplate = new TransactionTemplate(transactionManager);
  }

  /** 트랜잭션으로 묶지 않는다 (발급은 트랜잭션 밖, 메일 발송 동안 DB 연결을 잡지 않음). */
  public void request(String email) {
    String normalized = inputValidator.normalizeEmail(email);
    MemberRow member = memberMapper.findByEmail(normalized);
    if (member == null) {
      throw new BusinessException(ErrorCode.EMAIL_NOT_REGISTERED);
    }
    String token;
    try {
      token = tokenService.issue(member.id());
    } catch (DuplicateKeyException e) {
      throw new BusinessException(ErrorCode.TOO_MANY_REQUESTS);
    }
    if ("ACTIVE".equals(member.status())) {
      try {
        if (member.passwordHash() == null) {
          if ("NAVER".equals(memberOauthMapper.findProviderByMemberId(member.id()))) {
            mailer.sendNaverGuide(member.email());
          } else {
            mailer.sendGoogleGuide(member.email());
          }
        } else {
          mailer.send(member.email(), token);
        }
      } catch (BusinessException e) {
        tokenService.delete(token);
        throw e;
      }
    }
  }

  /** 새 비밀번호 저장. 토큰 삭제 → 비밀번호 변경 → 모든 Refresh 삭제를 한 트랜잭션으로. FR-USER-08.5 */
  public void confirm(String token, String newPassword) {
    inputValidator.validatePassword(newPassword);
    Long memberId =
        tokenService
            .findMemberId(token)
            .orElseThrow(() -> new BusinessException(ErrorCode.INVALID_RESET_TOKEN));
    String currentHash = memberMapper.findActivePasswordHashById(memberId);
    if (currentHash == null) {
      throw new BusinessException(ErrorCode.INVALID_RESET_TOKEN);
    }
    if (passwordEncoder.matches(newPassword, currentHash)) {
      throw new BusinessException(ErrorCode.INVALID_INPUT, "이전과 다른 비밀번호를 입력해 주세요");
    }
    String newHash = passwordEncoder.encode(newPassword);
    transactionTemplate.executeWithoutResult(
        status -> {
          if (tokenService.delete(token) == 0) {
            throw new BusinessException(ErrorCode.INVALID_RESET_TOKEN);
          }
          if (memberMapper.updatePasswordHash(memberId, newHash) == 0) {
            throw new BusinessException(ErrorCode.INVALID_RESET_TOKEN);
          }
          refreshTokenService.deleteAllByMember(memberId);
        });
  }
}
