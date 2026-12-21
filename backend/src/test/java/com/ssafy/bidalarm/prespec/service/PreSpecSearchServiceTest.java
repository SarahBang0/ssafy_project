package com.ssafy.bidalarm.prespec.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.BDDMockito.given;

import com.ssafy.bidalarm.bid.mapper.CollectLogMapper;
import com.ssafy.bidalarm.prespec.domain.PreSpec;
import com.ssafy.bidalarm.prespec.dto.PreSpecSearchResponse;
import com.ssafy.bidalarm.prespec.dto.PreSpecSummary;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

/** FR-BID-02.35 사전규격 검색: 응답 조립. */
@ExtendWith(MockitoExtension.class)
class PreSpecSearchServiceTest {

  @Mock PreSpecSearchReader reader;
  @Mock CollectLogMapper collectLogMapper;

  @InjectMocks PreSpecSearchService service;

  private PreSpec spec(String no, String docUrl) {
    PreSpec p = new PreSpec();
    ReflectionTestUtils.setField(p, "preSpecNo", no);
    ReflectionTestUtils.setField(p, "title", "제목-" + no);
    ReflectionTestUtils.setField(p, "demandAgencyName", "기관-" + no);
    ReflectionTestUtils.setField(p, "budgetAmount", 1000L);
    ReflectionTestUtils.setField(p, "opinionCloseAt", LocalDateTime.of(2026, 12, 10, 18, 0));
    ReflectionTestUtils.setField(p, "registeredAt", LocalDateTime.of(2026, 12, 1, 9, 0));
    ReflectionTestUtils.setField(p, "specDocUrl", docUrl);
    return p;
  }

  @Test
  void 조회_결과가_쪽_정보와_기준시각과_사전규격_카드로_조립된다() {
    PreSpec a = spec("PS0000000001", "https://example.com/a.hwp");
    PreSpec b = spec("PS0000000002", null);
    LocalDateTime end = LocalDateTime.of(2026, 12, 3, 8, 0);
    PreSpecSearchCondition condition = new PreSpecSearchCondition();
    condition.setPage(2);
    condition.setSize(8);
    given(reader.read(condition)).willReturn(new PreSpecSearchResult(2, List.of(a, b)));
    given(collectLogMapper.findLastPreSpecSuccessEnd()).willReturn(Optional.of(end));

    PreSpecSearchResponse res = service.search(condition);

    assertThat(res.page()).isEqualTo(2);
    assertThat(res.size()).isEqualTo(8);
    assertThat(res.totalCount()).isEqualTo(2);
    assertThat(res.collectedAt()).isEqualTo(end);
    assertThat(res.items())
        .containsExactly(PreSpecSummary.from(a, false), PreSpecSummary.from(b, false));
    assertThat(res.items().get(0).attachmentUrl()).isEqualTo("https://example.com/a.hwp");
    assertThat(res.items().get(1).attachmentUrl()).isNull();
    assertThat(res.items()).allMatch(i -> !i.watched());
  }

  @Test
  void 수집_기록이_없고_결과가_없으면_기준시각_null_빈_목록_0건이다() {
    PreSpecSearchCondition condition = new PreSpecSearchCondition();
    given(reader.read(condition)).willReturn(new PreSpecSearchResult(0, List.of()));
    given(collectLogMapper.findLastPreSpecSuccessEnd()).willReturn(Optional.empty());

    PreSpecSearchResponse res = service.search(condition);

    assertThat(res.collectedAt()).isNull();
    assertThat(res.items()).isEmpty();
    assertThat(res.totalCount()).isZero();
  }
}
