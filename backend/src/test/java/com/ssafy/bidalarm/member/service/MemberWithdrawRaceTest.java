package com.ssafy.bidalarm.member.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.ssafy.bidalarm.global.exception.BusinessException;
import com.ssafy.bidalarm.global.exception.ErrorCode;
import com.ssafy.bidalarm.member.mapper.MemberMapper;
import jakarta.validation.Validation;
import java.lang.reflect.Proxy;
import java.time.Clock;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.TransactionStatus;
import org.springframework.transaction.support.SimpleTransactionStatus;

/**
 * FR-USER-05.5 케이스 10: 비밀번호 확인 땐 ACTIVE였는데 INACTIVE 전환이 0행이면 401이고 Refresh 삭제는 부르지 않는다. Spring·DB
 * 없는 단위 테스트. Refresh 삭제는 WithdrawService가 부르므로 WithdrawService 단위로 검증한다.
 */
class MemberWithdrawRaceTest {

  /** 확인 때는 ACTIVE 해시, INACTIVE 전환은 0행(그사이 탈퇴). 호출한 메서드 이름을 calls에 남긴다. */
  private static MemberMapper fakeMapper(String hash, List<String> calls) {
    return (MemberMapper)
        Proxy.newProxyInstance(
            MemberMapper.class.getClassLoader(),
            new Class<?>[] {MemberMapper.class},
            (proxy, method, args) -> {
              calls.add(method.getName());
              return switch (method.getName()) {
                case "findActivePasswordHashById" -> hash;
                case "existsOtherActiveMemberOfOwner" -> false; // FR-USER-07.5 구성원 확인 (12/10 지은 승인)
                case "updateStatusInactive" -> 0;
                case "deleteRefreshTokensByMember" -> null;
                default -> throw new UnsupportedOperationException(method.getName());
              };
            });
  }

  private static PlatformTransactionManager noopTransactionManager() {
    return new PlatformTransactionManager() {
      @Override
      public TransactionStatus getTransaction(TransactionDefinition definition) {
        return new SimpleTransactionStatus();
      }

      @Override
      public void commit(TransactionStatus status) {}

      @Override
      public void rollback(TransactionStatus status) {}
    };
  }

  // 10
  @Test
  void 확인과_전환_사이에_탈퇴해_전환이_0행이면_401이고_Refresh_삭제를_부르지_않는다() {
    // Given 확인 뒤 전환 전에 탈퇴한 회원
    PasswordEncoder encoder = new BCryptPasswordEncoder();
    List<String> calls = new ArrayList<>();
    MemberMapper mapper = fakeMapper(encoder.encode("abcd1234"), calls);
    MemberService memberService =
        new MemberService(
            mapper,
            new MemberInputValidator(Validation.buildDefaultValidatorFactory().getValidator()),
            encoder);
    WithdrawService service =
        new WithdrawService(
            memberService,
            new RefreshTokenService(mapper, null, null),
            noopTransactionManager(),
            Clock.system(ZoneId.of("Asia/Seoul")));

    // When / Then
    assertThatThrownBy(() -> service.withdraw(1L, "abcd1234"))
        .isInstanceOfSatisfying(
            BusinessException.class,
            e -> assertThat(e.getErrorCode()).isEqualTo(ErrorCode.UNAUTHORIZED));
    assertThat(calls).doesNotContain("deleteRefreshTokensByMember");
  }
}
