package com.ssafy.bidalarm.member.service;

import com.ssafy.bidalarm.global.exception.BusinessException;
import com.ssafy.bidalarm.global.exception.ErrorCode;
import jakarta.mail.internet.InternetAddress;
import jakarta.mail.internet.MimeMessage;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.MimeMessageHelper;
import org.springframework.stereotype.Component;

/** 비밀번호 재설정 메일 발송 (FR-USER-08.2). */
@Component
public class PasswordResetMailer {

  private static final Logger log = LoggerFactory.getLogger(PasswordResetMailer.class);

  private final JavaMailSender mailSender;
  private final String username;
  private final String password;
  private final String appName;
  private final String appBaseUrl;

  public PasswordResetMailer(
      JavaMailSender mailSender,
      @Value("${spring.mail.username:}") String username,
      @Value("${spring.mail.password:}") String password,
      @Value("${app.name}") String appName,
      @Value("${app.base-url}") String appBaseUrl) {
    this.mailSender = mailSender;
    this.username = username;
    this.password = password;
    this.appName = appName;
    this.appBaseUrl = appBaseUrl;
  }

  public void send(String to, String token) {
    if (isBlank(username) || isBlank(password)) {
      throw new BusinessException(ErrorCode.MAIL_SEND_FAILED);
    }
    try {
      String base =
          appBaseUrl.endsWith("/") ? appBaseUrl.substring(0, appBaseUrl.length() - 1) : appBaseUrl;
      String link = base + "/reset-password?token=" + token;
      MimeMessage message = mailSender.createMimeMessage();
      MimeMessageHelper helper = new MimeMessageHelper(message, false, "UTF-8");
      helper.setFrom(new InternetAddress(username, appName, "UTF-8"));
      helper.setTo(to);
      helper.setSubject("[" + appName + "] 비밀번호 재설정 안내");
      helper.setText(body(link), false);
      mailSender.send(message);
    } catch (Exception e) {
      log.warn("재설정 메일 발송 실패: {}", e.getClass().getSimpleName());
      throw new BusinessException(ErrorCode.MAIL_SEND_FAILED);
    }
  }

  private String body(String link) {
    return "안녕하세요, "
        + appName
        + "예요.\n"
        + "아래 링크에서 새 비밀번호를 정해 주세요.\n\n"
        + link
        + "\n\n"
        + "이 링크는 30분 안에 한 번만 쓸 수 있어요.\n"
        + "요청하지 않았다면 이 메일을 무시해 주세요. 비밀번호는 바뀌지 않아요.\n";
  }

  private static boolean isBlank(String s) {
    return s == null || s.isBlank();
  }
}
