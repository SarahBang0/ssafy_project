package com.ssafy.bidalarm.member.service;

import com.ssafy.bidalarm.global.auth.AccessTokenProvider;
import com.ssafy.bidalarm.global.auth.IssuedToken;
import com.ssafy.bidalarm.global.auth.RefreshTokenProvider;
import com.ssafy.bidalarm.global.exception.BusinessException;
import com.ssafy.bidalarm.global.exception.ErrorCode;
import com.ssafy.bidalarm.member.dto.EmailCheckResponse;
import com.ssafy.bidalarm.member.dto.GeneratedId;
import com.ssafy.bidalarm.member.dto.LoginRequest;
import com.ssafy.bidalarm.member.dto.LoginResponse;
import com.ssafy.bidalarm.member.dto.MemberInfo;
import com.ssafy.bidalarm.member.dto.MemberRow;
import com.ssafy.bidalarm.member.dto.SignupRequest;
import com.ssafy.bidalarm.member.dto.SignupRoute;
import com.ssafy.bidalarm.member.mapper.MemberMapper;
import com.ssafy.bidalarm.notification.service.MemberJoinNotifier;
import java.time.Clock;
import java.time.LocalDateTime;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

/** 로그인·재발급·가입·이메일 중복 확인. FR-USER-02.2 · 02.4 · 01.2~01.4 */
@Service
public class AuthService {

  private static final Logger log = LoggerFactory.getLogger(AuthService.class);

  /** 회원이 없을 때도 BCrypt 비교를 한 번 하도록 쓰는 고정 해시 (D-56). */
  private static final String DUMMY_HASH =
      "$2a$10$N9qo8uLOickgx2ZMRZoMyeIjZAgcfl7p92ldGxad68LJZdL17lhWy";

  private final MemberMapper memberMapper;
  private final PasswordEncoder passwordEncoder;
  private final AccessTokenProvider accessTokenProvider;
  private final RefreshTokenProvider refreshTokenProvider;
  private final MemberInputValidator inputValidator;
  private final RefreshTokenService refreshTokenService;
  private final Clock clock;
  private final TransactionTemplate transactionTemplate;
  private final MemberJoinNotifier memberJoinNotifier;

  public AuthService(
      MemberMapper memberMapper,
      PasswordEncoder passwordEncoder,
      AccessTokenProvider accessTokenProvider,
      RefreshTokenProvider refreshTokenProvider,
      MemberInputValidator inputValidator,
      RefreshTokenService refreshTokenService,
      Clock clock,
      PlatformTransactionManager transactionManager,
      MemberJoinNotifier memberJoinNotifier) {
    this.memberMapper = memberMapper;
    this.passwordEncoder = passwordEncoder;
    this.accessTokenProvider = accessTokenProvider;
    this.refreshTokenProvider = refreshTokenProvider;
    this.inputValidator = inputValidator;
    this.refreshTokenService = refreshTokenService;
    this.clock = clock;
    this.transactionTemplate = new TransactionTemplate(transactionManager);
    this.memberJoinNotifier = memberJoinNotifier;
  }

  public LoginResult login(LoginRequest request) {
    String email = inputValidator.normalizeEmail(request.email());
    String password = request.password();
    if (password == null || password.isBlank()) {
      throw new BusinessException(ErrorCode.INVALID_INPUT);
    }

    MemberRow member = memberMapper.findByEmail(email);
    String hash =
        member == null || member.passwordHash() == null ? DUMMY_HASH : member.passwordHash();
    boolean matches = passwordEncoder.matches(password, hash);
    if (member == null
        || member.passwordHash() == null
        || !matches
        || !"ACTIVE".equals(member.status())) {
      throw new BusinessException(ErrorCode.INVALID_CREDENTIALS);
    }

    return issueLogin(toMemberInfo(member));
  }

  /** 가입 후 바로 로그인. 저장은 한 트랜잭션, 토큰 발급은 커밋 뒤. FR-USER-01.3 · FR-USER-01.4 */
  public LoginResult signup(SignupRequest request) {
    MemberInfo member = transactionTemplate.execute(status -> saveMember(request));
    notifyJoined(member);
    return issueLogin(member);
  }

