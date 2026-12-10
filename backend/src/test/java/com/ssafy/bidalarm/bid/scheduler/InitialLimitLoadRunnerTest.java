package com.ssafy.bidalarm.bid.scheduler;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.ssafy.bidalarm.bid.service.BidCollectRound;
import com.ssafy.bidalarm.bid.service.CollectLogRecorder;
import com.ssafy.bidalarm.bid.service.InitialBidLoader;
import com.ssafy.bidalarm.bid.service.InitialLimitLoader;
import com.ssafy.bidalarm.bid.service.LimitCollectRound;
import com.ssafy.bidalarm.bid.service.LimitSaveResult;
import com.ssafy.bidalarm.prespec.service.InitialPreSpecLoader;
import com.ssafy.bidalarm.prespec.service.PreSpecCollectRound;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Properties;
import javax.sql.DataSource;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InOrder;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.config.YamlPropertiesFactoryBean;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.context.ApplicationContext;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.context.annotation.Primary;
import org.springframework.core.annotation.Order;
import org.springframework.core.io.FileSystemResource;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

/** FR-DATA-07.6 제한 초기 적재 러너 (전용 플래그 collect.initial-load.limit.enabled). */
class InitialLimitLoadRunnerTest {

  private static final String FLAG = "collect.initial-load.limit.enabled";

  private final ApplicationContextRunner contextRunner =
      new ApplicationContextRunner()
          .withBean(InitialLimitLoader.class, () -> mock(InitialLimitLoader.class))
          .withUserConfiguration(InitialLimitLoadRunner.class);

  private static long errorLineCount(CapturedOutput output, String message) {
    return Arrays.stream(output.getAll().split("\\R"))
        .filter(line -> line.contains("ERROR") && line.contains(message))
        .count();
  }

  // 07.6-7 ①
  @Test
  void 플래그_설정이_없으면_러너_빈이_없다() {
    // Given: 플래그 없음
    // When / Then
    contextRunner.run(ctx -> assertThat(ctx).doesNotHaveBean(InitialLimitLoadRunner.class));
  }

  // 07.6-7 ①
  @Test
  void 플래그가_false이면_러너_빈이_없다() {
    // Given
    // When / Then
    contextRunner
        .withPropertyValues(FLAG + "=false")
        .run(ctx -> assertThat(ctx).doesNotHaveBean(InitialLimitLoadRunner.class));
  }

  // 07.6-7 ①
  @Test
  void 플래그가_true이면_러너_빈이_있다() {
    // Given
    // When / Then
    contextRunner
        .withPropertyValues(FLAG + "=true")
        .run(ctx -> assertThat(ctx).hasSingleBean(InitialLimitLoadRunner.class));
  }

  // 07.6-7 ① (회귀 보호)
  @Test
  void 개발_기본_설정에서는_제한_초기_적재_플래그가_true가_아니다() {
    // Given: 개발 기본 설정 파일
    YamlPropertiesFactoryBean yaml = new YamlPropertiesFactoryBean();
    yaml.setResources(new FileSystemResource("src/main/resources/application.yml"));

    // When
    Properties props = yaml.getObject();

    // Then
    assertThat(props).isNotNull();
    assertThat(props.getProperty(FLAG)).isNotEqualTo("true");
  }

  // 07.6-7 ②
  @Test
  void 제한_초기_적재_러너의_순서_번호는_6이다() {
    Order order = InitialLimitLoadRunner.class.getAnnotation(Order.class);

    assertThat(order).isNotNull();
    assertThat(order.value()).isEqualTo(6);
  }

  /** 앱 시작에 쓰이는 가짜 묶음. */
  static class Fakes {
    final CollectLogRecorder recorder = mock(CollectLogRecorder.class);
    final InitialBidLoader bidLoader = mock(InitialBidLoader.class);
    final InitialPreSpecLoader preSpecLoader = mock(InitialPreSpecLoader.class);
    final InitialLimitLoader limitLoader = mock(InitialLimitLoader.class);
    final BidCollectRound bidRound = mock(BidCollectRound.class);
    final PreSpecCollectRound preSpecRound = mock(PreSpecCollectRound.class);
    final LimitCollectRound limitRound = mock(LimitCollectRound.class);
  }

  @TestConfiguration
  static class FakeBeans {
    @Bean
    @Primary
    CollectLogRecorder fakeRecorder(Fakes f) {
      return f.recorder;
    }

    @Bean
    @Primary
    InitialBidLoader fakeBidLoader(Fakes f) {
      return f.bidLoader;
    }

    @Bean
    @Primary
    InitialPreSpecLoader fakePreSpecLoader(Fakes f) {
      return f.preSpecLoader;
    }

    @Bean
    @Primary
    InitialLimitLoader fakeLimitLoader(Fakes f) {
      return f.limitLoader;
    }

    @Bean
    @Primary
    BidCollectRound fakeBidRound(Fakes f) {
      return f.bidRound;
    }

    @Bean
    @Primary
    PreSpecCollectRound fakePreSpecRound(Fakes f) {
      return f.preSpecRound;
    }

    @Bean
    @Primary
    LimitCollectRound fakeLimitRound(Fakes f) {
      return f.limitRound;
    }
  }

  @TestConfiguration
  static class PlainFakes {
    static Fakes fakes;

    @Bean
    Fakes fakes() {
      fakes = new Fakes();
      when(fakes.limitLoader.load()).thenReturn(new LimitSaveResult(0, 0, 0));
      return fakes;
    }
  }

