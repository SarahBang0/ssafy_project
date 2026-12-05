package com.ssafy.bidalarm.bid.scheduler;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.ssafy.bidalarm.bid.service.IngestResult;
import com.ssafy.bidalarm.bid.service.InitialBidLoader;
import java.util.Properties;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.config.YamlPropertiesFactoryBean;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.context.ApplicationContext;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.context.annotation.Primary;
import org.springframework.core.io.FileSystemResource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

class InitialLoadRunnerTest {

  private final ApplicationContextRunner contextRunner =
      new ApplicationContextRunner()
          .withBean(InitialBidLoader.class, () -> mock(InitialBidLoader.class))
          .withUserConfiguration(InitialLoadRunner.class);

  // 1
  @Test
  void 플래그_설정이_없으면_InitialLoadRunner_빈이_없다() {
    // Given: 플래그 없음
    // When / Then
    contextRunner.run(ctx -> assertThat(ctx).doesNotHaveBean(InitialLoadRunner.class));
  }

  // 2
  @Test
  void 플래그가_false이면_InitialLoadRunner_빈이_없다() {
    // Given
    // When / Then
    contextRunner
        .withPropertyValues("collect.initial-load.enabled=false")
        .run(ctx -> assertThat(ctx).doesNotHaveBean(InitialLoadRunner.class));
  }

  // 6
  @Test
  void 개발_기본_설정에서는_초기_적재_플래그가_true가_아니다() {
    // Given: 개발 기본 설정 파일
    YamlPropertiesFactoryBean yaml = new YamlPropertiesFactoryBean();
    yaml.setResources(new FileSystemResource("src/main/resources/application.yml"));

    // When
    Properties props = yaml.getObject();

    // Then
    assertThat(props).isNotNull();
    assertThat(props.getProperty("collect.initial-load.enabled")).isNotEqualTo("true");
  }

  @Nested
  @SpringBootTest(properties = "collect.initial-load.enabled=true")
  class 플래그를_켠_앱_시작 {

    @MockitoBean InitialBidLoader loader;

    // 3
    @Test
    void 앱이_시작되면_초기_적재를_정확히_한_번_부른다() {
      // Given: 가짜 loader, 플래그 true
      when(loader.load()).thenReturn(new IngestResult(0, 0, 0));

      // When: 앱 시작은 이미 끝남 (ApplicationRunner 호출됨)
      // Then
      verify(loader, times(1)).load();
    }
  }

  @TestConfiguration
  static class ThrowingLoaderConfig {
    static InitialBidLoader loader = mock(InitialBidLoader.class);

    @Bean
    @Primary
    InitialBidLoader throwingLoader() {
      loader = mock(InitialBidLoader.class);
      when(loader.load()).thenThrow(new IllegalStateException("boom"));
      return loader;
    }
  }

  @Nested
  @ExtendWith(OutputCaptureExtension.class)
  @SpringBootTest(properties = "collect.initial-load.enabled=true")
  @Import(ThrowingLoaderConfig.class)
  class 초기_적재가_예외를_던지는_앱_시작 {

    @Autowired ApplicationContext context;

    // 4
    @Test
    void 적재가_실패해도_앱은_시작되고_ERROR_로그를_남긴다(CapturedOutput output) {
      // Given: load()가 예외를 던지는 가짜
      // When: 앱 시작은 이미 끝남
      // Then
      assertThat(context).isNotNull();
      verify(ThrowingLoaderConfig.loader, times(1)).load();
      assertThat(output.getAll()).contains("ERROR");
    }
  }

  @Nested
  @SpringBootTest
  class 기본_설정_앱_시작 {

    @MockitoBean InitialBidLoader loader;

    @Autowired ApplicationContext context;

    // 5
    @Test
    void 플래그_없는_기본_설정에서는_Runner_빈이_없고_적재를_부르지_않는다() {
      // Given: 테스트 기본 설정
      // When: 앱 시작은 이미 끝남
      // Then
      assertThat(context.getBeanNamesForType(InitialLoadRunner.class)).isEmpty();
      verify(loader, never()).load();
    }
  }
}
