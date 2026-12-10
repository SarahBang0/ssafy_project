package com.ssafy.bidalarm.member.service;

import com.ssafy.bidalarm.global.exception.BusinessException;
import com.ssafy.bidalarm.global.exception.ErrorCode;
import com.ssafy.bidalarm.member.dto.MemberInfo;
import com.ssafy.bidalarm.member.dto.MemberMeInfo;
import com.ssafy.bidalarm.member.mapper.MemberMapper;
import java.time.LocalDate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

/** 내 정보 조회. FR-USER-05.1 */
@Service
public class MemberService {

  private final MemberMapper memberMapper;
  private final MemberInputValidator validator;
  private final PasswordEncoder passwordEncoder;

  public MemberService(
      MemberMapper memberMapper, MemberInputValidator validator, PasswordEncoder passwordEncoder) {
    this.memberMapper = memberMapper;
    this.validator = validator;
    this.passwordEncoder = passwordEncoder;
  }

  /** 탈퇴(비밀번호 확인 + INACTIVE 전환). FR-USER-05.5 */
  public void withdraw(long memberId, String password, String email, LocalDate withdrawnOn) {
    String hash = memberMapper.findActivePasswordHashById(memberId);
    if (hash == null) {
      // 비밀번호 없는 ACTIVE 회원은 가입 이메일로 확인한다 (FR-USER-10.5)
      String memberEmail = requireActiveEmail(memberId);
      if (!sameEmail(email, memberEmail)) {
        throw new BusinessException(ErrorCode.EMAIL_MISMATCH);
      }
    } else if (password == null || !passwordEncoder.matches(password, hash)) {
      throw new BusinessException(ErrorCode.INVALID_CURRENT_PASSWORD);
    }
    if (memberMapper.existsOtherActiveMemberOfOwner(memberId)) {
      throw new BusinessException(ErrorCode.OWNER_HAS_MEMBERS);
    }
    if (memberMapper.updateStatusInactive(memberId, withdrawnOn) == 0) {
      throw new BusinessException(ErrorCode.UNAUTHORIZED);
    }
  }

  /** 비밀번호 변경. FR-USER-05.3 */
  public void changePassword(long memberId, String currentPassword, String newPassword) {
    String hash = memberMapper.findActivePasswordHashById(memberId);
    if (hash == null) {
      // 회원 없음·탈퇴 401 → 새 비밀번호 규칙 400 → 비밀번호 없는 회원은 바꿀 현재 비밀번호가 없음 400 (FR-USER-10.5)
      requireActiveEmail(memberId);
      validator.validatePassword(newPassword);
      throw new BusinessException(ErrorCode.INVALID_CURRENT_PASSWORD);
    }
    validator.validatePassword(newPassword);
    if (currentPassword == null || !passwordEncoder.matches(currentPassword, hash)) {
      throw new BusinessException(ErrorCode.INVALID_CURRENT_PASSWORD);
    }
    if (newPassword.equals(currentPassword)) {
      throw new BusinessException(ErrorCode.INVALID_INPUT, "현재 비밀번호와 다른 비밀번호를 입력해 주세요");
    }
    if (memberMapper.updatePasswordHash(memberId, passwordEncoder.encode(newPassword)) == 0) {
      throw new BusinessException(ErrorCode.UNAUTHORIZED);
    }
  }

  private String requireActiveEmail(long memberId) {
    String memberEmail = memberMapper.findActiveEmailById(memberId);
    if (memberEmail == null) {
      throw new BusinessException(ErrorCode.UNAUTHORIZED);
    }
    return memberEmail;
  }

  private boolean sameEmail(String requested, String memberEmail) {
    if (requested == null) {
      return false;
    }
    try {
      return validator.normalizeEmail(requested).equals(memberEmail);
    } catch (BusinessException e) {
      return false;
    }
  }

  /** 내 정보 + 비밀번호 유무. FR-USER-10.5 */
  public MemberMeInfo getMyProfile(long memberId) {
    MemberInfo m = getMyInfo(memberId);
    boolean hasPassword = memberMapper.findActivePasswordHashById(memberId) != null;
    return new MemberMeInfo(
        m.id(),
        m.name(),
        m.email(),
        m.role(),
        m.companyId(),
        m.companyName(),
        m.admin(),
        hasPassword,
        memberMapper.findActiveMemberTypeById(memberId));
  }

  public MemberInfo getMyInfo(long memberId) {
    MemberInfo member = memberMapper.findActiveInfoById(memberId);
    if (member == null) {
      throw new BusinessException(ErrorCode.UNAUTHORIZED);
    }
    return member;
  }

  public MemberInfo updateName(long memberId, String name) {
    MemberInfo member = getMyInfo(memberId);
    String normalized = validator.normalizeName(name);
    if (memberMapper.updateName(memberId, normalized) == 0) {
      // 확인 뒤 저장 전에 탈퇴했다 (정한 것 9번)
      throw new BusinessException(ErrorCode.UNAUTHORIZED);
    }
    return new MemberInfo(
        member.id(),
        normalized,
        member.email(),
        member.role(),
        member.companyId(),
        member.companyName(),
        member.admin());
  }
}
