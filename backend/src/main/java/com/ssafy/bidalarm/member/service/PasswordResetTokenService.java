package com.ssafy.bidalarm.member.service;

import com.ssafy.bidalarm.member.mapper.PasswordResetTokenMapper;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.Clock;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.Base64;
import java.util.HexFormat;
import java.util.Optional;
import org.springframework.stereotype.Service;

/** 비밀번호 재설정 토큰 발급·조회. FR-USER-08.1 */
@Service
public class PasswordResetTokenService {

  private static final int TOKEN_BYTES = 32;
  private static final long VALID_MINUTES = 30;
  private static final long REISSUE_SECONDS = 60;

  private final SecureRandom random = new SecureRandom();
  private final PasswordResetTokenMapper mapper;
  private final Clock clock;

  public PasswordResetTokenService(PasswordResetTokenMapper mapper, Clock clock) {
    this.mapper = mapper;
    this.clock = clock;
  }

  /** 새 토큰을 발급해 원문을 돌려준다. 트랜잭션 안에서 부르지 않는다 (동시 발급이 갭 락에서 교착될 수 있음). */
  public String issue(long memberId) {
    byte[] bytes = new byte[TOKEN_BYTES];
    random.nextBytes(bytes);
    String raw = Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    LocalDateTime createdAt = now();
    LocalDateTime expiresAt = createdAt.plusMinutes(VALID_MINUTES);
    String hash = sha256(raw);
    // 60초가 지난 행만 고친다. 0행이면 행이 없거나 아직 60초 전: 없으면 넣고, 있으면 중복 키 예외.
    if (mapper.update(memberId, hash, expiresAt, createdAt, createdAt.minusSeconds(REISSUE_SECONDS))
        == 0) {
      mapper.insert(memberId, hash, expiresAt, createdAt);
    }
    return raw;
  }

  /** 그 요청의 토큰(원문)만 지운다. 이미 다른 토큰으로 바뀌었으면 아무것도 지우지 않는다. 지운 행 수를 돌려준다. */
  public int delete(String token) {
    return mapper.deleteByHash(sha256(token));
  }

  /** 원문이 유효(존재·만료 전)하면 회원 id. */
  public Optional<Long> findMemberId(String token) {
    if (token == null || token.isEmpty()) {
      return Optional.empty();
    }
    return Optional.ofNullable(mapper.findMemberIdByValidHash(sha256(token), now()));
  }

  /** 그 회원의 마지막 발급 시각. */
  public Optional<LocalDateTime> findLastIssuedAt(long memberId) {
    return Optional.ofNullable(mapper.findCreatedAtByMemberId(memberId));
  }

  private LocalDateTime now() {
    return LocalDateTime.now(clock).truncatedTo(ChronoUnit.SECONDS);
  }

  private static String sha256(String raw) {
    try {
      byte[] digest =
          MessageDigest.getInstance("SHA-256").digest(raw.getBytes(StandardCharsets.UTF_8));
      return HexFormat.of().formatHex(digest);
    } catch (NoSuchAlgorithmException e) {
      throw new IllegalStateException(e);
    }
  }
}
