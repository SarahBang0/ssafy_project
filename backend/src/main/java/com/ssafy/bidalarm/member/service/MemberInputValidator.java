package com.ssafy.bidalarm.member.service;

import com.ssafy.bidalarm.global.exception.BusinessException;
import com.ssafy.bidalarm.global.exception.ErrorCode;
import com.ssafy.bidalarm.member.dto.SignupInput;
import com.ssafy.bidalarm.member.dto.SignupKind;
import com.ssafy.bidalarm.member.dto.SignupRoute;
import jakarta.validation.Validator;
import jakarta.validation.constraints.Email;
import java.util.Locale;
import org.springframework.stereotype.Component;

/** 가입·로그인 입력 규칙 한 곳. FR-USER-01.1 */
@Component
public class MemberInputValidator {

  private record EmailHolder(@Email String email) {}

  private static final String EMAIL_MSG = "이메일 형식이 올바르지 않아요";
  private static final String PASSWORD_MSG = "비밀번호는 8~64자, 영문과 숫자를 포함해야 해요";
  private static final String NAME_MSG = "이름은 1~50자로 입력해 주세요";
  private static final String COMPANY_MSG = "회사명은 1~100자로 입력해 주세요";

  private static final String TYPE_MSG = "회원 종류가 올바르지 않아요";
  private static final String ONE_OF_MSG = "회사명이나 초대 코드 중 하나만 입력해 주세요";
  private static final String PERSONAL_CODE_MSG = "개인 회원은 초대 코드를 쓸 수 없어요";

  private final Validator validator;

  public MemberInputValidator(Validator validator) {
    this.validator = validator;
  }

  public String normalizeEmail(String raw) {
    if (raw == null || raw.isBlank()) {
      throw invalid(EMAIL_MSG);
    }
    String email = raw.strip();
    if (!validator.validate(new EmailHolder(email)).isEmpty()) {
      throw invalid(EMAIL_MSG);
    }
    email = email.toLowerCase(Locale.ROOT);
    if (email.codePointCount(0, email.length()) > 100) {
      throw invalid(EMAIL_MSG);
    }
    return email;
  }

  public String validatePassword(String raw) {
    if (raw == null || raw.length() < 8 || raw.length() > 64) {
      throw invalid(PASSWORD_MSG);
    }
    boolean letter = false;
    boolean digit = false;
    for (int i = 0; i < raw.length(); i++) {
      char c = raw.charAt(i);
      if (c < 0x20 || c > 0x7E) {
        throw invalid(PASSWORD_MSG);
      }
      if ((c >= 'a' && c <= 'z') || (c >= 'A' && c <= 'Z')) {
        letter = true;
      } else if (c >= '0' && c <= '9') {
        digit = true;
      }
    }
    if (!letter || !digit) {
      throw invalid(PASSWORD_MSG);
    }
    return raw;
  }

  public String normalizeName(String raw) {
    return stripWithin(raw, 50, NAME_MSG);
  }

  public String normalizeCompanyName(String raw) {
    return stripWithin(raw, 100, COMPANY_MSG);
  }

  public SignupInput validateSignup(
      String email, String password, String name, String companyName) {
    String e = normalizeEmail(email);
    String p = validatePassword(password);
    String n = normalizeName(name);
    String c = normalizeCompanyName(companyName);
    return new SignupInput(e, p, n, c);
  }

  public SignupRoute validateSignupRoute(
      String email,
      String password,
      String name,
      String memberType,
      String companyName,
      String inviteCode) {
    String e = normalizeEmail(email);
    String p = validatePassword(password);
    SignupRoute r = validateRoute(name, memberType, companyName, inviteCode);
    return new SignupRoute(e, p, r.name(), r.kind(), r.companyName(), r.inviteCode());
  }

  /** 이메일·비밀번호 없이 이름과 세 갈래만 본다 (소셜 가입 공용). email·password는 null. */
  public SignupRoute validateRoute(
      String name, String memberType, String companyName, String inviteCode) {
    String e = null;
    String p = null;
    String n = normalizeName(name);
    boolean personal;
    if (memberType == null || memberType.isEmpty() || "COMPANY".equals(memberType)) {
      personal = false;
    } else if ("PERSONAL".equals(memberType)) {
      personal = true;
    } else {
      throw invalid(TYPE_MSG);
    }
    boolean hasCompany = companyName != null && !companyName.isBlank();
    boolean hasCode = inviteCode != null && !inviteCode.isBlank();
    if (personal) {
      if (hasCode) {
        throw invalid(PERSONAL_CODE_MSG);
      }
      String c = hasCompany ? normalizeCompanyName(companyName) : n;
      return new SignupRoute(e, p, n, SignupKind.PERSONAL, c, null);
    }
    if (!hasCode && companyName != null && companyName.isBlank()) {
      throw invalid(COMPANY_MSG);
    }
    if (hasCompany == hasCode) {
      throw invalid(ONE_OF_MSG);
    }
    if (hasCode) {
      String code = inviteCode.strip().toUpperCase(Locale.ROOT);
      return new SignupRoute(e, p, n, SignupKind.COMPANY_JOIN, null, code);
    }
    return new SignupRoute(
        e, p, n, SignupKind.COMPANY_NEW, normalizeCompanyName(companyName), null);
  }

  private String stripWithin(String raw, int max, String message) {
    if (raw == null) {
      throw invalid(message);
    }
    String value = raw.strip();
    int length = value.codePointCount(0, value.length());
    if (length < 1 || length > max) {
      throw invalid(message);
    }
    return value;
  }

  private BusinessException invalid(String message) {
    return new BusinessException(ErrorCode.INVALID_INPUT, message);
  }
}
