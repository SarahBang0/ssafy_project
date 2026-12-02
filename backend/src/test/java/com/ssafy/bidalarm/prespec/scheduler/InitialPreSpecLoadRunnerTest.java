package com.ssafy.bidalarm.prespec.scheduler;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.ssafy.bidalarm.bid.service.InitialBidLoader;
import com.ssafy.bidalarm.prespec.service.InitialPreSpecLoader;
import com.ssafy.bidalarm.prespec.service.PreSpecIngestResult;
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

/** FR-DATA-09.6 사전규격 초기 적재 러너 (전용 플래그 collect.initial-load.prespec.enabled). */
class InitialPreSpecLoadRunnerTest {

  private static final String FLAG = "collect.initial-load.prespec.enabled";

  private final ApplicationContextRunner contextRunner =
      new ApplicationContextRunner()
          .withBean(InitialPreSpecLoader.class, () -> mock(InitialPreSpecLoader.class))
          .withUserConfiguration(InitialPreSpecLoadRunner.class);

  // 케이스 9
  @Test
  void 플래그_설정이_없으면_러너_빈이_없다() {
    // Given: 플래그 없음
    // When / Then
    contextRunner.run(ctx -> assertThat(ctx).doesNotHaveBean(InitialPreSpecLoadRunner.class));
  }

  // 케이스 9
  @Test
  void 플래그가_false이면_러너_빈이_없다() {
    // Given
    // When / Then
    contextRunner
        .withPropertyValues(FLAG + "=false")
        .run(ctx -> assertThat(ctx).doesNotHaveBean(InitialPreSpecLoadRunner.class));
  }

  // 케이스 9
  @Test
  void 개발_기본_설정에서는_사전규격_초기_적재_플래그가_true가_아니다() {
    // Given: 개발 기본 설정 파일
    YamlPropertiesFactoryBean yaml = new YamlPropertiesFactoryBean();
    yaml.setResources(new FileSystemResource("src/main/resources/application.yml"));

    // When
    Properties props = yaml.getObject();

    // Then
    assertThat(props).isNotNull();
    assertThat(props.getProperty(FLAG)).isNotEqualTo("true");
  }

  // 케이스 10
  @Nested
  @SpringBootTest(properties = FLAG + "=true")
  class 플래그를_켠_앱_시작 {

    @MockitoBean InitialPreSpecLoader loader;

    @Test
    void 앱이_시작되면_사전규격_초기_적재를_정확히_한_번_부른다() {
      // Given: 가짜 loader, 플래그 true
      when(loader.load()).thenReturn(new PreSpecIngestResult(0, 0, 0));

      // When: 앱 시작은 이미 끝남 (ApplicationRunner 호출됨)
      // Then
      verify(loader, times(1)).load();
    }
  }

  @TestConfiguration
  static class ThrowingLoaderConfig {
    static InitialPreSpecLoader loader = mock(InitialPreSpecLoader.class);

    @Bean
    @Primary
    InitialPreSpecLoader throwingLoader() {
      loader = mock(InitialPreSpecLoader.class);
      when(loader.load()).thenThrow(new IllegalStateException("prespec-boom"));
      return loader;
    }
  }

  // 케이스 10
  @Nested
  @ExtendWith(OutputCaptureExtension.class)
  @SpringBootTest(properties = FLAG + "=true")
  @Import(ThrowingLoaderConfig.class)
  class 적재가_예외를_던지는_앱_시작 {

    @Autowired ApplicationContext context;

    @Test
    void 적재가_실패해도_앱은_시작되고_예외_메시지만_ERROR_로그로_남긴다(CapturedOutput output) {
      // Given: load()가 예외를 던지는 가짜
      // When: 앱 시작은 이미 끝남
      // Then
      assertThat(context).isNotNull();
      verify(ThrowingLoaderConfig.loader, times(1)).load();
      assertThat(output.getAll()).contains("ERROR").contains("prespec-boom");
      assertThat(output.getAll()).doesNotContain("at com.ssafy.bidalarm.prespec");
    }
  }

  @TestConfiguration
  static class ThrowingBidLoaderConfig {
    @Bean
    @Primary
    InitialBidLoader throwingBidLoader() {
      InitialBidLoader bidLoader = mock(InitialBidLoader.class);
      when(bidLoader.load()).thenThrow(new IllegalStateException("bid-boom"));
      return bidLoader;
    }
  }

  // 케이스 10
  @Nested
  @SpringBootTest(properties = {FLAG + "=true", "collect.initial-load.enabled=true"})
  @Import(ThrowingBidLoaderConfig.class)
  class 두_플래그를_켰는데_공고_초기_적재가_예외를_던지는_앱_시작 {

    @MockitoBean InitialPreSpecLoader loader;

    @Test
    void 공고_적재가_실패해도_사전규격_적재를_한_번_부른다() {
      // Given: 공고 초기 적재는 예외, 사전규격 loader는 가짜
      // When: 앱 시작은 이미 끝남
      // Then
      verify(loader, times(1)).load();
    }
  }

  // 케이스 10
  @Nested
  @SpringBootTest
  class 기본_설정_앱_시작 {

    @MockitoBean InitialPreSpecLoader loader;

    @Autowired ApplicationContext context;

    @Test
    void 플래그_없는_기본_설정에서는_러너_빈이_없고_적재를_부르지_않는다() {
      // Given: 테스트 기본 설정
      // When: 앱 시작은 이미 끝남
      // Then
      assertThat(context.getBeanNamesForType(InitialPreSpecLoadRunner.class)).isEmpty();
      verify(loader, never()).load();
    }
  }
}
