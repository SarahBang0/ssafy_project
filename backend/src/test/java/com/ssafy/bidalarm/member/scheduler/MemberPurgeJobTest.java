package com.ssafy.bidalarm.member.scheduler;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoMoreInteractions;
import static org.mockito.Mockito.when;

import ch.qos.logback.classic.Logger;
import ch.qos.logback.classic.spi.ILoggingEvent;
import ch.qos.logback.classic.spi.IThrowableProxy;
import ch.qos.logback.classic.spi.ThrowableProxyUtil;
import ch.qos.logback.core.read.ListAppender;
import com.ssafy.bidalarm.member.service.MemberPurgeService;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.scheduling.annotation.Scheduled;

/** FR-USER-09.5 케이스 1(매일 실행 크론·호출·로그)·3(예외 처리·로그에 이메일 없음). */
class MemberPurgeJobTest {

  private final ListAppender<ILoggingEvent> appender = new ListAppender<>();
  private Logger logger;

  @BeforeEach
  void attachAppender() {
    logger = (Logger) LoggerFactory.getLogger(MemberPurgeJob.class);
    appender.start();
    logger.addAppender(appender);
  }

  @AfterEach
  void detachAppender() {
    logger.detachAppender(appender);
  }

  private String allLogText() {
    StringBuilder text = new StringBuilder();
    for (ILoggingEvent event : appender.list) {
      text.append(event.getFormattedMessage()).append('\n');
      IThrowableProxy proxy = event.getThrowableProxy();
      if (proxy != null) {
        text.append(ThrowableProxyUtil.asString(proxy)).append('\n');
      }
    }
    return text.toString();
  }

  private MemberPurgeService failingService() {
    MemberPurgeService service = mock(MemberPurgeService.class);
    when(service.purge()).thenThrow(new IllegalStateException("지우기 실패 kim@a.com"));
    return service;
  }

  // 1
  @Test
  void 매일_실행은_크론_0시_KST로_예약되어_있다() throws Exception {
    // Given / When
    Scheduled scheduled =
        MemberPurgeJob.class.getMethod("purgeDaily").getAnnotation(Scheduled.class);

    // Then
    assertThat(scheduled).isNotNull();
    assertThat(scheduled.cron()).isEqualTo("0 0 0 * * *");
    assertThat(scheduled.zone()).isEqualTo("Asia/Seoul");
  }

  // 1
  @Test
  void 매일_실행은_지우기를_한_번만_부르고_로그에_지운_수를_남긴다() {
    // Given
    MemberPurgeService service = mock(MemberPurgeService.class);
    when(service.purge()).thenReturn(3);

    // When
    new MemberPurgeJob(service).purgeDaily();

    // Then
    verify(service, times(1)).purge();
    verifyNoMoreInteractions(service);
    assertThat(appender.list).isNotEmpty();
    assertThat(allLogText()).contains("3");
  }

  // 3
  @Test
  void 켤_때_실행이_예외여도_밖으로_나가지_않고_로그에_이메일이_없고_예외_이름이_있다() {
    // Given
    MemberPurgeJob job = new MemberPurgeJob(failingService());

    // When / Then
    assertThatCode(() -> job.run(mock(ApplicationArguments.class))).doesNotThrowAnyException();
    assertThat(allLogText()).doesNotContain("kim@a.com").contains("IllegalStateException");
  }

  // 3
  @Test
  void 매일_실행이_예외여도_밖으로_나가지_않고_로그에_이메일이_없고_예외_이름이_있다() {
    // Given
    MemberPurgeJob job = new MemberPurgeJob(failingService());

    // When / Then
    assertThatCode(job::purgeDaily).doesNotThrowAnyException();
    assertThat(allLogText()).doesNotContain("kim@a.com").contains("IllegalStateException");
  }
}
