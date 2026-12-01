package com.ssafy.bidalarm.member.service;

import com.ssafy.bidalarm.global.auth.AccessTokenProvider;
import com.ssafy.bidalarm.global.auth.IssuedToken;
import com.ssafy.bidalarm.global.auth.RefreshTokenProvider;
import com.ssafy.bidalarm.global.exception.BusinessException;
import com.ssafy.bidalarm.global.exception.ErrorCode;
import com.ssafy.bidalarm.member.dto.LoginRequest;
import com.ssafy.bidalarm.member.dto.LoginResponse;
import com.ssafy.bidalarm.member.dto.MemberInfo;
import com.ssafy.bidalarm.member.dto.MemberRow;
import com.ssafy.bidalarm.member.mapper.MemberMapper;
import jakarta.validation.Validator;
import jakarta.validation.constraints.Email;
import java.time.Clock;
import java.time.LocalDateTime;
import java.util.Locale;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

/** 로그인·재발급. FR-USER-02.2 · FR-USER-02.4 */
@Service
public class AuthService {

  /** 회원이 없을 때도 BCrypt 비교를 한 번 하도록 쓰는 고정 해시 (D-56). */
  private static final String DUMMY_HASH =
      "$2a$10$N9qo8uLOickgx2ZMRZoMyeIjZAgcfl7p92ldGxad68LJZdL17lhWy";

  private record EmailHolder(@Email String email) {}

  private final MemberMapper memberMapper;
  private final PasswordEncoder passwordEncoder;
  private final AccessTokenProvider accessTokenProvider;
  private final RefreshTokenProvider refreshTokenProvider;
  private final Validator validator;
  private final Clock clock;

  public AuthService(
      MemberMapper memberMapper,
      PasswordEncoder passwordEncoder,
      AccessTokenProvider accessTokenProvider,
      RefreshTokenProvider refreshTokenProvider,
      Validator validator,
      Clock clock) {
    this.memberMapper = memberMapper;
    this.passwordEncoder = passwordEncoder;
    this.accessTokenProvider = accessTokenProvider;
    this.refreshTokenProvider = refreshTokenProvider;
    this.validator = validator;
    this.clock = clock;
  }

  public LoginResult login(LoginRequest request) {
    String email = normalizeEmail(request.email());
    String password = request.password();
    if (password == null || password.isBlank()) {
      throw new BusinessException(ErrorCode.INVALID_INPUT);
    }

    MemberRow member = memberMapper.findByEmail(email);
    String hash = member == null ? DUMMY_HASH : member.passwordHash();
    boolean matches = passwordEncoder.matches(password, hash);
    if (member == null || !matches || !"ACTIVE".equals(member.status())) {
      throw new BusinessException(ErrorCode.INVALID_CREDENTIALS);
    }

    IssuedToken access = accessTokenProvider.issue(member.id(), member.companyId(), member.role());
    IssuedToken refresh = refreshTokenProvider.issue();
    memberMapper.insertRefreshToken(
        member.id(),
        refreshTokenProvider.hash(refresh.token()),
        LocalDateTime.ofInstant(refresh.expiresAt(), clock.getZone()));

    return new LoginResult(new LoginResponse(access.token(), toMemberInfo(member)), refresh);
  }

  /** 재발급. FR-USER-02.4 */
  public LoginResponse refresh(String refreshToken) {
    if (refreshToken == null || refreshToken.isEmpty()) {
      throw new BusinessException(ErrorCode.UNAUTHORIZED);
    }
    MemberRow member =
        memberMapper.findByValidRefreshHash(
            refreshTokenProvider.hash(refreshToken), LocalDateTime.now(clock));
    if (member == null || !"ACTIVE".equals(member.status())) {
      throw new BusinessException(ErrorCode.UNAUTHORIZED);
    }
    IssuedToken access = accessTokenProvider.issue(member.id(), member.companyId(), member.role());
    return new LoginResponse(access.token(), toMemberInfo(member));
  }

  /** 로그아웃: 쿠키가 있으면 그 Refresh 행만 삭제한다. FR-USER-02.5 */
  public void logout(String refreshToken) {
    if (refreshToken == null || refreshToken.isEmpty()) {
      return;
    }
    memberMapper.deleteRefreshToken(refreshTokenProvider.hash(refreshToken));
  }

  private MemberInfo toMemberInfo(MemberRow member) {
    return new MemberInfo(
        member.id(),
        member.name(),
        member.email(),
        member.role(),
        member.companyId(),
        member.companyName());
  }

  private String normalizeEmail(String raw) {
    if (raw == null || raw.isBlank()) {
      throw new BusinessException(ErrorCode.INVALID_INPUT);
    }
    String email = raw.trim();
    if (!validator.validate(new EmailHolder(email)).isEmpty()) {
      throw new BusinessException(ErrorCode.INVALID_INPUT);
    }
    return email.toLowerCase(Locale.ROOT);
  }
}
