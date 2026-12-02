package com.ssafy.bidalarm.global.client;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;

@ExtendWith(OutputCaptureExtension.class)
class G2bRetryPolicyTest {

  /** 미리 정한 결과(String) 또는 예외(RuntimeException)를 차례로 내고 호출 수를 센다. */
  static class FakeCall implements Supplier<String> {
    private final Object[] results;
    int calls = 0;

    FakeCall(Object... results) {
      this.results = results;
    }

    @Override
    public String get() {
      Object r = results[calls++];
      if (r instanceof RuntimeException e) {
        throw e;
      }
      return (String) r;
    }
  }

  /** 받은 Duration을 기록하고, interruptAt번째(1부터) 대기에서 InterruptedException을 던진다. */
  static class FakeSleeper implements G2bRetrySleeper {
    final List<Duration> slept = new ArrayList<>();
    private final int interruptAt;

    FakeSleeper() {
      this(-1);
    }

    FakeSleeper(int interruptAt) {
      this.interruptAt = interruptAt;
    }

    @Override
    public void sleep(Duration duration) throws InterruptedException {
      slept.add(duration);
      if (slept.size() == interruptAt) {
        throw new InterruptedException("테스트 인터럽트");
      }
    }
  }

  private static G2bCallException callEx(String msg) {
    return new G2bCallException(msg, new RuntimeException("원인"));
  }

  private static List<Duration> secs(long... s) {
    List<Duration> l = new ArrayList<>();
    for (long v : s) {
      l.add(Duration.ofSeconds(v));
    }
    return l;
  }

  private static long warnLines(CapturedOutput out) {
    return out.getAll().lines().filter(l -> l.contains("WARN")).count();
  }

  private static Throwable catchThrowable(Runnable r) {
    try {
      r.run();
    } catch (Throwable t) {
      return t;
    }
    return null;
  }

  @Test
  void 호출이_바로_성공하면_재시도_없이_결과를_돌려준다(CapturedOutput output) {
    FakeCall call = new FakeCall("OK");
    FakeSleeper sleeper = new FakeSleeper();
    RetryCounter counter = new RetryCounter();

    String result = new G2bRetryPolicy(sleeper).call(call, counter);

    assertThat(result).isEqualTo("OK");
    assertThat(call.calls).isEqualTo(1);
    assertThat(counter.count()).isZero();
    assertThat(sleeper.slept).isEmpty();
    assertThat(warnLines(output)).isZero();
  }

  @Test
  void 호출_실패_두번_뒤_성공하면_5초_15초_기다리고_경고를_남긴다(CapturedOutput output) {
    FakeCall call = new FakeCall(callEx("실패1"), callEx("실패2"), "OK");
    FakeSleeper sleeper = new FakeSleeper();
    RetryCounter counter = new RetryCounter();

    String result = new G2bRetryPolicy(sleeper).call(call, counter);

    assertThat(result).isEqualTo("OK");
    assertThat(call.calls).isEqualTo(3);
    assertThat(counter.count()).isEqualTo(2);
    assertThat(sleeper.slept).isEqualTo(secs(5, 15));
    assertThat(warnLines(output)).isEqualTo(2);
    assertThat(output.getAll()).contains("5초 뒤 다시 (1/3)", "실패1", "15초 뒤 다시 (2/3)", "실패2");
  }

  @Test
  void 호출이_계속_실패하면_세번_재시도한_뒤_마지막_예외를_던진다(CapturedOutput output) {
    G2bCallException e4 = callEx("실패4");
    FakeCall call = new FakeCall(callEx("실패1"), callEx("실패2"), callEx("실패3"), e4);
    FakeSleeper sleeper = new FakeSleeper();
    RetryCounter counter = new RetryCounter();
    G2bRetryPolicy policy = new G2bRetryPolicy(sleeper);

    Throwable thrown = catchThrowable(() -> policy.call(call, counter));

    assertThat(thrown).isSameAs(e4);
    assertThat(call.calls).isEqualTo(4);
    assertThat(counter.count()).isEqualTo(3);
    assertThat(sleeper.slept).isEqualTo(secs(5, 15, 45));
    assertThat(warnLines(output)).isEqualTo(3);
  }

  @Test
  void 일일_한도_초과_22는_재시도하지_않고_바로_던진다() {
    assertNoRetry(new G2bApiException("22", "한도 초과"));
  }

  @Test
  void 코드07_예외는_재시도하지_않고_바로_던진다() {
    assertNoRetry(new G2bApiException("07", "잘못된 요청"));
  }

  @Test
  void 설정_예외는_재시도하지_않고_바로_던진다() {
    assertNoRetry(new G2bConfigException("키 없음"));
  }

  @Test
  void 알_수_없는_런타임_예외는_재시도하지_않고_바로_던진다() {
    assertNoRetry(new IllegalStateException("예상 못 한 오류"));
  }

  private void assertNoRetry(RuntimeException e) {
    FakeCall call = new FakeCall(e, "OK");
    FakeSleeper sleeper = new FakeSleeper();
    RetryCounter counter = new RetryCounter();
    G2bRetryPolicy policy = new G2bRetryPolicy(sleeper);

    Throwable thrown = catchThrowable(() -> policy.call(call, counter));

    assertThat(thrown).isSameAs(e);
    assertThat(call.calls).isEqualTo(1);
    assertThat(sleeper.slept).isEmpty();
    assertThat(counter.count()).isZero();
  }

  @Test
  void 대기_중_인터럽트되면_마지막_예외를_던지고_인터럽트_표시를_남긴다() {
    G2bCallException e2 = callEx("실패2");
    FakeCall call = new FakeCall(callEx("실패1"), e2, "OK");
    FakeSleeper sleeper = new FakeSleeper(2);
    RetryCounter counter = new RetryCounter();
    G2bRetryPolicy policy = new G2bRetryPolicy(sleeper);

    try {
      Throwable thrown = catchThrowable(() -> policy.call(call, counter));

      assertThat(thrown).isSameAs(e2);
      assertThat(call.calls).isEqualTo(2);
      assertThat(counter.count()).isEqualTo(1);
      assertThat(sleeper.slept).isEqualTo(secs(5, 15));
      assertThat(Thread.currentThread().isInterrupted()).isTrue();
    } finally {
      Thread.interrupted();
    }
  }

  @Test
  void 재시도_중_22가_오면_바로_멈추고_그_예외를_던진다() {
    G2bApiException quota = new G2bApiException("22", "한도 초과");
    FakeCall call = new FakeCall(callEx("실패1"), quota, "OK");
    FakeSleeper sleeper = new FakeSleeper();
    RetryCounter counter = new RetryCounter();
    G2bRetryPolicy policy = new G2bRetryPolicy(sleeper);

    Throwable thrown = catchThrowable(() -> policy.call(call, counter));

    assertThat(thrown).isSameAs(quota);
    assertThat(call.calls).isEqualTo(2);
    assertThat(counter.count()).isEqualTo(1);
    assertThat(sleeper.slept).isEqualTo(secs(5));
  }

  @Test
  void 같은_counter로_두번_호출하면_재시도_수가_합쳐진다() {
    FakeSleeper sleeper = new FakeSleeper();
    RetryCounter counter = new RetryCounter();
    G2bRetryPolicy policy = new G2bRetryPolicy(sleeper);
    FakeCall first = new FakeCall(callEx("실패1"), "OK");
    FakeCall second = new FakeCall(callEx("a"), callEx("b"), callEx("c"), callEx("d"));

    policy.call(first, counter);
    catchThrowable(() -> policy.call(second, counter));

    assertThat(counter.count()).isEqualTo(4);
  }
}
