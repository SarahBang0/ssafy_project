package com.ssafy.bidalarm.global.auth;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.ssafy.bidalarm.global.exception.ErrorCode;
import com.ssafy.bidalarm.global.response.ApiResponse;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import org.springframework.http.MediaType;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.web.AuthenticationEntryPoint;

/** 401 UNAUTHORIZED 공통 실패 응답을 쓴다. */
public class UnauthorizedEntryPoint implements AuthenticationEntryPoint {

  private final ObjectMapper objectMapper;

  public UnauthorizedEntryPoint(ObjectMapper objectMapper) {
    this.objectMapper = objectMapper;
  }

  @Override
  public void commence(
      HttpServletRequest request,
      HttpServletResponse response,
      AuthenticationException authException)
      throws IOException {
    response.setStatus(HttpServletResponse.SC_UNAUTHORIZED);
    response.setContentType(MediaType.APPLICATION_JSON_VALUE);
    response.setCharacterEncoding(StandardCharsets.UTF_8.name());
    ErrorCode code = ErrorCode.UNAUTHORIZED;
    objectMapper.writeValue(response.getWriter(), ApiResponse.fail(code, code.getDefaultMessage()));
  }
}
