package com.ssafy.bidalarm.member.service;

import com.ssafy.bidalarm.global.exception.BusinessException;
import com.ssafy.bidalarm.global.exception.ErrorCode;
import com.ssafy.bidalarm.member.dto.MemberRow;
import com.ssafy.bidalarm.member.mapper.MemberMapper;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;

/** 비밀번호 재설정 요청. FR-USER-08.3 */
@Service
public class PasswordResetService {

  private final MemberInputValidator inputValidator;
  private final MemberMapper memberMapper;
  private final PasswordResetTokenService tokenService;
  private final PasswordResetMailer mailer;

  public PasswordResetService(
      MemberInputValidator inputValidator,
      MemberMapper memberMapper,
      PasswordResetTokenService tokenService,
      PasswordResetMailer mailer) {
    this.inputValidator = inputValidator;
    this.memberMapper = memberMapper;
    this.tokenService = tokenService;
    this.mailer = mailer;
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
        mailer.send(member.email(), token);
      } catch (BusinessException e) {
        tokenService.delete(token);
        throw e;
      }
    }
  }

  /** 새 비밀번호 저장. FR-USER-08.5 (빈 껍데기) */
  public void confirm(String token, String newPassword) {
    throw new UnsupportedOperationException("FR-USER-08.5 미구현");
  }
}
