package com.ssafy.bidalarm.bid.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;

import com.ssafy.bidalarm.bid.domain.BidChange;
import com.ssafy.bidalarm.bid.domain.BidChangeRow;
import com.ssafy.bidalarm.bid.domain.BidChangeType;
import com.ssafy.bidalarm.bid.domain.BidNotice;
import com.ssafy.bidalarm.bid.domain.BidOrdRow;
import com.ssafy.bidalarm.bid.domain.BidStatus;
import com.ssafy.bidalarm.bid.dto.BidChangeTimelineResponse;
import com.ssafy.bidalarm.bid.mapper.BidChangeMapper;
import com.ssafy.bidalarm.bid.mapper.BidChangeReadMapper;
import com.ssafy.bidalarm.bid.mapper.CollectLogMapper;
import com.ssafy.bidalarm.global.exception.BusinessException;
import com.ssafy.bidalarm.global.exception.ErrorCode;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;
import org.springframework.test.util.ReflectionTestUtils;

/** FR-BID-05.2 변경 타임라인 서비스. */
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class BidChangeTimelineServiceTest {

  static final String NO = "R26BK01736987";
  static final LocalDateTime T0 = LocalDateTime.of(2026, 10, 20, 9, 0);
  static final LocalDateTime T1 = LocalDateTime.of(2026, 10, 25, 9, 0);

  @Mock BidNoticeFinder finder;
  @Mock BidChangeMapper changeMapper;
  @Mock BidChangeReadMapper readMapper;
  @Mock CollectLogMapper collectLogMapper;

  @InjectMocks BidChangeTimelineService service;

  private BidNotice notice() {
    BidNotice n = new BidNotice();
    ReflectionTestUtils.setField(n, "bidNo", NO);
    return n;
  }

  private void givenFound() {
    given(finder.find(NO)).willReturn(notice());
    given(collectLogMapper.findLastBidSuccessEnd()).willReturn(Optional.empty());
  }

  private BidOrdRow ord(String ord, BidStatus status, LocalDateTime at) {
    return new BidOrdRow(ord, status, at);
  }

  private BidChangeRow row(BidChangeType type, String oldV, String newV) {
    return new BidChangeRow("001", "000", type, oldV, newV, T1);
  }

  @Test
  void 공백_소문자_입력은_찾기에_그대로_넘기고_조회는_대문자_번호로_한다() {
    given(finder.find(" r26bk01736987 ")).willReturn(notice());
    given(collectLogMapper.findLastBidSuccessEnd()).willReturn(Optional.empty());
    given(readMapper.findOrds(NO)).willReturn(List.of());
    given(changeMapper.findByBidNo(NO)).willReturn(List.of());

    BidChangeTimelineResponse res = service.getTimeline(" r26bk01736987 ");

    verify(finder).find(" r26bk01736987 ");
    verify(readMapper).findOrds(NO);
    verify(changeMapper).findByBidNo(NO);
    assertThat(res.bidNoticeNo()).isEqualTo(NO);
  }

  @Test
  void 찾기가_예외를_던지면_그대로_올라가고_매퍼를_부르지_않는다() {
    BusinessException ex = new BusinessException(ErrorCode.BID_NOT_FOUND);
    given(finder.find("R26BK00000000")).willThrow(ex);

    assertThatThrownBy(() -> service.getTimeline("R26BK00000000")).isSameAs(ex);

    verifyNoInteractions(changeMapper, readMapper);
  }

  @Test
  void 입력이_잘못되면_INVALID_INPUT이_그대로_올라가고_매퍼를_부르지_않는다() {
    BusinessException ex = new BusinessException(ErrorCode.INVALID_INPUT);
    given(finder.find("   ")).willThrow(ex);

    assertThatThrownBy(() -> service.getTimeline("   ")).isSameAs(ex);

    verifyNoInteractions(changeMapper, readMapper);
  }

  @Test
  void 최신_차수가_취소면_예외_없이_빈_steps를_돌려준다() {
    givenFound();
    given(readMapper.findOrds(NO))
        .willReturn(List.of(ord("000", BidStatus.ACTIVE, T0), ord("001", BidStatus.CANCELED, T1)));
    given(changeMapper.findByBidNo(NO)).willReturn(List.of());

    BidChangeTimelineResponse res = service.getTimeline(NO);

    assertThat(res.steps()).isEmpty();
  }

  @Test
  void 변경_행이_없으면_차수_묶음만_있고_차수가_하나면_steps는_비어_있다() {
    givenFound();
    given(readMapper.findOrds(NO))
        .willReturn(List.of(ord("000", BidStatus.ACTIVE, T0), ord("001", BidStatus.ACTIVE, T1)));
    given(changeMapper.findByBidNo(NO)).willReturn(List.of());

    BidChangeTimelineResponse two = service.getTimeline(NO);

    assertThat(two.steps()).hasSize(1);
    assertThat(two.steps().get(0).bidNoticeOrd()).isEqualTo("001");
    assertThat(two.steps().get(0).changes()).isEmpty();

    given(readMapper.findOrds(NO)).willReturn(List.of(ord("000", BidStatus.ACTIVE, T0)));

    assertThat(service.getTimeline(NO).steps()).isEmpty();
  }

  @Test
  void 일시_값만_뒤에_플러스_0900이_붙고_나머지는_그대로다() {
    givenFound();
    given(readMapper.findOrds(NO))
        .willReturn(List.of(ord("000", BidStatus.ACTIVE, T0), ord("001", BidStatus.ACTIVE, T1)));
    given(changeMapper.findByBidNo(NO))
        .willReturn(
            List.of(
                row(BidChangeType.CLOSE_AT, "2026-10-20T10:00:00", "2026-11-11T10:00:00"),
                row(BidChangeType.OPEN_AT, null, "2026-11-12T10:00:00"),
                row(BidChangeType.ESTIMATED_PRICE, "1401818182", "1500000000"),
                row(BidChangeType.TITLE, "옛 제목", "새 제목"),
                row(BidChangeType.ATTACHMENT_ADDED, null, "공고서.hwp")));

    List<BidChange> changes = service.getTimeline(NO).steps().get(0).changes();

    assertThat(changes)
        .containsExactly(
            new BidChange(
                BidChangeType.CLOSE_AT, "2026-10-20T10:00:00+09:00", "2026-11-11T10:00:00+09:00"),
            new BidChange(BidChangeType.OPEN_AT, null, "2026-11-12T10:00:00+09:00"),
            new BidChange(BidChangeType.ESTIMATED_PRICE, "1401818182", "1500000000"),
            new BidChange(BidChangeType.TITLE, "옛 제목", "새 제목"),
            new BidChange(BidChangeType.ATTACHMENT_ADDED, null, "공고서.hwp"));
  }

  @Test
  void 기준시각이_있으면_그_값을_없으면_null을_돌려주고_나머지는_정상이다() {
    given(finder.find(NO)).willReturn(notice());
    given(readMapper.findOrds(NO))
        .willReturn(List.of(ord("000", BidStatus.ACTIVE, T0), ord("001", BidStatus.ACTIVE, T1)));
    given(changeMapper.findByBidNo(NO)).willReturn(List.of());
    LocalDateTime end = LocalDateTime.of(2026, 12, 3, 10, 0);
    given(collectLogMapper.findLastBidSuccessEnd()).willReturn(Optional.of(end));

    BidChangeTimelineResponse with = service.getTimeline(NO);

    assertThat(with.collectedAt()).isEqualTo(end);
    assertThat(with.steps()).hasSize(1);

    given(collectLogMapper.findLastBidSuccessEnd()).willReturn(Optional.empty());

    BidChangeTimelineResponse without = service.getTimeline(NO);

    assertThat(without.collectedAt()).isNull();
    assertThat(without.bidNoticeNo()).isEqualTo(NO);
    assertThat(without.steps()).hasSize(1);
  }
}
