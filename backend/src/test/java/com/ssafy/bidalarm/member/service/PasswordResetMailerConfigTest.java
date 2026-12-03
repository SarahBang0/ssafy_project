package com.ssafy.bidalarm.member.service;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.Properties;
import org.junit.jupiter.api.Test;
import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.autoconfigure.mail.MailSenderAutoConfiguration;
import org.springframework.boot.env.YamlPropertySourceLoader;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.core.env.PropertySource;
import org.springframework.core.io.FileSystemResource;
import org.springframework.mail.javamail.JavaMailSenderImpl;

/**
 * FR-USER-08.2 메일 환경변수가 없을 때의 운영 설정. 테스트 yml이 main yml을 가리므로 main yml 파일을 직접 읽고, PC의 환경변수·시스템 속성은
 * 빼서 MAIL_*가 없는 환경을 만든다.
 */
class PasswordResetMailerConfigTest {

  // 08.2-5
  @Test
  void 메일_환경변수가_없어도_운영_설정으로_컨텍스트가_뜨고_발송기가_구성된다() throws Exception {
    // Given
    PropertySource<?> main =
        new YamlPropertySourceLoader()
            .load(
                "main-application-yml",
                new FileSystemResource("src/main/resources/application.yml"))
            .get(0);

    // When
    new ApplicationContextRunner()
        .withConfiguration(AutoConfigurations.of(MailSenderAutoConfiguration.class))
        .withInitializer(
            ctx -> {
              var sources = ctx.getEnvironment().getPropertySources();
              sources.remove("systemEnvironment");
              sources.remove("systemProperties");
              sources.addFirst(main);
            })
        // Then
        .run(
            context -> {
              assertThat(context).hasNotFailed();
              // 서비스 이름은 환경변수 자리(${...})가 아닌 yml 값 그대로다
              assertThat(main.getProperty("app.name")).isEqualTo("공공입찰 알리미");
              assertThat(context.getEnvironment().getProperty("app.name")).isEqualTo("공공입찰 알리미");
              assertThat(context).hasSingleBean(JavaMailSenderImpl.class);
              JavaMailSenderImpl sender = context.getBean(JavaMailSenderImpl.class);
              assertThat(sender.getHost()).isEqualTo("smtp.gmail.com");
              assertThat(sender.getPort()).isEqualTo(587);
              Properties p = sender.getJavaMailProperties();
              assertThat(p.getProperty("mail.smtp.starttls.enable")).isEqualTo("true");
              assertThat(p.getProperty("mail.smtp.connectiontimeout")).isEqualTo("5000");
              assertThat(p.getProperty("mail.smtp.timeout")).isEqualTo("5000");
              assertThat(p.getProperty("mail.smtp.writetimeout")).isEqualTo("5000");
            });
  }
}
