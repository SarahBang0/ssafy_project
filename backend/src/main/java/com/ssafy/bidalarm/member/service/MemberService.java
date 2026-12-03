package com.ssafy.bidalarm.member.service;

import com.ssafy.bidalarm.global.exception.BusinessException;
import com.ssafy.bidalarm.global.exception.ErrorCode;
import com.ssafy.bidalarm.member.dto.MemberInfo;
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
  public void withdraw(long memberId, String password, LocalDate withdrawnOn) {
    String hash = memberMapper.findActivePasswordHashById(memberId);
    if (hash == null) {
      throw new BusinessException(ErrorCode.UNAUTHORIZED);
    }
    if (password == null || !passwordEncoder.matches(password, hash)) {
      throw new BusinessException(ErrorCode.INVALID_CURRENT_PASSWORD);
    }
    if (memberMapper.updateStatusInactive(memberId, withdrawnOn) == 0) {
      throw new BusinessException(ErrorCode.UNAUTHORIZED);
    }
  }

  /** 비밀번호 변경. FR-USER-05.3 */
  public void changePassword(long memberId, String currentPassword, String newPassword) {
    String hash = memberMapper.findActivePasswordHashById(memberId);
    if (hash == null) {
      throw new BusinessException(ErrorCode.UNAUTHORIZED);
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
