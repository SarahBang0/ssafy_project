package com.ssafy.bidalarm.watch.controller;

import static org.assertj.core.api.Assertions.assertThat;

import com.ssafy.bidalarm.global.auth.AuthMember;
import com.ssafy.bidalarm.prespec.dto.PreSpecDetail;
import com.ssafy.bidalarm.watch.service.WatchedPreSpecMarker;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

/** FR-PRESPEC-01.6 케이스 1~5: 실제 H2 매퍼로 사전규격 상세에 찜·메모를 채운다. 시드는 WatchApiTestBase를 쓴다. */
class WatchedPreSpecMarkerTest extends WatchApiTestBase {

  private static final String MEMO = "제안서 준비";

  @Autowired WatchedPreSpecMarker marker;

  private static PreSpecDetail 상세() {
    return new PreSpecDetail(
        PRE_SPEC, "사전규격 제목", null, null, null, null, null, null, List.of(), List.of(), null, null,
        null, false, null);
  }

  private static AuthMember 회사A회원() {
    return new AuthMember(KIM, COMPANY_A, "OWNER");
  }

  @Test
  void 같은_회사_다른_구성원이_메모와_함께_찜했으면_watched_true이고_메모가_나온다() {
    insertPreSpecWatch(COMPANY_A, PRE_SPEC, LEE, MEMO);

    PreSpecDetail result = marker.mark(회사A회원(), 상세());

    assertThat(result.watched()).isTrue();
    assertThat(result.memo()).isEqualTo(MEMO);
  }

  @Test
  void 메모_없이_찜했으면_watched_true이고_메모는_null이다() {
    insertPreSpecWatch(COMPANY_A, PRE_SPEC, KIM);

    PreSpecDetail result = marker.mark(회사A회원(), 상세());

    assertThat(result.watched()).isTrue();
    assertThat(result.memo()).isNull();
  }

  @Test
  void 다른_회사만_찜했으면_watched_false이고_메모는_null이다() {
    insertPreSpecWatch(COMPANY_B, PRE_SPEC, PARK, "박민수 회사 메모");

    PreSpecDetail result = marker.mark(회사A회원(), 상세());

    assertThat(result.watched()).isFalse();
    assertThat(result.memo()).isNull();
  }

  @Test
  void 아무도_찜하지_않았으면_watched_false이고_메모는_null이다() {
    PreSpecDetail result = marker.mark(회사A회원(), 상세());

    assertThat(result.watched()).isFalse();
    assertThat(result.memo()).isNull();
  }

  @Test
  void 포기한_찜도_watched_true이고_메모가_그대로다() {
    long watchId = insertPreSpecWatch(COMPANY_A, PRE_SPEC, KIM, MEMO);
    jdbc.update("UPDATE watch SET gave_up_at = '2026-12-01 10:00:00' WHERE id = ?", watchId);

    PreSpecDetail result = marker.mark(회사A회원(), 상세());

    assertThat(result.watched()).isTrue();
    assertThat(result.memo()).isEqualTo(MEMO);
  }

  @Test
  void 찜_행에_공고번호도_함께_있어도_사전규격번호로_찾아_watched_true이다() {
    jdbc.update(
        "INSERT INTO watch (company_id, bid_no, pre_spec_no, status, memo, created_by, updated_by,"
            + " created_at, updated_at) VALUES (?, ?, ?, 'NOTICE', ?, ?, ?, '2026-11-30 09:00:00',"
            + " '2026-11-30 09:00:00')",
        COMPANY_A,
        MAIN,
        PRE_SPEC,
        MEMO,
        KIM,
        KIM);

    PreSpecDetail result = marker.mark(회사A회원(), 상세());

    assertThat(result.watched()).isTrue();
  }
}
