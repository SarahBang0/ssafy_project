package com.ssafy.bidalarm.bid.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.BDDMockito.given;

import com.ssafy.bidalarm.bid.domain.BidNotice;
import com.ssafy.bidalarm.bid.domain.FirstNoticeRaw;
import com.ssafy.bidalarm.bid.domain.PreSpecRegistered;
import com.ssafy.bidalarm.bid.dto.BidDetail;
import com.ssafy.bidalarm.bid.mapper.CollectLogMapper;
import com.ssafy.bidalarm.bid.mapper.PreSpecLeadMapper;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;
import org.springframework.test.util.ReflectionTestUtils;

/** FR-DATA-10.1 상세 서비스가 사전규격 값을 붙인다. */
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class BidDetailPreSpecLeadTest {

  private static final String BID = "R26BK01736987";

  @Mock BidNoticeFinder finder;
  @Mock BidAttachmentReader attachmentReader;
  @Mock CollectLogMapper collectLogMapper;
  @Mock PreSpecLeadMapper preSpecLeadMapper;

  BidDetailService service;

  @BeforeEach
  void setUp() {
    BidNotice n = new BidNotice();
    ReflectionTestUtils.setField(n, "bidNo", BID);
    ReflectionTestUtils.setField(n, "bidOrd", "001");
    ReflectionTestUtils.setField(n, "title", "제목");
    given(finder.find(BID)).willReturn(n);
    given(attachmentReader.read(n)).willReturn(List.of());
    given(collectLogMapper.findLastBidSuccessEnd()).willReturn(Optional.empty());
    service = new BidDetailService(finder, attachmentReader, collectLogMapper, preSpecLeadMapper);
  }

  @Test
  void 사전규격이_있으면_번호와_일수가_상세에_채워진다() {
    given(preSpecLeadMapper.findFirstNotice(BID))
        .willReturn(
            new FirstNoticeRaw(
                "{\"bfSpecRgstNo\":\"R26BD00271850\"}", LocalDateTime.of(2026, 9, 21, 9, 0)));
    given(preSpecLeadMapper.findPreSpec("R26BD00271850"))
        .willReturn(new PreSpecRegistered("R26BD00271850", LocalDateTime.of(2026, 9, 7, 10, 0)));

    BidDetail res = service.getDetail(BID);

    assertThat(res.preSpecNo()).isEqualTo("R26BD00271850");
    assertThat(res.preSpecLeadDays()).isEqualTo(14);
  }

  @Test
  void 최초_차수_행이_없으면_두_값이_null이다() {
    given(preSpecLeadMapper.findFirstNotice(BID)).willReturn(null);

    BidDetail res = service.getDetail(BID);

    assertThat(res.preSpecNo()).isNull();
    assertThat(res.preSpecLeadDays()).isNull();
  }
}
