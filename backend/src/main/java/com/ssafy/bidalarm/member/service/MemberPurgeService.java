package com.ssafy.bidalarm.member.service;

import com.ssafy.bidalarm.member.mapper.MemberMapper;
import com.ssafy.bidalarm.member.mapper.PasswordResetTokenMapper;
import java.time.Clock;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;

/** 탈퇴 30일 지난 회원의 이메일·이름·비밀번호 해시와 토큰 행을 지운다. FR-USER-09.3 (빈 껍데기) */
@Service
public class MemberPurgeService {

  private final MemberMapper memberMapper;
  private final RefreshTokenService refreshTokenService;
  private final PasswordResetTokenMapper passwordResetTokenMapper;
  private final PlatformTransactionManager transactionManager;
  private final Clock clock;

  public MemberPurgeService(
      MemberMapper memberMapper,
      RefreshTokenService refreshTokenService,
      PasswordResetTokenMapper passwordResetTokenMapper,
      PlatformTransactionManager transactionManager,
      Clock clock) {
    this.memberMapper = memberMapper;
    this.refreshTokenService = refreshTokenService;
    this.passwordResetTokenMapper = passwordResetTokenMapper;
    this.transactionManager = transactionManager;
    this.clock = clock;
  }

  /** 지운 회원 수. */
  public int purge() {
    throw new UnsupportedOperationException("FR-USER-09.3 미구현");
  }
}
