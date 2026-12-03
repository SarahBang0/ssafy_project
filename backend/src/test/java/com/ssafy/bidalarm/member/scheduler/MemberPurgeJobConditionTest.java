package com.ssafy.bidalarm.member.scheduler;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;

import com.ssafy.bidalarm.member.service.MemberPurgeService;
import org.junit.jupiter.api.Test;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;

/** FR-USER-09.5 케이스 5: 설정이 false이거나 없으면 매일 실행과 켤 때 실행(한 클래스)이 등록되지 않는다. */
class MemberPurgeJobConditionTest {

  private final ApplicationContextRunner runner =
      new ApplicationContextRunner()
          .withBean(MemberPurgeService.class, () -> mock(MemberPurgeService.class))
          .withUserConfiguration(MemberPurgeJob.class);

  // 5
  @Test
  void 설정이_false면_지우기_빈이_없다() {
    runner
        .withPropertyValues("member.purge.enabled=false")
        .run(
            ctx -> {
              assertThat(ctx).doesNotHaveBean(MemberPurgeJob.class);
              assertThat(ctx).doesNotHaveBean(ApplicationRunner.class);
            });
  }

  // 5
  @Test
  void 설정이_없으면_지우기_빈이_없다() {
    runner.run(
        ctx -> {
          assertThat(ctx).doesNotHaveBean(MemberPurgeJob.class);
          assertThat(ctx).doesNotHaveBean(ApplicationRunner.class);
        });
  }
}
