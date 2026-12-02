package com.ssafy.bidalarm.watch.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.ResultActions;

/**
 * FR-WATCH-01.3 홈 카드 {@code watched}. 시계는 KST 2026-12-03 10:00 고정이라 「오늘 올라온」은 noticedAt이 12-03이고 마감
 * 전, 「마감 임박」은 마감이 12-03 10:00 ~ 12-07 00:00 전.
 */
class WatchedCardHomeTest extends WatchedCardTestBase {

  private static final String TODAY_NOTICED = "2026-12-03 08:00:00";
  private static final String YESTERDAY_NOTICED = "2026-12-02 08:00:00";
  private static final String CLOSE_SOON = "2026-12-04 10:00:00";
  private static final String CLOSE_LATER = "2026-12-20 10:00:00";

  @Test
  @DisplayName("[1] 우리 회사가 찜한 공고 카드는 watched true, 안 찜한 카드는 false")
  void 찜한_공고_카드만_watched가_true다() throws Exception {
    insertCard(CARD_A, TODAY_NOTICED, CLOSE_LATER);
    insertCard(CARD_B, TODAY_NOTICED, CLOSE_LATER);
    insertBidWatch(COMPANY_A, CARD_A, KIM);

    ResultActions result = getHome(김철수()).andExpect(status().isOk());

    assertThat(homeWatched(result, "today"))
        .containsEntry(CARD_A, true)
        .containsEntry(CARD_B, false);
  }

  @Test
  @DisplayName("[3] 다른 회사만 찜한 공고 카드는 watched false")
  void 다른_회사가_찜한_공고_카드는_false다() throws Exception {
    insertCard(CARD_A, TODAY_NOTICED, CLOSE_LATER);
    insertBidWatch(COMPANY_B, CARD_A, PARK);

    ResultActions result = getHome(김철수()).andExpect(status().isOk());

    assertThat(homeWatched(result, "today")).containsEntry(CARD_A, false);
  }

  @Test
  @DisplayName("[4] 같은 회사 다른 회원(이영희)이 찜해도 김철수에게 watched true")
  void 같은_회사_동료가_찜해도_true다() throws Exception {
    insertCard(CARD_A, TODAY_NOTICED, CLOSE_LATER);
    insertBidWatch(COMPANY_A, CARD_A, LEE);

    ResultActions result = getHome(김철수()).andExpect(status().isOk());

    assertThat(homeWatched(result, "today")).containsEntry(CARD_A, true);
  }

  @Test
  @DisplayName("[5] 헤더 없이 홈을 부르면 모든 카드 watched false, 찜 조회는 0번")
  void 헤더_없으면_모두_false이고_찜_조회가_없다() throws Exception {
    insertCard(CARD_A, TODAY_NOTICED, CLOSE_LATER);
    insertCard(CARD_B, TODAY_NOTICED, CLOSE_LATER);
    insertBidWatch(COMPANY_A, CARD_A, KIM);

    ResultActions result = getHome(null).andExpect(status().isOk());

    assertThat(homeWatched(result, "today"))
        .containsEntry(CARD_A, false)
        .containsEntry(CARD_B, false);
    verifyWatchLookupNever();
  }

  @Test
  @DisplayName("[6] 잘못된 토큰이면 홈은 401 (기존 동작 그대로)")
  void 잘못된_토큰이면_홈은_401이다() throws Exception {
    getHome("Bearer not-a-token").andExpect(status().isUnauthorized());
  }

  @Test
  @DisplayName("[7] 한 공고가 마감 임박과 오늘 올라온 두 구역에 다 있으면 둘 다 watched true")
  void 두_구역에_다_있는_공고는_두_곳_모두_true다() throws Exception {
    insertCard(CARD_A, TODAY_NOTICED, CLOSE_SOON);
    insertBidWatch(COMPANY_A, CARD_A, KIM);

    ResultActions result = getHome(김철수()).andExpect(status().isOk());

    assertThat(homeWatched(result, "closingSoon")).containsEntry(CARD_A, true);
    assertThat(homeWatched(result, "today")).containsEntry(CARD_A, true);
  }

  @Test
  @DisplayName("[8] 포기한 찜도 watched true")
  void 포기한_찜도_true다() throws Exception {
    insertCard(CARD_A, TODAY_NOTICED, CLOSE_LATER);
    insertBidWatch(COMPANY_A, CARD_A, KIM, "NOTICE", "2026-12-01 10:00:00", null);

    ResultActions result = getHome(김철수()).andExpect(status().isOk());

    assertThat(homeWatched(result, "today")).containsEntry(CARD_A, true);
  }

  @Test
  @DisplayName("[9] 같은 회사가 사전규격만 찜했으면 공고 카드는 watched false")
  void 사전규격만_찜했으면_공고_카드는_false다() throws Exception {
    insertCard(CARD_A, TODAY_NOTICED, CLOSE_LATER);
    insertPreSpecWatch(COMPANY_A, PRE_SPEC, KIM);

    ResultActions result = getHome(김철수()).andExpect(status().isOk());

    assertThat(homeWatched(result, "today")).containsEntry(CARD_A, false);
  }

  @Test
  @DisplayName("[10] 홈의 두 구역에 카드가 있어도 찜 조회는 한 번, 두 구역 공고번호를 모두 넘긴다")
  void 홈은_두_구역을_묶어_찜을_한_번만_조회한다() throws Exception {
    insertCard(CARD_A, YESTERDAY_NOTICED, CLOSE_SOON); // 마감 임박에만
    insertCard(CARD_B, TODAY_NOTICED, CLOSE_LATER); // 오늘 올라온에만
    insertBidWatch(COMPANY_A, CARD_A, KIM);

    ResultActions result = getHome(김철수()).andExpect(status().isOk());

    assertThat(homeWatched(result, "closingSoon")).containsEntry(CARD_A, true);
    assertThat(homeWatched(result, "today")).containsEntry(CARD_B, false);
    Lookup lookup = verifyWatchLookupOnce();
    assertThat(lookup.companyId()).isEqualTo(COMPANY_A);
    assertThat(lookup.bidNos()).contains(CARD_A, CARD_B);
  }

  @Test
  @DisplayName("[10] 로그인했어도 카드가 0장이면 찜 조회는 0번")
  void 홈에_카드가_없으면_찜_조회가_없다() throws Exception {
    // 두 구역에 이 테스트의 카드가 없다 (찜 조회가 없다는 것만 본다. 다른 카드가 남아 있지 않게 구역 조건에 안 맞는 공고만 둔다).
    insertCard(CARD_A, YESTERDAY_NOTICED, CLOSE_LATER);

    ResultActions result = getHome(김철수()).andExpect(status().isOk());

    assertThat(homeWatched(result, "closingSoon")).isEmpty();
    assertThat(homeWatched(result, "today")).isEmpty();
    verifyWatchLookupNever();
  }
}
