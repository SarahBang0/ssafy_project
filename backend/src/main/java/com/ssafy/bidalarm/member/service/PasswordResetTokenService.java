package com.ssafy.bidalarm.member.service;

import com.ssafy.bidalarm.member.mapper.PasswordResetTokenMapper;
import java.time.Clock;
import java.time.LocalDateTime;
import java.util.Optional;
import org.springframework.stereotype.Service;

/** 비밀번호 재설정 토큰 발급·조회. FR-USER-08.1 */
@Service
public class PasswordResetTokenService {

  private final PasswordResetTokenMapper mapper;
  private final Clock clock;

  public PasswordResetTokenService(PasswordResetTokenMapper mapper, Clock clock) {
    this.mapper = mapper;
    this.clock = clock;
  }

  /** 새 토큰을 발급해 원문을 돌려준다. */
  public String issue(long memberId) {
    throw new UnsupportedOperationException("FR-USER-08.1 미구현");
  }

  /** 원문이 유효(존재·만료 전)하면 회원 id. */
  public Optional<Long> findMemberId(String token) {
    throw new UnsupportedOperationException("FR-USER-08.1 미구현");
  }

  /** 그 회원의 마지막 발급 시각. */
  public Optional<LocalDateTime> findLastIssuedAt(long memberId) {
    throw new UnsupportedOperationException("FR-USER-08.1 미구현");
  }
}
