package com.ssafy.bidalarm.bid.scheduler;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;

import com.ssafy.bidalarm.bid.service.BidCollectRound;
import com.ssafy.bidalarm.bid.service.CollectLogRecorder;
import com.ssafy.bidalarm.bid.service.InitialBidLoader;
import com.ssafy.bidalarm.bid.service.LimitCollectRound;
import com.ssafy.bidalarm.prespec.scheduler.InitialPreSpecLoadRunner;
import com.ssafy.bidalarm.prespec.scheduler.PreSpecStartupRunner;
import com.ssafy.bidalarm.prespec.service.InitialPreSpecLoader;
import com.ssafy.bidalarm.prespec.service.PreSpecCollectRound;
import java.util.Arrays;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InOrder;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.context.ApplicationContext;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.context.annotation.Primary;
import org.springframework.core.annotation.Order;
import org.springframework.test.annotation.DirtiesContext;

/** FR-DATA-07.5 앱 시작 순서·제한 바로 한 회차(순서 번호 7). 앱을 실제로 시작하고 가짜로 호출을 센다. */
class LimitStartupOrderTest {

  private static final String SCHEDULE = "collect.schedule.enabled";
  private static final String BID_INITIAL = "collect.initial-load.enabled";
  private static final String PRE_SPEC_INITIAL = "collect.initial-load.prespec.enabled";

  /** 앱 시작에 쓰이는 여섯 가짜. */
  static class Fakes {
    final CollectLogRecorder recorder = mock(CollectLogRecorder.class);
    final InitialBidLoader bidLoader = mock(InitialBidLoader.class);
    final InitialPreSpecLoader preSpecLoader = mock(InitialPreSpecLoader.class);
    final BidCollectRound bidRound = mock(BidCollectRound.class);
    final PreSpecCollectRound preSpecRound = mock(PreSpecCollectRound.class);
    final LimitCollectRound limitRound = mock(LimitCollectRound.class);
  }

  /** 가짜를 같은 타입의 우선 빈으로 내놓는다. 가짜 묶음(Fakes) 빈은 각 시나리오 설정이 만든다. */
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
      return fakes;
    }
  }

  @TestConfiguration
  static class LimitRoundThrows {
    static Fakes fakes;

    @Bean
    Fakes fakes() {
      fakes = new Fakes();
      doThrow(new IllegalStateException("제한 회차 boom")).when(fakes.limitRound).runOnce();
      return fakes;
    }
  }

  private static long errorLineCount(CapturedOutput output, String message) {
    return Arrays.stream(output.getAll().split("\\R"))
        .filter(line -> line.contains("ERROR") && line.contains(message))
        .count();
  }

  private static int orderOf(Class<?> type) {
    return type.getAnnotation(Order.class).value();
  }

  // 07.5-8 ①: 기존 번호 (회귀 보호)
  @Test
  void 기존_러너의_순서_번호는_그대로다() {
    assertThat(orderOf(CollectLogCleanupRunner.class)).isEqualTo(1);
    assertThat(orderOf(InitialLoadRunner.class)).isEqualTo(2);
    assertThat(orderOf(InitialPreSpecLoadRunner.class)).isEqualTo(3);
    assertThat(orderOf(BidStartupRunner.class)).isEqualTo(4);
    assertThat(orderOf(PreSpecStartupRunner.class)).isEqualTo(5);
  }

  // 07.5-8 ①
  @Test
  void 제한_시작_러너의_순서_번호는_7이다() {
    Order order = LimitStartupRunner.class.getAnnotation(Order.class);

    assertThat(order).isNotNull();
    assertThat(order.value()).isEqualTo(7);
  }

  @Nested
  @DirtiesContext
  @SpringBootTest(
      properties = {SCHEDULE + "=true", BID_INITIAL + "=true", PRE_SPEC_INITIAL + "=true"})
  @Import({FakeBeans.class, PlainFakes.class})
  class 세_플래그를_모두_켠_앱_시작 {

    // 07.5-8 ①
    @Test
    void 정리_초기적재_공고회차_사전규격회차_제한회차_순서로_한_번씩_실행한다() {
      // Given: 앱 시작은 이미 끝남
      Fakes f = PlainFakes.fakes;

      // When / Then
      InOrder order =
          inOrder(
              f.recorder, f.bidLoader, f.preSpecLoader, f.bidRound, f.preSpecRound, f.limitRound);
      order.verify(f.recorder, times(1)).failLeftRunning(any());
      order.verify(f.bidLoader, times(1)).load();
      order.verify(f.preSpecLoader, times(1)).load();
      order.verify(f.bidRound, times(1)).runOnce();
      order.verify(f.preSpecRound, times(1)).runOnce();
      order.verify(f.limitRound, times(1)).runOnce();
    }
  }

  @Nested
  @DirtiesContext
  @SpringBootTest(properties = SCHEDULE + "=true")
  @Import({FakeBeans.class, PlainFakes.class})
  class 정기_수집_플래그만_켠_앱_시작 {

    // 07.5-8 ①
    @Test
    void 제한_회차를_한_번_바로_실행한다() {
      // Given: 앱 시작은 이미 끝남
      Fakes f = PlainFakes.fakes;

      // When / Then
      verify(f.limitRound, times(1)).runOnce();
    }
  }

  @Nested
  @ExtendWith(OutputCaptureExtension.class)
  @DirtiesContext
  @SpringBootTest(properties = SCHEDULE + "=true")
  @Import({FakeBeans.class, LimitRoundThrows.class})
  class 제한_회차가_예외를_던지는_앱_시작 {

    @Autowired ApplicationContext context;

    // 07.5-8 ②
    @Test
    void 앱은_시작되고_ERROR_한_줄을_남긴다(CapturedOutput output) {
      // Given: 제한 runOnce가 예외를 던지는 가짜
      // When: 앱 시작은 이미 끝남
      // Then
      assertThat(context).isNotNull();
      verify(LimitRoundThrows.fakes.limitRound, times(1)).runOnce();
      assertThat(errorLineCount(output, "제한 회차 boom")).isEqualTo(1);
    }
  }
}
