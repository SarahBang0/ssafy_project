package com.ssafy.bidalarm.member.client;

import static org.assertj.core.api.Assertions.assertThat;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.ssafy.bidalarm.member.service.MemberInputValidator;
import jakarta.validation.Validation;
import java.net.http.HttpClient;
import java.time.Clock;
import java.time.Duration;
import org.junit.jupiter.api.Test;
import org.springframework.boot.convert.ApplicationConversionService;
import org.springframework.boot.env.YamlPropertySourceLoader;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.core.env.PropertySource;
import org.springframework.core.io.FileSystemResource;
import org.springframework.test.util.ReflectionTestUtils;

/**
 * FR-USER-10.1 케이스 9. 테스트 yml이 main yml을 가리므로 main yml 파일을 직접 읽고, PC의 환경변수·시스템 속성은 빼서 GOOGLE_*가 없는
 * 환경을 만든다 (PasswordResetMailerConfigTest와 같은 방식).
 */
class GoogleClientConfigTest {

  // 9
  @Test
  void 구글_환경변수가_없어도_컨텍스트가_뜨고_운영_설정값이_적용된다() throws Exception {
    // Given
    PropertySource<?> main =
        new YamlPropertySourceLoader()
            .load(
                "main-application-yml",
                new FileSystemResource("src/main/resources/application.yml"))
            .get(0);

    // When
    new ApplicationContextRunner()
        .withInitializer(
            ctx -> {
              var sources = ctx.getEnvironment().getPropertySources();
              sources.remove("systemEnvironment");
              sources.remove("systemProperties");
              sources.addFirst(main);
              ctx.getBeanFactory()
                  .setConversionService(ApplicationConversionService.getSharedInstance());
            })
        .withBean(
            MemberInputValidator.class,
            () ->
                new MemberInputValidator(Validation.buildDefaultValidatorFactory().getValidator()))
        .withBean(ObjectMapper.class, ObjectMapper::new)
        .withBean(Clock.class, Clock::systemUTC)
        .withUserConfiguration(GoogleClientConfig.class)
        // Then
        .run(
            context -> {
              assertThat(context).hasNotFailed();
              assertThat(context).hasSingleBean(GoogleClient.class);
              GoogleClientProperties props = context.getBean(GoogleClientProperties.class);
              assertThat(props.clientId()).isEmpty();
              assertThat(props.clientSecret()).isEmpty();
              assertThat(props.redirectUri())
                  .isEqualTo("http://localhost:5173/auth/google/callback");
              assertThat(props.connectTimeout()).isEqualTo(Duration.ofSeconds(5));
              assertThat(props.readTimeout()).isEqualTo(Duration.ofSeconds(5));
              // 값은 코드 기본값이 아니라 application.yml에서 온다
              assertThat(main.getProperty("google.connect-timeout")).isEqualTo("5s");
              assertThat(main.getProperty("google.read-timeout")).isEqualTo("5s");
              assertThat(String.valueOf(main.getProperty("google.client-id")))
                  .isEqualTo("${GOOGLE_CLIENT_ID:}");
              assertThat(String.valueOf(main.getProperty("google.client-secret")))
                  .isEqualTo("${GOOGLE_CLIENT_SECRET:}");
              assertThat(String.valueOf(main.getProperty("google.redirect-uri")))
                  .isEqualTo("${GOOGLE_REDIRECT_URI:http://localhost:5173/auth/google/callback}");
            });
  }

  // BUG-1183 재현
  @Test
  void 구글_클라이언트는_HTTP_1_1로_고정되어_닫힌_h2_연결을_재사용하지_않는다() {
    // Given
    GoogleClientConfig config = new GoogleClientConfig();
    GoogleClientProperties props =
        config.googleClientProperties(
            "",
            "",
            "http://localhost:5173/auth/google/callback",
            Duration.ofSeconds(5),
            Duration.ofSeconds(5));
    GoogleClient googleClient =
        config.googleClient(
            props,
            new MemberInputValidator(Validation.buildDefaultValidatorFactory().getValidator()),
            new ObjectMapper(),
            Clock.systemUTC());

    // When
    Object restClient = ReflectionTestUtils.getField(googleClient, "restClient");
    Object factory = ReflectionTestUtils.getField(restClient, "clientRequestFactory");
    HttpClient httpClient = (HttpClient) ReflectionTestUtils.getField(factory, "httpClient");

    // Then
    assertThat(httpClient.version()).isEqualTo(HttpClient.Version.HTTP_1_1);
  }
}
