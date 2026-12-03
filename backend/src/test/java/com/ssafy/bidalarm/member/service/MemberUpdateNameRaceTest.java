package com.ssafy.bidalarm.member.service;

import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.ssafy.bidalarm.global.exception.BusinessException;
import com.ssafy.bidalarm.global.exception.ErrorCode;
import com.ssafy.bidalarm.member.dto.MemberInfo;
import com.ssafy.bidalarm.member.mapper.MemberMapper;
import jakarta.validation.Validation;
import java.lang.reflect.Proxy;
import org.junit.jupiter.api.Test;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;

/**
 * FR-USER-05.2 #255 리뷰: 회원 확인(ACTIVE) 뒤 저장 전에 같은 회원이 탈퇴하면 저장이 0행이다. 그때 200이 아니라 401이어야 한다 (정한 것 9번,
 * 05.5 「바뀐 행 0이면 401」과 같게). Spring·DB 없는 단위 테스트.
 */
class MemberUpdateNameRaceTest {

  /** 확인 때는 ACTIVE 회원을 돌려주고, 이름 저장은 0행(그사이 탈퇴)인 가짜 매퍼. */
  private static MemberMapper withdrawnBetweenCheckAndUpdate() {
    return (MemberMapper)
        Proxy.newProxyInstance(
            MemberMapper.class.getClassLoader(),
            new Class<?>[] {MemberMapper.class},
            (proxy, method, args) ->
                switch (method.getName()) {
                  case "findActiveInfoById" ->
                      new MemberInfo(1L, "김철수", "kim@a.com", "OWNER", 10L, "가나다건설", false);
                  case "updateName" -> 0;
                  default -> throw new UnsupportedOperationException(method.getName());
                });
  }

  // 리뷰 반영 1
  @Test
  void 확인과_저장_사이에_탈퇴해_저장이_0행이면_401이다() {
    // Given 확인 뒤 저장 전에 탈퇴한 회원
    MemberService service =
        new MemberService(
            withdrawnBetweenCheckAndUpdate(),
            new MemberInputValidator(Validation.buildDefaultValidatorFactory().getValidator()),
            new BCryptPasswordEncoder());

    // When / Then
    assertThatThrownBy(() -> service.updateName(1L, "홍길순"))
        .isInstanceOfSatisfying(
            BusinessException.class,
            e ->
                org.assertj.core.api.Assertions.assertThat(e.getErrorCode())
                    .isEqualTo(ErrorCode.UNAUTHORIZED));
  }
}
