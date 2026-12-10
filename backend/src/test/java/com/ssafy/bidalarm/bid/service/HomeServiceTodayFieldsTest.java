package com.ssafy.bidalarm.bid.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.BDDMockito.given;

import com.ssafy.bidalarm.bid.domain.BidNotice;
import com.ssafy.bidalarm.bid.dto.BidSummary;
import com.ssafy.bidalarm.bid.dto.HomeFieldResponse;
import com.ssafy.bidalarm.bid.dto.HomeResponse;
import com.ssafy.bidalarm.bid.mapper.CollectLogMapper;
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

/** BUG-1348 홈 오늘 구역의 분야 카드 조립. */
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class HomeServiceTodayFieldsTest {

  @Mock CollectLogMapper collectLogMapper;
  @Mock TodayBidReader todayBidReader;
  @Mock ClosingSoonBidReader closingSoonBidReader;

  @InjectMocks HomeService homeService;

  @BeforeEach
  void 기본값() {
    given(closingSoonBidReader.read(6)).willReturn(new HomeSection(0, List.of()));
    given(collectLogMapper.findLastBidSuccessEnd()).willReturn(Optional.empty());
  }

  private BidNotice notice(String no) {
    BidNotice n = new BidNotice();
    ReflectionTestUtils.setField(n, "bidNo", no);
    ReflectionTestUtils.setField(n, "bidOrd", "000");
    ReflectionTestUtils.setField(n, "title", "제목-" + no);
    return n;
  }

  @Test
  void 분야_둘이_이름_건수_카드목록으로_변환되고_건수와_목록은_그대로다() {
    BidNotice top = notice("T1");
    given(todayBidReader.read(6)).willReturn(new HomeSection(9, List.of(top)));
    given(todayBidReader.readFields())
        .willReturn(
            List.of(
                new TodayField("토목공사", 5, List.of(notice("F1"), notice("F2"))),
                new TodayField("전기공사", 2, List.of(notice("F3")))));

    HomeResponse res = homeService.getHome();

    assertThat(res.today().totalCount()).isEqualTo(9);
    assertThat(res.today().items()).extracting(BidSummary::bidNoticeNo).containsExactly("T1");
    assertThat(res.today().fields())
        .extracting(HomeFieldResponse::name)
        .containsExactly("토목공사", "전기공사");
    assertThat(res.today().fields()).extracting(HomeFieldResponse::count).containsExactly(5L, 2L);
    assertThat(res.today().fields().get(0).items())
        .extracting(BidSummary::bidNoticeNo)
        .containsExactly("F1", "F2");
    assertThat(res.today().fields().get(1).items())
        .extracting(BidSummary::bidNoticeNo)
        .containsExactly("F3");
  }

  @Test
  void 분야가_없으면_fields는_null이_아닌_빈_리스트다() {
    given(todayBidReader.read(6)).willReturn(new HomeSection(0, List.of()));
    given(todayBidReader.readFields()).willReturn(List.of());

    HomeResponse res = homeService.getHome();

    assertThat(res.today().fields()).isNotNull().isEmpty();
  }
}
