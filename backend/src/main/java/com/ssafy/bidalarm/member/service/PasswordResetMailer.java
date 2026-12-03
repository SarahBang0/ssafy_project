package com.ssafy.bidalarm.member.service;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.stereotype.Component;

/** 비밀번호 재설정 메일 발송 (FR-USER-08.2). Red 단계 빈 껍데기. */
@Component
public class PasswordResetMailer {

  public PasswordResetMailer(
      JavaMailSender mailSender,
      @Value("${spring.mail.username:}") String username,
      @Value("${spring.mail.password:}") String password,
      @Value("${app.name}") String appName,
      @Value("${app.base-url}") String appBaseUrl) {}

  public void send(String to, String token) {
    throw new UnsupportedOperationException("not implemented");
  }
}
