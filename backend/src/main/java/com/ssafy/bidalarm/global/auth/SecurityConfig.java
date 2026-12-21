package com.ssafy.bidalarm.global.auth;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.AnonymousAuthenticationFilter;

/** 보호 API 인증 설정. 필터는 빈이 아니라 체인 안에서만 만든다(서블릿 필터 이중 등록 방지). */
@Configuration
public class SecurityConfig {

  @Bean
  public SecurityFilterChain securityFilterChain(
      HttpSecurity http, AccessTokenProvider accessTokenProvider, ObjectMapper objectMapper)
      throws Exception {
    UnauthorizedEntryPoint entryPoint = new UnauthorizedEntryPoint(objectMapper);
    http.csrf(AbstractHttpConfigurer::disable)
        .formLogin(AbstractHttpConfigurer::disable)
        .httpBasic(AbstractHttpConfigurer::disable)
        .logout(AbstractHttpConfigurer::disable)
        .sessionManagement(s -> s.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
        .exceptionHandling(e -> e.authenticationEntryPoint(entryPoint))
        .addFilterBefore(
            new JwtAuthenticationFilter(accessTokenProvider, entryPoint),
            AnonymousAuthenticationFilter.class)
        .authorizeHttpRequests(
            a ->
                a.requestMatchers("/api/auth/**")
                    .permitAll()
                    .requestMatchers(HttpMethod.GET, "/api/bids/recommended")
                    .authenticated()
                    .requestMatchers(HttpMethod.GET, "/api/pre-specs/recommended")
                    .authenticated()
                    .requestMatchers(HttpMethod.GET, "/api/companies/me")
                    .authenticated()
                    .requestMatchers(HttpMethod.POST, "/api/bids/*/summary")
                    .permitAll()
                    .requestMatchers(
                        HttpMethod.GET,
                        "/api/home",
                        "/api/bids",
                        "/api/bids/*",
                        "/api/bids/*/changes",
                        "/api/bids/*/posts",
                        "/api/bids/*/summary",
                        "/api/bids/*/opening-result",
                        "/api/pre-specs",
                        "/api/pre-specs/*",
                        "/api/pre-specs/*/checklist",
                        "/api/companies/*",
                        "/api/companies/*/posts",
                        "/api/companies/*/reviews",
                        "/api/companies/*/followers",
                        "/api/agencies/*",
                        "/api/agencies/*/reviews",
                        "/api/agencies/*/reviews/summary",
                        "/api/reviews",
                        "/api/posts",
                        "/api/posts/*",
                        "/api/posts/*/comments")
                    .permitAll()
                    .requestMatchers("/api/**")
                    .authenticated()
                    .anyRequest()
                    .permitAll());
    return http.build();
  }
}
