package com.ssafy.bidalarm.notification.scheduler;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.ssafy.bidalarm.notification.service.AgencyNewBidNotifier;
import com.ssafy.bidalarm.notification.service.MatchNewBidNotifier;
import com.ssafy.bidalarm.notification.service.PreSpecBidOpenedNotifier;
import com.ssafy.bidalarm.notification.service.WatchChangeNotifier;
import com.ssafy.bidalarm.notification.service.WatchDeadlineNotifier;
import java.util.Arrays;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InOrder;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.scheduling.annotation.Scheduled;

/** FR-NOTI-01.7 알림 정기 실행. */
@ExtendWith(OutputCaptureExtension.class)
class NotificationSchedulerTest {

  private PreSpecBidOpenedNotifier opened;
  private WatchDeadlineNotifier deadline;
  private WatchChangeNotifier change;
  private MatchNewBidNotifier match;
  private AgencyNewBidNotifier agency;
  private NotificationScheduler scheduler;

  @BeforeEach
  void setUp() {
    opened = mock(PreSpecBidOpenedNotifier.class);
    deadline = mock(WatchDeadlineNotifier.class);
    change = mock(WatchChangeNotifier.class);
    match = mock(MatchNewBidNotifier.class);
    agency = mock(AgencyNewBidNotifier.class);
    scheduler = new NotificationScheduler(opened, deadline, change, match, agency);
  }

  private List<String> infoLines(CapturedOutput output) {
    return Arrays.stream(output.getAll().split("\\R"))
        .filter(line -> line.contains("INFO") && line.contains("연결"))
        .toList();
  }

  // 01.7-1
  @Test
  void run은_KST_짝수_시_40분_cron이고_기동_즉시_실행_설정이_없다() throws Exception {
    // Given / When
    Scheduled scheduled =
        NotificationScheduler.class.getMethod("run").getAnnotation(Scheduled.class);

    // Then
    assertThat(scheduled).isNotNull();
    assertThat(scheduled.cron()).isEqualTo("0 40 0/2 * * *");
    assertThat(scheduled.zone()).isEqualTo("Asia/Seoul");
    assertThat(scheduled.fixedDelay()).isEqualTo(-1L);
    assertThat(scheduled.fixedDelayString()).isEmpty();
    assertThat(scheduled.initialDelay()).isEqualTo(-1L);
    assertThat(scheduled.initialDelayString()).isEmpty();
  }

  // 01.7-2
  @Test
  void 클래스는_collect_schedule_enabled가_true일_때만_켜진다() {
    // Given / When
    ConditionalOnProperty conditional =
        NotificationScheduler.class.getAnnotation(ConditionalOnProperty.class);

    // Then
    assertThat(conditional).isNotNull();
    assertThat(conditional.name()).containsExactly("collect.schedule.enabled");
    assertThat(conditional.havingValue()).isEqualTo("true");
  }

  // 01.7-3
  @Test
  void 알림_4종이_모두_정상이면_연결_마감_변경_맞춤_순서로_한_번씩_부른다() {
    // Given
    when(opened.run()).thenReturn(1);
    when(deadline.run()).thenReturn(2);
    when(change.run()).thenReturn(3);
    when(match.run()).thenReturn(4);

    // When
    scheduler.run();

    // Then
    InOrder order = inOrder(opened, deadline, change, match);
    order.verify(opened, times(1)).run();
    order.verify(deadline, times(1)).run();
    order.verify(change, times(1)).run();
    order.verify(match, times(1)).run();
  }

  // 01.7-4
  @Test
  void 마감_알림이_예외여도_뒤_알림을_부르고_WARN_한_줄을_남기며_run은_던지지_않는다(CapturedOutput output) {
    // Given
    when(deadline.run()).thenThrow(new RuntimeException("마감 오류"));

    // When
    assertThatCode(scheduler::run).doesNotThrowAnyException();

    // Then
    verify(change, times(1)).run();
    verify(match, times(1)).run();
    long warnLines =
        Arrays.stream(output.getAll().split("\\R"))
            .filter(line -> line.contains("WARN") && line.contains("마감 오류"))
            .count();
    assertThat(warnLines).isEqualTo(1);
  }

