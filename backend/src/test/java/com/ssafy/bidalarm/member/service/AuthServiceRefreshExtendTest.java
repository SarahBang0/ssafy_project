package com.ssafy.bidalarm.member.service;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import com.ssafy.bidalarm.global.auth.AccessTokenProvider;
import com.ssafy.bidalarm.global.auth.RefreshTokenProvider;
import com.ssafy.bidalarm.global.exception.BusinessException;
import com.ssafy.bidalarm.global.exception.ErrorCode;
import com.ssafy.bidalarm.member.dto.MemberRow;
import com.ssafy.bidalarm.member.mapper.MemberMapper;
import com.ssafy.bidalarm.notification.service.MemberJoinNotifier;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import org.junit.jupiter.api.Test;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.transaction.PlatformTransactionManager;

/** FR-USER-02.14 케이스 6: 행을 찾은 뒤 만료 미루기 UPDATE가 0행이면 401. */
class AuthServiceRefreshExtendTest {

  private static final ZoneId KST = ZoneId.of("Asia/Seoul");

  @Test
  void 만료_미루기_UPDATE가_0행이면_401_UNAUTHORIZED이다() {
    // Given 행·회원은 찾았지만 그사이 로그아웃·비밀번호 변경·탈퇴로 UPDATE가 0행
    Clock clock = Clock.fixed(Instant.parse("2026-12-14T02:00:00Z"), KST); // KST 11:00
    MemberMapper mapper = mock(MemberMapper.class);
    MemberRow member =
        new MemberRow(1, 10, "name@company.com", "hash", "홍길동", "OWNER", "ACTIVE", "가나다건설", false);
    when(mapper.findByValidRefreshHash(anyString(), any())).thenReturn(member);
    when(mapper.findValidRefreshCreatedAt(anyString(), any()))
        .thenReturn(LocalDateTime.of(2026, 12, 14, 10, 0, 0));
    when(mapper.extendRefreshToken(anyString(), any(), any())).thenReturn(0);
    AuthService service =
        new AuthService(
            mapper,
            mock(PasswordEncoder.class),
            new AccessTokenProvider("unit-test-secret-unit-test-secret-1234", clock),
            new RefreshTokenProvider(clock),
            null,
            mock(RefreshTokenService.class),
            clock,
            mock(PlatformTransactionManager.class),
            mock(MemberJoinNotifier.class));

    // When / Then
    assertThatThrownBy(() -> service.refresh("raw-token"))
        .isInstanceOfSatisfying(
            BusinessException.class,
            e ->
                org.assertj.core.api.Assertions.assertThat(e.getErrorCode())
                    .isEqualTo(ErrorCode.UNAUTHORIZED));
  }
}