  /** 초대 코드로 합류한 경우(MEMBER)만 대표에게 알린다. 실패해도 가입은 성공. FR-USER-07.21 */
  void notifyJoined(MemberInfo member) {
    if (!"MEMBER".equals(member.role())) {
      return;
    }
    try {
      memberJoinNotifier.notifyJoined(member.companyId(), member.id());
    } catch (RuntimeException e) {
      log.warn(
          "합류 알림 실패 {} companyId={} memberId={}",
          e.getClass().getSimpleName(),
          member.companyId(),
          member.id());
    }
  }

  private MemberInfo saveMember(SignupRequest request) {
    SignupRoute route =
        inputValidator.validateSignupRoute(
            request.email(),
            request.password(),
            request.name(),
            request.memberType(),
            request.companyName(),
            request.inviteCode());
    if (memberMapper.existsByEmail(route.email())) {
      throw new BusinessException(ErrorCode.EMAIL_ALREADY_EXISTS);
    }

    SignupCompany.Result company = SignupCompany.resolve(memberMapper, route);
    long companyId = company.companyId();
    String companyName = company.companyName();
    String role = company.role();
    String memberType = company.memberType();
    GeneratedId memberId = new GeneratedId();
    try {
      memberMapper.insertMemberWithRole(
          companyId,
          route.email(),
          passwordEncoder.encode(route.password()),
          route.name(),
          role,
          memberType,
          memberId);
    } catch (DuplicateKeyException e) {
      // 동시 가입으로 UK가 먼저 막은 경우. RuntimeException이라 트랜잭션이 롤백된다.
      throw new BusinessException(ErrorCode.EMAIL_ALREADY_EXISTS);
    }
    return new MemberInfo(
        memberId.getId(), route.name(), route.email(), role, companyId, companyName, false);
  }

  LoginResult issueLogin(MemberInfo member) {
    IssuedToken access = accessTokenProvider.issue(member.id(), member.companyId(), member.role());
    IssuedToken refresh = refreshTokenService.issue(member.id());
    return new LoginResult(new LoginResponse(access.token(), member), refresh);
  }

  /** 이메일 중복 확인. FR-USER-01.2 */
  public EmailCheckResponse checkEmail(String raw) {
    String email = inputValidator.normalizeEmail(raw);
    return new EmailCheckResponse(!memberMapper.existsByEmail(email));
  }

  /** 재발급. FR-USER-02.4 */
  public LoginResult refresh(String refreshToken) {
    if (refreshToken == null || refreshToken.isEmpty()) {
      throw new BusinessException(ErrorCode.UNAUTHORIZED);
    }
    String hash = refreshTokenProvider.hash(refreshToken);
    LocalDateTime now = LocalDateTime.now(clock);
    MemberRow member = memberMapper.findByValidRefreshHash(hash, now);
    if (member == null || !"ACTIVE".equals(member.status())) {
      throw new BusinessException(ErrorCode.UNAUTHORIZED);
    }
    LocalDateTime createdAt = memberMapper.findValidRefreshCreatedAt(hash, now);
    if (createdAt == null) {
      throw new BusinessException(ErrorCode.UNAUTHORIZED);
    }
    LocalDateTime slidingExpiresAt = now.plus(RefreshTokenProvider.TTL);
    LocalDateTime absoluteLimit = createdAt.plus(RefreshTokenProvider.MAX_LIFETIME);
    LocalDateTime newExpiresAt =
        slidingExpiresAt.isBefore(absoluteLimit) ? slidingExpiresAt : absoluteLimit;
    if (memberMapper.extendRefreshToken(hash, newExpiresAt, now) == 0) {
      throw new BusinessException(ErrorCode.UNAUTHORIZED);
    }
    IssuedToken access = accessTokenProvider.issue(member.id(), member.companyId(), member.role());
    IssuedToken extended =
        new IssuedToken(refreshToken, newExpiresAt.atZone(clock.getZone()).toInstant());
    return new LoginResult(new LoginResponse(access.token(), toMemberInfo(member)), extended);
  }

  /** 로그아웃: 쿠키가 있으면 그 Refresh 행만 삭제한다. FR-USER-02.5 */
  public void logout(String refreshToken) {
    if (refreshToken == null || refreshToken.isEmpty()) {
      return;
    }
    memberMapper.deleteRefreshToken(refreshTokenProvider.hash(refreshToken));
  }

  MemberInfo toMemberInfo(MemberRow member) {
    return new MemberInfo(
        member.id(),
        member.name(),
        member.email(),
        member.role(),
        member.companyId(),
        member.companyName(),
        member.admin());
  }
}
