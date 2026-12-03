package com.ssafy.bidalarm.member.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.ssafy.bidalarm.global.exception.BusinessException;
import com.ssafy.bidalarm.global.exception.ErrorCode;
import jakarta.mail.Message;
import jakarta.mail.internet.InternetAddress;
import jakarta.mail.internet.MimeMessage;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mockito;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.mail.MailSendException;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.JavaMailSenderImpl;

/** FR-USER-08.2 재설정 메일 보내기. 가짜 JavaMailSender, 실제 SMTP 접속 없음. */
@ExtendWith(OutputCaptureExtension.class)
class PasswordResetMailerTest {

  private static final String TOKEN = "tok-AbC123_secretTokenValue-xyz";
  private static final String PASSWORD = "app-pw-SECRET-9876";
  private static final String NAME = "공공입찰 알리미";
  private static final String BASE = "http://localhost:5173";

  JavaMailSender sender;

  @BeforeEach
  void setUp() {
    sender = mock(JavaMailSender.class);
    when(sender.createMimeMessage())
        .thenAnswer(inv -> new JavaMailSenderImpl().createMimeMessage());
  }

  private PasswordResetMailer mailer(String username, String password, String name, String base) {
    return new PasswordResetMailer(sender, username, password, name, base);
  }

  private MimeMessage sentOnce() {
    ArgumentCaptor<MimeMessage> captor = ArgumentCaptor.forClass(MimeMessage.class);
    verify(sender, times(1)).send(captor.capture());
    return captor.getValue();
  }

  private static String body(MimeMessage m) throws Exception {
    return (String) m.getContent();
  }

  // 08.2-1
  @Test
  void 받는_사람_보낸_사람_제목_본문이_정해진_대로_한_번_발송된다() throws Exception {
    // Given
    PasswordResetMailer mailer = mailer("noreply@a.com", "pw", NAME, BASE);

    // When
    mailer.send("kim@a.com", TOKEN);

    // Then
    MimeMessage m = sentOnce();
    assertThat(m.getRecipients(Message.RecipientType.TO)).hasSize(1);
    assertThat(((InternetAddress) m.getRecipients(Message.RecipientType.TO)[0]).getAddress())
        .isEqualTo("kim@a.com");
    InternetAddress from = (InternetAddress) m.getFrom()[0];
    assertThat(from.getPersonal()).isEqualTo(NAME);
    assertThat(from.getAddress()).isEqualTo("noreply@a.com");
    assertThat(m.getSubject()).isEqualTo("[공공입찰 알리미] 비밀번호 재설정 안내");
    assertThat(body(m))
        .contains("http://localhost:5173/reset-password?token=" + TOKEN)
        .contains("30분 안에 한 번만 쓸 수 있어요")
        .contains("요청하지 않았다면 이 메일을 무시해 주세요");
  }

  // 08.2-1 (이름을 바꾸면)
  @Test
  void 서비스_이름을_바꾸면_보낸_사람_제목_본문이_모두_바뀐다() throws Exception {
    // Given
    PasswordResetMailer mailer = mailer("noreply@a.com", "pw", "새이름", BASE);

    // When
    mailer.send("kim@a.com", TOKEN);

    // Then
    MimeMessage m = sentOnce();
    assertThat(((InternetAddress) m.getFrom()[0]).getPersonal()).isEqualTo("새이름");
    assertThat(m.getSubject()).isEqualTo("[새이름] 비밀번호 재설정 안내");
    assertThat(body(m)).contains("새이름").doesNotContain(NAME);
  }

  // 08.2-2
  @Test
  void 주소_끝에_슬래시가_있어도_링크에_슬래시_두_개가_생기지_않는다() throws Exception {
    // Given
    PasswordResetMailer mailer = mailer("noreply@a.com", "pw", NAME, BASE + "/");

    // When
    mailer.send("kim@a.com", TOKEN);

    // Then
    String body = body(sentOnce());
    assertThat(body).contains("http://localhost:5173/reset-password?token=" + TOKEN);
    assertThat(body).doesNotContain("5173//reset-password");
  }

  // 08.2-3
  @Test
  void 발송기가_예외를_던지면_MAIL_SEND_FAILED로_바뀌고_토큰과_비밀번호가_새지_않는다(CapturedOutput output) {
    // Given
    MailSendException leak =
        new MailSendException(
            "Authentication failed for password " + PASSWORD + " body token=" + TOKEN,
            new RuntimeException("cause " + PASSWORD + " " + TOKEN));
    Mockito.doThrow(leak).when(sender).send(any(MimeMessage.class));
    PasswordResetMailer mailer = mailer("noreply@a.com", PASSWORD, NAME, BASE);

    // When / Then
    assertThatThrownBy(() -> mailer.send("kim@a.com", TOKEN))
        .isInstanceOfSatisfying(
            BusinessException.class,
            e -> {
              assertThat(e.getErrorCode()).isEqualTo(ErrorCode.MAIL_SEND_FAILED);
              assertThat(e.getErrorCode().getStatus().value()).isEqualTo(503);
              assertThat(e.getMessage()).isEqualTo("메일을 보내지 못했어요. 잠시 후 다시 시도해 주세요");
              for (Throwable t = e; t != null; t = t.getCause()) {
                assertThat(String.valueOf(t.getMessage()))
                    .doesNotContain(TOKEN)
                    .doesNotContain(PASSWORD);
              }
            });
    assertThat(output.getAll()).doesNotContain(TOKEN).doesNotContain(PASSWORD);
  }

  // 08.2-4
  @Test
  void 계정이_비어_있으면_발송기를_부르지_않고_MAIL_SEND_FAILED다() {
    // Given
    PasswordResetMailer mailer = mailer("", "pw", NAME, BASE);

    // When / Then
    assertThatThrownBy(() -> mailer.send("kim@a.com", TOKEN))
        .isInstanceOfSatisfying(
            BusinessException.class,
            e -> assertThat(e.getErrorCode()).isEqualTo(ErrorCode.MAIL_SEND_FAILED));
    verify(sender, never()).send(any(MimeMessage.class));
    verify(sender, never()).createMimeMessage();
  }

  // 08.2-4
  @Test
  void 비밀번호가_비어_있으면_발송기를_부르지_않고_MAIL_SEND_FAILED다() {
    // Given
    PasswordResetMailer mailer = mailer("noreply@a.com", "", NAME, BASE);

    // When / Then
    assertThatThrownBy(() -> mailer.send("kim@a.com", TOKEN))
        .isInstanceOfSatisfying(
            BusinessException.class,
            e -> assertThat(e.getErrorCode()).isEqualTo(ErrorCode.MAIL_SEND_FAILED));
    verify(sender, never()).send(any(MimeMessage.class));
    verify(sender, never()).createMimeMessage();
  }
}
