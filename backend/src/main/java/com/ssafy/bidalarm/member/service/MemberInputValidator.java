package com.ssafy.bidalarm.member.service;

import com.ssafy.bidalarm.member.dto.SignupInput;
import jakarta.validation.Validator;
import org.springframework.stereotype.Component;

/** 가입·로그인 입력 규칙 한 곳. FR-USER-01.1 */
@Component
public class MemberInputValidator {

  private final Validator validator;

  public MemberInputValidator(Validator validator) {
    this.validator = validator;
  }

  public String normalizeEmail(String raw) {
    throw new UnsupportedOperationException();
  }

  public String validatePassword(String raw) {
    throw new UnsupportedOperationException();
  }

  public String normalizeName(String raw) {
    throw new UnsupportedOperationException();
  }

  public String normalizeCompanyName(String raw) {
    throw new UnsupportedOperationException();
  }

  public SignupInput validateSignup(
      String email, String password, String name, String companyName) {
    throw new UnsupportedOperationException();
  }
}
