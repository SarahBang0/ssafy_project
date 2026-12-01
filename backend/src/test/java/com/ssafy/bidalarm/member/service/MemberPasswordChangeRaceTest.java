package com.ssafy.bidalarm.member.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.ssafy.bidalarm.global.exception.BusinessException;
import com.ssafy.bidalarm.global.exception.ErrorCode;
import com.ssafy.bidalarm.member.mapper.MemberMapper;
import jakarta.validation.Validation;
import java.lang.reflect.Proxy;
import org.junit.jupiter.api.Test;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;

/**
 * FR-USER-05.3 케이스 9: 비밀번호 확인 땐 ACTIVE였는데 저장 전에 탈퇴해 저장이 0행이면 401이다 (정한 것 9번). Spring·DB 없는 단위 테스트.
 */
class MemberPasswordChangeRaceTest {

  /** 확인 때는 ACTIVE 회원의 해시를 주고, 저장은 0행(그사이 탈퇴)인 가짜 매퍼. */
  private static MemberMapper withdrawnBetweenCheckAndUpdate(String hash) {
    return (MemberMapper)
        Proxy.newProxyInstance(
            MemberMapper.class.getClassLoader(),
            new Class<?>[] {MemberMapper.class},
            (proxy, method, args) ->
                switch (method.getName()) {
                  case "findActivePasswordHashById" -> hash;
                  case "updatePasswordHash" -> 0;
                  default -> throw new UnsupportedOperationException(method.getName());
                });
  }

  // 9
  @Test
  void 확인과_저장_사이에_탈퇴해_저장이_0행이면_401이다() {
    // Given 확인 뒤 저장 전에 탈퇴한 회원
    PasswordEncoder encoder = new BCryptPasswordEncoder();
    MemberService service =
        new MemberService(
            withdrawnBetweenCheckAndUpdate(encoder.encode("abcd1234")),
            new MemberInputValidator(Validation.buildDefaultValidatorFactory().getValidator()),
            encoder);

    // When / Then
    assertThatThrownBy(() -> service.changePassword(1L, "abcd1234", "newpass99"))
        .isInstanceOfSatisfying(
            BusinessException.class,
            e -> assertThat(e.getErrorCode()).isEqualTo(ErrorCode.UNAUTHORIZED));
  }
}
