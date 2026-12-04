package com.ssafy.bidalarm.member.service;

import com.ssafy.bidalarm.member.mapper.MemberMapper;
import com.ssafy.bidalarm.member.mapper.MemberOauthMapper;
import com.ssafy.bidalarm.member.mapper.PasswordResetTokenMapper;
import java.time.Clock;
import java.time.LocalDate;
import java.util.concurrent.atomic.AtomicInteger;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * 탈퇴 30일 지난 회원의 이메일·이름·비밀번호 해시와 토큰 행을 지운다. FR-USER-09.3 <br>
 * 같은 트랜잭션에서 남은 회원이 없는 회사의 회사명·사업자번호도 지운다. FR-USER-09.4 <br>
 * 같은 트랜잭션에서 그 회원의 구글 연결 행도 지운다. FR-USER-10.3
 */
@Service
public class MemberPurgeService {

  private final MemberMapper memberMapper;
  private final RefreshTokenService refreshTokenService;
  private final PasswordResetTokenMapper passwordResetTokenMapper;
  private final MemberOauthMapper memberOauthMapper;
  private final TransactionTemplate transactionTemplate;
  private final Clock clock;

  public MemberPurgeService(
      MemberMapper memberMapper,
      RefreshTokenService refreshTokenService,
      PasswordResetTokenMapper passwordResetTokenMapper,
      MemberOauthMapper memberOauthMapper,
      PlatformTransactionManager transactionManager,
      Clock clock) {
    this.memberMapper = memberMapper;
    this.refreshTokenService = refreshTokenService;
    this.passwordResetTokenMapper = passwordResetTokenMapper;
    this.memberOauthMapper = memberOauthMapper;
    this.transactionTemplate = new TransactionTemplate(transactionManager);
    this.clock = clock;
  }

  /** 지운 회원 수. */
  public int purge() {
    LocalDate withdrawnUntil = LocalDate.now(clock).minusDays(WithdrawService.REJOIN_WAIT_DAYS);
    AtomicInteger purged = new AtomicInteger();
    transactionTemplate.executeWithoutResult(
        status -> {
          for (long id : memberMapper.findPurgeableIds(withdrawnUntil)) {
            if (memberMapper.purge(id, withdrawnUntil) == 1) {
              refreshTokenService.deleteAllByMember(id);
              passwordResetTokenMapper.deleteByMember(id);
              memberOauthMapper.deleteByMember(id);
              purged.incrementAndGet();
            }
          }
          memberMapper.purgeCompanies();
        });
    return purged.get();
  }
}
