package com.ssafy.bidalarm.bid.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.verify;

import com.ssafy.bidalarm.bid.domain.BidNotice;
import com.ssafy.bidalarm.bid.dto.BidSummary;
import com.ssafy.bidalarm.bid.dto.HomeResponse;
import com.ssafy.bidalarm.bid.mapper.CollectLogMapper;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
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
class HomeServiceTest {

  @Mock CollectLogMapper collectLogMapper;
  @Mock TodayBidReader todayBidReader;
  @Mock ClosingSoonBidReader closingSoonBidReader;

  @InjectMocks HomeService homeService;

  @BeforeEach
  void 기본값_빈_구역과_기준시각_없음() {
    given(todayBidReader.read(6)).willReturn(new HomeSection(0, List.of()));
    given(closingSoonBidReader.read(6)).willReturn(new HomeSection(0, List.of()));
    given(collectLogMapper.findLastBidSuccessEnd()).willReturn(Optional.empty());
  }

  private BidNotice notice(String no, String awardCode) {
    BidNotice n = new BidNotice();
    ReflectionTestUtils.setField(n, "bidNo", no);
    ReflectionTestUtils.setField(n, "bidOrd", "000");
    ReflectionTestUtils.setField(n, "title", "제목-" + no);
    ReflectionTestUtils.setField(n, "awardMethodCode", awardCode);
    return n;
  }

  private void todayRows(BidNotice... rows) {
    given(todayBidReader.read(6)).willReturn(new HomeSection(rows.length, List.of(rows)));
  }

  @Test
  void 오늘_구역_공고_행이_카드_필드로_그대로_변환되고_watched는_false다() {
    BidNotice n = notice("R26BK001", "낙030002");
    LocalDateTime close = LocalDateTime.of(2026, 12, 10, 10, 0);
    ReflectionTestUtils.setField(n, "demandAgencyName", "서울시");
    ReflectionTestUtils.setField(n, "estimatedPrice", 1000000L);
    ReflectionTestUtils.setField(n, "budgetAmount", 1100000L);
    ReflectionTestUtils.setField(n, "closeAt", close);
    ReflectionTestUtils.setField(n, "noticeKind", "일반");
    todayRows(n);

    HomeResponse res = homeService.getHome();

    BidSummary c = res.today().items().get(0);
    assertThat(c.bidNoticeNo()).isEqualTo("R26BK001");
    assertThat(c.bidNoticeOrd()).isEqualTo("000");
    assertThat(c.title()).isEqualTo("제목-R26BK001");
    assertThat(c.demandAgencyName()).isEqualTo("서울시");
    assertThat(c.estimatedPrice()).isEqualTo(1000000L);
    assertThat(c.budgetAmount()).isEqualTo(1100000L);
    assertThat(c.closeAt()).isEqualTo(close);
    assertThat(c.noticeKind()).isEqualTo("일반");
    assertThat(c.watched()).isFalse();
  }

  @Test
  void 카드는_score_없이_정확히_10개_필드만_가진다() {
    todayRows(notice("A", null));

    HomeResponse res = homeService.getHome();

    assertThat(res.today().items()).hasSize(1);
    assertThat(BidSummary.class.getRecordComponents()).hasSize(10);
  }

  @Test
  void 추정가격_1원_배정예산_0원은_그대로_NULL은_null로_나온다() {
    BidNotice a = notice("A", null);
    ReflectionTestUtils.setField(a, "estimatedPrice", 1L);
    ReflectionTestUtils.setField(a, "budgetAmount", 0L);
    BidNotice b = notice("B", null);
    todayRows(a, b);

    List<BidSummary> items = homeService.getHome().today().items();

    assertThat(items.get(0).estimatedPrice()).isEqualTo(1L);
    assertThat(items.get(0).budgetAmount()).isEqualTo(0L);
    assertThat(items.get(1).estimatedPrice()).isNull();
    assertThat(items.get(1).budgetAmount()).isNull();
  }

  @Test
  void 수요기관_공고종류_마감이_NULL이어도_예외없이_null로_나온다() {
    todayRows(notice("A", null));

    BidSummary c = homeService.getHome().today().items().get(0);

    assertThat(c.demandAgencyName()).isNull();
    assertThat(c.noticeKind()).isNull();
    assertThat(c.closeAt()).isNull();
  }

  @Test
  void 낙찰방법코드에_따라_isNegotiation이_정해진다() {
    todayRows(notice("A", "낙030005"), notice("B", "낙030002"), notice("C", null));

    List<BidSummary> items = homeService.getHome().today().items();

    assertThat(items.get(0).isNegotiation()).isTrue();
    assertThat(items.get(1).isNegotiation()).isFalse();
    assertThat(items.get(2).isNegotiation()).isFalse();
  }

  @Test
  void 기준_시각과_두_구역_전체_건수가_응답에_담긴다() {
    LocalDateTime base = LocalDateTime.of(2026, 12, 3, 10, 0);
    given(collectLogMapper.findLastBidSuccessEnd()).willReturn(Optional.of(base));
    List<BidNotice> six =
        List.of(
            notice("1", null),
            notice("2", null),
            notice("3", null),
            notice("4", null),
            notice("5", null),
            notice("6", null));
    given(todayBidReader.read(6)).willReturn(new HomeSection(48, six));
    given(closingSoonBidReader.read(6)).willReturn(new HomeSection(23, six));

    HomeResponse res = homeService.getHome();

    assertThat(res.collectedAt()).isEqualTo(base);
    assertThat(res.today().totalCount()).isEqualTo(48);
    assertThat(res.closingSoon().totalCount()).isEqualTo(23);
  }

  @Test
  void 기준_시각이_없으면_collectedAt만_null이고_두_구역은_정상이다() {
    given(todayBidReader.read(6)).willReturn(new HomeSection(1, List.of(notice("T", null))));
    given(closingSoonBidReader.read(6)).willReturn(new HomeSection(1, List.of(notice("C", null))));

    HomeResponse res = homeService.getHome();

    assertThat(res.collectedAt()).isNull();
    assertThat(res.today().items()).hasSize(1);
    assertThat(res.closingSoon().items()).hasSize(1);
  }

  @Test
  void 두_구역이_모두_0건이면_totalCount_0과_빈_목록이다() {
    HomeResponse res = homeService.getHome();

    assertThat(res.today().totalCount()).isZero();
    assertThat(res.today().items()).isEmpty();
    assertThat(res.closingSoon().totalCount()).isZero();
    assertThat(res.closingSoon().items()).isEmpty();
  }

  @Test
  void 두_조회_서비스를_각각_read_6으로_한_번씩_부른다() {
    homeService.getHome();

    verify(todayBidReader).read(6);
    verify(closingSoonBidReader).read(6);
  }

  @Test
  void 같은_공고가_두_조회_결과에_있으면_두_구역에_모두_담긴다() {
    BidNotice same = notice("DUP", null);
    given(todayBidReader.read(6)).willReturn(new HomeSection(1, List.of(same)));
    given(closingSoonBidReader.read(6)).willReturn(new HomeSection(1, List.of(same)));

    HomeResponse res = homeService.getHome();

    assertThat(res.today().items()).extracting(BidSummary::bidNoticeNo).containsExactly("DUP");
    assertThat(res.closingSoon().items())
        .extracting(BidSummary::bidNoticeNo)
        .containsExactly("DUP");
  }
}