  @TestConfiguration
  static class LimitLoaderThrows {
    static Fakes fakes;

    @Bean
    Fakes fakes() {
      fakes = new Fakes();
      when(fakes.limitLoader.load()).thenThrow(new IllegalStateException("limit-boom"));
      return fakes;
    }
  }

  // 07.6-7 ②
  @Nested
  @DirtiesContext
  @SpringBootTest(
      properties = {
        "collect.schedule.enabled=true",
        "collect.initial-load.enabled=true",
        "collect.initial-load.prespec.enabled=true",
        FLAG + "=true"
      })
  @Import({FakeBeans.class, PlainFakes.class})
  class 네_플래그를_모두_켠_앱_시작 {

    @Test
    void 공고_사전규격_한_회차_다음_제한_초기_적재_다음_제한_한_회차_순서로_한_번씩_실행한다() {
      // Given: 앱 시작은 이미 끝남
      Fakes f = PlainFakes.fakes;

      // When / Then
      InOrder order =
          inOrder(
              f.recorder,
              f.bidLoader,
              f.preSpecLoader,
              f.bidRound,
              f.preSpecRound,
              f.limitLoader,
              f.limitRound);
      order.verify(f.recorder, times(1)).failLeftRunning(any());
      order.verify(f.bidLoader, times(1)).load();
      order.verify(f.preSpecLoader, times(1)).load();
      order.verify(f.bidRound, times(1)).runOnce();
      order.verify(f.preSpecRound, times(1)).runOnce();
      order.verify(f.limitLoader, times(1)).load();
      order.verify(f.limitRound, times(1)).runOnce();
    }
  }

  // 07.6-7 ②
  @Nested
  @DirtiesContext
  @SpringBootTest(properties = FLAG + "=true")
  @Import({FakeBeans.class, PlainFakes.class})
  class 제한_플래그만_켠_앱_시작 {

    @Test
    void 앱이_시작되면_제한_초기_적재를_정확히_한_번_부른다() {
      // Given: 앱 시작은 이미 끝남
      Fakes f = PlainFakes.fakes;

      // When / Then
      verify(f.limitLoader, times(1)).load();
    }
  }

  // 07.6-7 ① (회귀 보호)
  @Nested
  @SpringBootTest
  class 기본_설정_앱_시작 {

    @MockitoBean InitialLimitLoader loader;

    @Autowired ApplicationContext context;

    @Test
    void 플래그_없는_기본_설정에서는_러너_빈이_없고_적재를_부르지_않는다() {
      // Given: 테스트 기본 설정
      // When: 앱 시작은 이미 끝남
      // Then
      assertThat(context.getBeanNamesForType(InitialLimitLoadRunner.class)).isEmpty();
      verify(loader, never()).load();
    }
  }

  // 07.6-8
  @Nested
  @ExtendWith(OutputCaptureExtension.class)
  @DirtiesContext
  @SpringBootTest(properties = FLAG + "=true")
  @Import({FakeBeans.class, LimitLoaderThrows.class})
  class 적재가_예외를_던지는_앱_시작 {

    @Autowired ApplicationContext context;

    @Test
    void 적재가_실패해도_앱은_시작되고_ERROR_한_줄만_남긴다(CapturedOutput output) {
      // Given: load()가 예외를 던지는 가짜
      // When: 앱 시작은 이미 끝남
      // Then
      assertThat(context).isNotNull();
      verify(LimitLoaderThrows.fakes.limitLoader, times(1)).load();
      assertThat(errorLineCount(output, "limit-boom")).isEqualTo(1);
      assertThat(output.getAll()).doesNotContain("at com.ssafy.bidalarm.bid");
    }
  }

  /** 정리 러너보다 먼저 남은 RUNNING 행을 하나 심는다. */
  @TestConfiguration
  static class LeftRunningRow {
    @Bean
    @Order(0)
    ApplicationRunner seedLeftRunning(DataSource dataSource) {
      return args -> {
        JdbcTemplate jdbc = new JdbcTemplate(dataSource);
        jdbc.update("DELETE FROM collect_log");
        jdbc.update(
            "INSERT INTO collect_log (job_type, range_start, range_end, status, started_at)"
                + " VALUES ('BID_LIMIT', '2026-09-05 14:00:00', '2026-12-05 14:00:00',"
                + " 'RUNNING', '2026-12-05 14:00:00')");
      };
    }
  }

  // 07.6-9
  @Nested
  @DirtiesContext
  @SpringBootTest(properties = FLAG + "=true")
  @Import(LeftRunningRow.class)
  class 제한_초기_적재_플래그만_켠_앱_시작_남은_RUNNING {

    @MockitoBean InitialLimitLoader loader;

    @Autowired DataSource dataSource;

    @Test
    void 정리_러너가_돌아_남은_RUNNING이_FAILED로_바뀐다() {
      // Given: 앱 시작 전에 RUNNING 행을 심음, 켠 플래그는 이것 하나
      JdbcTemplate jdbc = new JdbcTemplate(dataSource);

      // When: 앱 시작은 이미 끝남
      List<Map<String, Object>> rows =
          jdbc.queryForList("SELECT status FROM collect_log WHERE job_type = 'BID_LIMIT'");

      // Then
      assertThat(rows).hasSize(1);
      assertThat(rows.get(0).get("STATUS")).isEqualTo("FAILED");
      jdbc.update("DELETE FROM collect_log");
    }
  }
}
