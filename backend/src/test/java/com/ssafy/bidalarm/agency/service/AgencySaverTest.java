package com.ssafy.bidalarm.agency.service;

import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;

import com.ssafy.bidalarm.agency.mapper.AgencyMapper;
import com.ssafy.bidalarm.bid.domain.CleanedBidNotice;
import java.util.List;
import org.junit.jupiter.api.Test;

/** FR-REVIEW-01.1 #755 리뷰 참고 2: 한 번에 받은 공고에 같은 코드가 여러 번 나와도 넣기는 한 번만 보낸다. */
class AgencySaverTest {

  private static CleanedBidNotice notice(String bidNo, String code, String name) {
    return new CleanedBidNotice(
        bidNo, "000", null, null, null, "공고", code, name, null, null, null, null, null, null, null,
        null, null, null, null, null, null, null, null, null, null);
  }

  @Test
  void 같은_코드의_공고가_여러_건이면_먼저_나온_이름으로_한_번만_넣는다() {
    // Given
    AgencyMapper mapper = mock(AgencyMapper.class);
    List<CleanedBidNotice> notices =
        List.of(
            notice("N1", "B1", "첫째"),
            notice("N2", "B1", "둘째"),
            notice("N3", "C1", "다른기관"),
            notice("N4", "B1", "셋째"));

    // When
    new AgencySaver(mapper).saveNew(notices);

    // Then
    verify(mapper, times(1)).insertIfAbsent("B1", "첫째");
    verify(mapper, times(1)).insertIfAbsent("C1", "다른기관");
    verify(mapper, times(2)).insertIfAbsent(anyString(), anyString());
  }

  @Test
  void 대소문자만_다른_코드는_다른_기관으로_각각_넣는다() {
    // Given
    AgencyMapper mapper = mock(AgencyMapper.class);

    // When
    new AgencySaver(mapper).saveNew(List.of(notice("N1", "ABC", "대"), notice("N2", "abc", "소")));

    // Then
    verify(mapper).insertIfAbsent("ABC", "대");
    verify(mapper).insertIfAbsent("abc", "소");
  }
}
