package com.ssafy.bidalarm.global.config;

import com.ssafy.bidalarm.global.auth.AccessTokenProvider;
import com.ssafy.bidalarm.global.auth.GoogleTicketProvider;
import com.ssafy.bidalarm.global.auth.NaverTicketProvider;
import com.ssafy.bidalarm.global.auth.RefreshTokenProvider;
import java.time.Clock;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;

/** 토큰 발급·검사 빈. 서명 키가 없으면 앱 시작 때 JwtConfigException으로 실패한다. */
@Configuration
public class AuthConfig {

  @Bean
  public AccessTokenProvider accessTokenProvider(
      @Value("${auth.jwt.secret:}") String secret, Clock clock) {
    return new AccessTokenProvider(secret, clock);
  }

  @Bean
  public GoogleTicketProvider googleTicketProvider(
      @Value("${auth.jwt.secret:}") String secret, Clock clock) {
    return new GoogleTicketProvider(secret, clock);
  }

  @Bean
  public NaverTicketProvider naverTicketProvider(
      @Value("${auth.jwt.secret:}") String secret, Clock clock) {
    return new NaverTicketProvider(secret, clock);
  }

  @Bean
  public RefreshTokenProvider refreshTokenProvider(Clock clock) {
    return new RefreshTokenProvider(clock);
  }

  @Bean
  public PasswordEncoder passwordEncoder() {
    return new BCryptPasswordEncoder();
  }
}
