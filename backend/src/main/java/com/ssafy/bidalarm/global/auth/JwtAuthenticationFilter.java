package com.ssafy.bidalarm.global.auth;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.util.List;
import java.util.Optional;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.AuthenticationEntryPoint;
import org.springframework.web.filter.OncePerRequestFilter;

/** Authorization 헤더의 Access 토큰을 검사해 로그인 회원을 넣는다. */
public class JwtAuthenticationFilter extends OncePerRequestFilter {

  private static final String BEARER = "Bearer ";
  private static final String AUTH_PATH = "/api/auth/";

  private final AccessTokenProvider accessTokenProvider;
  private final AuthenticationEntryPoint entryPoint;

  public JwtAuthenticationFilter(
      AccessTokenProvider accessTokenProvider, AuthenticationEntryPoint entryPoint) {
    this.accessTokenProvider = accessTokenProvider;
    this.entryPoint = entryPoint;
  }

  @Override
  protected void doFilterInternal(
      HttpServletRequest request, HttpServletResponse response, FilterChain chain)
      throws ServletException, IOException {
    String header = request.getHeader("Authorization");
    if (request.getRequestURI().startsWith(AUTH_PATH) || header == null) {
      chain.doFilter(request, response);
      return;
    }
    Optional<AuthMember> member =
        header.startsWith(BEARER)
            ? accessTokenProvider.parse(header.substring(BEARER.length()))
            : Optional.empty();
    if (member.isEmpty()) {
      SecurityContextHolder.clearContext();
      entryPoint.commence(request, response, new BadCredentialsException("invalid token"));
      return;
    }
    SecurityContextHolder.getContext()
        .setAuthentication(
            UsernamePasswordAuthenticationToken.authenticated(member.get(), null, List.of()));
    chain.doFilter(request, response);
  }
}