  // 01.7-5
  @Test
  void 종류별_건수를_INFO_한_줄에_남긴다(CapturedOutput output) {
    // Given
    when(opened.run()).thenReturn(1);
    when(deadline.run()).thenReturn(2);
    when(change.run()).thenReturn(3);
    when(match.run()).thenReturn(4);

    // When
    scheduler.run();

    // Then
    List<String> lines = infoLines(output);
    assertThat(lines).hasSize(1);
    assertThat(lines.get(0)).contains("연결 1").contains("마감 2").contains("변경·취소 3").contains("맞춤 4");
  }

  // 01.7-6
  @Test
  void 마감이_실패해도_INFO_한_줄은_남고_마감_칸은_실패다(CapturedOutput output) {
    // Given
    when(opened.run()).thenReturn(1);
    when(deadline.run()).thenThrow(new RuntimeException("마감 오류"));
    when(change.run()).thenReturn(3);
    when(match.run()).thenReturn(4);

    // When
    scheduler.run();

    // Then
    List<String> lines = infoLines(output);
    assertThat(lines).hasSize(1);
    assertThat(lines.get(0))
        .contains("연결 1")
        .contains("마감 실패")
        .contains("변경·취소 3")
        .contains("맞춤 4");
  }

  // 03.8-1
  @Test
  void 다섯_알림이_모두_정상이면_맞춤_다음에_기관을_부르고_끝_로그에_기관_건수가_있다(CapturedOutput output) {
    // Given
    when(opened.run()).thenReturn(1);
    when(deadline.run()).thenReturn(2);
    when(change.run()).thenReturn(3);
    when(match.run()).thenReturn(4);
    when(agency.run()).thenReturn(5);

    // When
    scheduler.run();

    // Then
    InOrder order = inOrder(opened, deadline, change, match, agency);
    order.verify(opened, times(1)).run();
    order.verify(deadline, times(1)).run();
    order.verify(change, times(1)).run();
    order.verify(match, times(1)).run();
    order.verify(agency, times(1)).run();
    List<String> lines = infoLines(output);
    assertThat(lines).hasSize(1);
    assertThat(lines.get(0)).contains("맞춤 4").contains("기관 5");
  }

  // 03.8-2
  @Test
  void 기관_알림이_예외여도_앞_네_단계는_끝나고_WARN_한_줄과_끝_로그에_기관_실패가_남는다(CapturedOutput output) {
    // Given
    when(opened.run()).thenReturn(1);
    when(deadline.run()).thenReturn(2);
    when(change.run()).thenReturn(3);
    when(match.run()).thenReturn(4);
    when(agency.run()).thenThrow(new RuntimeException("기관 오류"));

    // When
    assertThatCode(scheduler::run).doesNotThrowAnyException();

    // Then
    verify(opened, times(1)).run();
    verify(deadline, times(1)).run();
    verify(change, times(1)).run();
    verify(match, times(1)).run();
    long warnLines =
        Arrays.stream(output.getAll().split("\\R"))
            .filter(line -> line.contains("WARN") && line.contains("기관 오류"))
            .count();
    assertThat(warnLines).isEqualTo(1);
    List<String> lines = infoLines(output);
    assertThat(lines).hasSize(1);
    assertThat(lines.get(0)).contains("맞춤 4").contains("기관 실패");
  }

  // 03.8-3
  @Test
  void 맞춤_알림이_예외여도_기관_알림은_그래도_돈다() {
    // Given
    when(match.run()).thenThrow(new RuntimeException("맞춤 오류"));

    // When
    assertThatCode(scheduler::run).doesNotThrowAnyException();

    // Then
    verify(agency, times(1)).run();
  }
}
