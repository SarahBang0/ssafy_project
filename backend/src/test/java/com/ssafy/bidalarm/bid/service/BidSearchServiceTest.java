package com.ssafy.bidalarm.bid.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.same;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.verify;

import com.ssafy.bidalarm.bid.domain.BidNotice;
import com.ssafy.bidalarm.bid.dto.BidSearchResponse;
import com.ssafy.bidalarm.bid.dto.BidSummary;
import com.ssafy.bidalarm.bid.mapper.CollectLogMapper;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;
import org.springframework.test.util.ReflectionTestUtils;

@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class BidSearchServiceTest {

  @Mock BidSearchReader bidSearchReader;
  @Mock CollectLogMapper collectLogMapper;

  @InjectMocks BidSearchService bidSearchService;

  @BeforeEach
  void 기본값_빈_결과와_기준시각_없음() {
    given(bidSearchReader.read(any())).willReturn(new BidSearchResult(0, List.of()));
    given(collectLogMapper.findLastBidSuccessEnd()).willReturn(Optional.empty());
  }

  private BidNotice notice(String no) {
    BidNotice n = new BidNotice();
    ReflectionTestUtils.setField(n, "bidNo", no);
    ReflectionTestUtils.setField(n, "bidOrd", "000");
    ReflectionTestUtils.setField(n, "title", "제목-" + no);
    return n;
  }

  private BidSearchCondition condition(int page, int size) {
    BidSearchCondition c = new BidSearchCondition();
    c.setPage(page);
    c.setSize(size);
    return c;
  }

  @Test
  @DisplayName("1. 조회 결과가 items·page·size·totalCount·collectedAt으로 조립된다")
  void 조회_결과가_응답으로_조립된다() {
    BidNotice a = notice("A");
    BidNotice b = notice("B");
    LocalDateTime end = LocalDateTime.of(2026, 12, 3, 8, 0);
    BidSearchCondition cond = condition(2, 10);
    given(bidSearchReader.read(cond)).willReturn(new BidSearchResult(25, List.of(a, b)));
    given(collectLogMapper.findLastBidSuccessEnd()).willReturn(Optional.of(end));

    BidSearchResponse res = bidSearchService.search(cond);

    assertThat(res.items()).containsExactly(BidSummary.from(a), BidSummary.from(b));
    assertThat(res.page()).isEqualTo(2);
    assertThat(res.size()).isEqualTo(10);
    assertThat(res.totalCount()).isEqualTo(25);
    assertThat(res.collectedAt()).isEqualTo(end);
  }

  @Test
  @DisplayName("2. 조회에 같은 조건 객체가 그대로 넘어간다")
  void 조회에_같은_조건_객체가_넘어간다() {
    BidSearchCondition cond = condition(1, 20);

    bidSearchService.search(cond);

    verify(bidSearchReader).read(same(cond));
  }

  @Test
  @DisplayName("3. 기본 조건이면 page 1, size 20이다")
  void 기본_조건이면_page_1_size_20이다() {
    BidSearchResponse res = bidSearchService.search(new BidSearchCondition());

    assertThat(res.page()).isEqualTo(1);
    assertThat(res.size()).isEqualTo(20);
  }

  @Test
  @DisplayName("4. 기준 시각이 없으면 collectedAt만 null이고 나머지는 정상이다")
  void 기준_시각이_없으면_collectedAt만_null이다() {
    BidNotice a = notice("A");
    BidSearchCondition cond = condition(1, 20);
    given(bidSearchReader.read(cond)).willReturn(new BidSearchResult(1, List.of(a)));
    given(collectLogMapper.findLastBidSuccessEnd()).willReturn(Optional.empty());

    BidSearchResponse res = bidSearchService.search(cond);

    assertThat(res.collectedAt()).isNull();
    assertThat(res.items()).containsExactly(BidSummary.from(a));
    assertThat(res.page()).isEqualTo(1);
    assertThat(res.size()).isEqualTo(20);
    assertThat(res.totalCount()).isEqualTo(1);
  }

  @Test
  @DisplayName("5. 조회 결과가 0건이면 items는 빈 목록이고 totalCount는 0이다")
  void 조회_결과_0건이면_빈_목록과_0이다() {
    BidSearchResponse res = bidSearchService.search(new BidSearchCondition());

    assertThat(res.items()).isNotNull().isEmpty();
    assertThat(res.totalCount()).isZero();
  }

  @Test
  @DisplayName("6. 범위를 넘은 페이지면 items는 빈 목록이고 totalCount·page는 그대로다")
  void 범위를_넘은_페이지면_빈_목록이고_전체_건수는_유지된다() {
    BidSearchCondition cond = condition(4, 10);
    given(bidSearchReader.read(cond)).willReturn(new BidSearchResult(25, List.of()));

    BidSearchResponse res = bidSearchService.search(cond);

    assertThat(res.items()).isNotNull().isEmpty();
    assertThat(res.totalCount()).isEqualTo(25);
    assertThat(res.page()).isEqualTo(4);
  }

  @Test
  @DisplayName("7. 조회가 예외를 던지면 같은 예외가 그대로 나간다")
  void 조회_예외는_그대로_나간다() {
    RuntimeException ex = new RuntimeException("조회 실패");
    given(bidSearchReader.read(any())).willThrow(ex);

    assertThatThrownBy(() -> bidSearchService.search(new BidSearchCondition())).isSameAs(ex);
  }
}
