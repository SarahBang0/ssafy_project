package com.ssafy.bidalarm.member.service;

import com.ssafy.bidalarm.global.auth.IssuedToken;
import com.ssafy.bidalarm.global.auth.RefreshTokenProvider;
import com.ssafy.bidalarm.member.mapper.MemberMapper;
import java.time.Clock;
import java.time.LocalDateTime;
import org.springframework.stereotype.Service;

/** Refresh 토큰 발급·저장과 회원별 전체 삭제. D-63 */
@Service
public class RefreshTokenService {

  private final MemberMapper memberMapper;
  private final RefreshTokenProvider refreshTokenProvider;
  private final Clock clock;

  public RefreshTokenService(
      MemberMapper memberMapper, RefreshTokenProvider refreshTokenProvider, Clock clock) {
    this.memberMapper = memberMapper;
    this.refreshTokenProvider = refreshTokenProvider;
    this.clock = clock;
  }

  public IssuedToken issue(long memberId) {
    IssuedToken refresh = refreshTokenProvider.issue();
    memberMapper.insertRefreshToken(
        memberId,
        refreshTokenProvider.hash(refresh.token()),
        LocalDateTime.ofInstant(refresh.expiresAt(), clock.getZone()),
        LocalDateTime.now(clock));
    return refresh;
  }

  public void deleteAllByMember(long memberId) {
    memberMapper.deleteRefreshTokensByMember(memberId);
  }
}
