package com.ssafy.bidalarm.bid.scheduler;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;

import com.ssafy.bidalarm.bid.service.BidCollectRound;
import com.ssafy.bidalarm.bid.service.CollectLogRecorder;
import com.ssafy.bidalarm.bid.service.InitialBidLoader;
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
import org.springframework.test.annotation.DirtiesContext;

/** FR-DATA-05.8 앱 시작 순서·바로 한 회차. 앱을 실제로 시작하고 가짜로 호출을 센다. */
class StartupOrderTest {

  private static final String SCHEDULE = "collect.schedule.enabled";
  private static final String BID_INITIAL = "collect.initial-load.enabled";
  private static final String PRE_SPEC_INITIAL = "collect.initial-load.prespec.enabled";

  /** 앱 시작에 쓰이는 다섯 가짜. */
  static class Fakes {
    final CollectLogRecorder recorder = mock(CollectLogRecorder.class);
    final InitialBidLoader bidLoader = mock(InitialBidLoader.class);
    final InitialPreSpecLoader preSpecLoader = mock(InitialPreSpecLoader.class);
    final BidCollectRound bidRound = mock(BidCollectRound.class);
    final PreSpecCollectRound preSpecRound = mock(PreSpecCollectRound.class);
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
  static class BidRoundThrows {
    static Fakes fakes;

    @Bean
    Fakes fakes() {
      fakes = new Fakes();
      doThrow(new IllegalStateException("공고 회차 boom")).when(fakes.bidRound).runOnce();
      return fakes;
    }
  }

  @TestConfiguration
  static class PreSpecRoundThrows {
    static Fakes fakes;

    @Bean
    Fakes fakes() {
      fakes = new Fakes();
      doThrow(new IllegalStateException("사전규격 회차 boom")).when(fakes.preSpecRound).runOnce();
      return fakes;
    }
  }

  private static long errorLineCount(CapturedOutput output, String message) {
    return Arrays.stream(output.getAll().split("\\R"))
        .filter(line -> line.contains("ERROR") && line.contains(message))
        .count();
  }

  @Nested
  @DirtiesContext
  @SpringBootTest(
      properties = {SCHEDULE + "=true", BID_INITIAL + "=true", PRE_SPEC_INITIAL + "=true"})
  @Import({FakeBeans.class, PlainFakes.class})
  class 세_플래그를_모두_켠_앱_시작 {

    // 05.8-5
    @Test
    void 정리_공고초기적재_사전규격초기적재_공고회차_사전규격회차_순서로_한_번씩_실행한다() {
      // Given: 앱 시작은 이미 끝남
      Fakes f = PlainFakes.fakes;

      // When / Then
      InOrder order = inOrder(f.recorder, f.bidLoader, f.preSpecLoader, f.bidRound, f.preSpecRound);
      order.verify(f.recorder, times(1)).failLeftRunning(any());
      order.verify(f.bidLoader, times(1)).load();
      order.verify(f.preSpecLoader, times(1)).load();
      order.verify(f.bidRound, times(1)).runOnce();
      order.verify(f.preSpecRound, times(1)).runOnce();
    }
  }

  @Nested
  @DirtiesContext
  @SpringBootTest(properties = SCHEDULE + "=true")
  @Import({FakeBeans.class, PlainFakes.class})
  class 정기_수집_플래그만_켠_앱_시작 {

    // 05.8-6 ①
    @Test
    void 공고와_사전규격_회차를_한_번씩_바로_실행한다() {
      // Given: 앱 시작은 이미 끝남
      Fakes f = PlainFakes.fakes;

      // When / Then
      verify(f.bidRound, times(1)).runOnce();
      verify(f.preSpecRound, times(1)).runOnce();
    }
  }

  @Nested
  @DirtiesContext
  @SpringBootTest(properties = {BID_INITIAL + "=true", PRE_SPEC_INITIAL + "=true"})
  @Import({FakeBeans.class, PlainFakes.class})
  class 초기_적재_플래그_둘만_켠_앱_시작 {

    // 05.8-6 ②
    @Test
    void 회차는_실행하지_않는다() {
      // Given: 앱 시작은 이미 끝남
      Fakes f = PlainFakes.fakes;

      // When / Then
      verify(f.bidRound, never()).runOnce();
      verify(f.preSpecRound, never()).runOnce();
    }
  }

  @Nested
  @ExtendWith(OutputCaptureExtension.class)
  @DirtiesContext
  @SpringBootTest(properties = SCHEDULE + "=true")
  @Import({FakeBeans.class, BidRoundThrows.class})
  class 공고_회차가_예외를_던지는_앱_시작 {

    @Autowired ApplicationContext context;

    // 05.8-7 ①
    @Test
    void 앱은_시작되고_ERROR_한_줄을_남기며_사전규격_회차는_한_번_실행한다(CapturedOutput output) {
      // Given: 공고 runOnce가 예외를 던지는 가짜
      // When: 앱 시작은 이미 끝남
      // Then
      assertThat(context).isNotNull();
      verify(BidRoundThrows.fakes.bidRound, times(1)).runOnce();
      assertThat(errorLineCount(output, "공고 회차 boom")).isEqualTo(1);
      verify(BidRoundThrows.fakes.preSpecRound, times(1)).runOnce();
    }
  }

  @Nested
  @ExtendWith(OutputCaptureExtension.class)
  @DirtiesContext
  @SpringBootTest(properties = SCHEDULE + "=true")
  @Import({FakeBeans.class, PreSpecRoundThrows.class})
  class 사전규격_회차가_예외를_던지는_앱_시작 {

    @Autowired ApplicationContext context;

    // 05.8-7 ②
    @Test
    void 앱은_시작되고_ERROR_한_줄을_남기며_공고_회차는_한_번_실행한다(CapturedOutput output) {
      // Given: 사전규격 runOnce가 예외를 던지는 가짜
      // When: 앱 시작은 이미 끝남
      // Then
      assertThat(context).isNotNull();
      verify(PreSpecRoundThrows.fakes.preSpecRound, times(1)).runOnce();
      assertThat(errorLineCount(output, "사전규격 회차 boom")).isEqualTo(1);
      verify(PreSpecRoundThrows.fakes.bidRound, times(1)).runOnce();
    }
  }
}
