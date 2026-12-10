package com.ssafy.bidalarm.member.client;

import static org.assertj.core.api.Assertions.assertThat;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.ssafy.bidalarm.global.exception.ErrorCode;
import com.ssafy.bidalarm.member.service.MemberInputValidator;
import jakarta.validation.Validation;
import java.net.http.HttpClient;
import java.time.Duration;
import org.junit.jupiter.api.Test;
import org.springframework.boot.convert.ApplicationConversionService;
import org.springframework.boot.env.YamlPropertySourceLoader;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.core.env.PropertySource;
import org.springframework.core.io.FileSystemResource;
import org.springframework.http.HttpStatus;
import org.springframework.test.util.ReflectionTestUtils;

/**
 * FR-USER-10.10 케이스 9(설정). main yml 파일을 직접 읽고 PC의 환경변수·시스템 속성은 빼서 NAVER_*가 없는 환경을 만든다
 * (GoogleClientConfigTest와 같은 방식).
 */
class NaverClientConfigTest {

  // 9
  @Test
  void 네이버_환경변수가_없어도_컨텍스트가_뜨고_연결_읽기_5초가_적용된다() throws Exception {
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
        .withUserConfiguration(NaverClientConfig.class)
        // Then
        .run(
            context -> {
              assertThat(context).hasNotFailed();
              assertThat(context).hasSingleBean(NaverClient.class);
              NaverClientProperties props = context.getBean(NaverClientProperties.class);
              assertThat(props.clientId()).isEmpty();
              assertThat(props.clientSecret()).isEmpty();
              assertThat(props.connectTimeout()).isEqualTo(Duration.ofSeconds(5));
              assertThat(props.readTimeout()).isEqualTo(Duration.ofSeconds(5));

              // 만들어진 클라이언트에 연결·읽기 5초가 실제로 걸려 있다
              Object restClient =
                  ReflectionTestUtils.getField(context.getBean(NaverClient.class), "restClient");
              Object factory = ReflectionTestUtils.getField(restClient, "clientRequestFactory");
              HttpClient httpClient =
                  (HttpClient) ReflectionTestUtils.getField(factory, "httpClient");
              assertThat(httpClient.connectTimeout()).contains(Duration.ofSeconds(5));
              assertThat(ReflectionTestUtils.getField(factory, "readTimeout"))
                  .isEqualTo(Duration.ofSeconds(5));
            });
  }

  // 9
  @Test
  void 네이버_ErrorCode_세_개의_HTTP와_문구가_정한_대로다() {
    // Given & When & Then
    assertThat(ErrorCode.NAVER_AUTH_FAILED.getStatus()).isEqualTo(HttpStatus.BAD_REQUEST);
    assertThat(ErrorCode.NAVER_AUTH_FAILED.getDefaultMessage())
        .isEqualTo("네이버 로그인에 실패했어요. 다시 시도해 주세요");
    assertThat(ErrorCode.NAVER_EMAIL_NOT_PROVIDED.getStatus()).isEqualTo(HttpStatus.BAD_REQUEST);
    assertThat(ErrorCode.NAVER_EMAIL_NOT_PROVIDED.getDefaultMessage())
        .isEqualTo("네이버 계정의 이메일을 받지 못했어요. 이메일 제공에 동의해 주세요");
    assertThat(ErrorCode.NAVER_UNAVAILABLE.getStatus()).isEqualTo(HttpStatus.SERVICE_UNAVAILABLE);
    assertThat(ErrorCode.NAVER_UNAVAILABLE.getDefaultMessage())
        .isEqualTo("네이버에 연결하지 못했어요. 잠시 후 다시 시도해 주세요");
  }
}
