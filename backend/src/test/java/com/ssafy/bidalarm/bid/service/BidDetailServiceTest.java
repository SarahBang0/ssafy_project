package com.ssafy.bidalarm.bid.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;

import com.ssafy.bidalarm.bid.domain.BidNotice;
import com.ssafy.bidalarm.bid.dto.BidAttachment;
import com.ssafy.bidalarm.bid.dto.BidDetail;
import com.ssafy.bidalarm.bid.mapper.CollectLogMapper;
import com.ssafy.bidalarm.bid.mapper.PreSpecLeadMapper;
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

/** FR-BID-03.3 상세 응답 조립. */
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class BidDetailServiceTest {

  @Mock BidNoticeFinder finder;
  @Mock BidAttachmentReader attachmentReader;
  @Mock CollectLogMapper collectLogMapper;
  @Mock PreSpecLeadMapper preSpecLeadMapper;

  @InjectMocks BidDetailService service;

  private BidNotice notice() {
    BidNotice n = new BidNotice();
    ReflectionTestUtils.setField(n, "bidNo", "R26BK01736987");
    ReflectionTestUtils.setField(n, "bidOrd", "001");
    ReflectionTestUtils.setField(n, "title", "제목");
    return n;
  }

  private List<BidAttachment> attachments() {
    return List.of(
        new BidAttachment("공고서.hwp", "https://example.com/a"),
        new BidAttachment("과업지시서.pdf", "https://example.com/b"));
  }

  @Test
  void 정상이면_첨부와_기준시각이_채워진_상세가_조립된다() {
    BidNotice n = notice();
    List<BidAttachment> files = attachments();
    given(finder.find("R26BK01736987")).willReturn(n);
    given(collectLogMapper.findLastBidSuccessEnd())
        .willReturn(Optional.of(LocalDateTime.of(2026, 12, 3, 10, 0)));
    given(attachmentReader.read(n)).willReturn(files);

    BidDetail res = service.getDetail("R26BK01736987");

    assertThat(res.collectedAt()).isEqualTo(LocalDateTime.of(2026, 12, 3, 10, 0));
    assertThat(res.attachments()).containsExactlyElementsOf(files);
    assertThat(res.bidNoticeNo()).isEqualTo("R26BK01736987");
    assertThat(res.bidNoticeOrd()).isEqualTo("001");
    verify(attachmentReader).read(n);
  }

  @Test
  void 수집_성공_기록이_없으면_collectedAt만_null이다() {
    BidNotice n = notice();
    given(finder.find("R26BK01736987")).willReturn(n);
    given(collectLogMapper.findLastBidSuccessEnd()).willReturn(Optional.empty());
    given(attachmentReader.read(n)).willReturn(attachments());

    BidDetail res = service.getDetail("R26BK01736987");

    assertThat(res.collectedAt()).isNull();
    assertThat(res.attachments()).hasSize(2);
    assertThat(res.bidNoticeNo()).isEqualTo("R26BK01736987");
  }

  @Test
  void 공고가_없으면_BID_NOT_FOUND가_그대로_올라가고_다른_의존은_부르지_않는다() {
    BusinessException ex = new BusinessException(ErrorCode.BID_NOT_FOUND);
    given(finder.find("R26BK00000000")).willThrow(ex);

    assertThatThrownBy(() -> service.getDetail("R26BK00000000")).isSameAs(ex);

    verifyNoInteractions(attachmentReader, collectLogMapper);
  }

  @Test
  void 입력이_잘못되면_INVALID_INPUT이_그대로_올라가고_다른_의존은_부르지_않는다() {
    BusinessException ex = new BusinessException(ErrorCode.INVALID_INPUT);
    given(finder.find("   ")).willThrow(ex);

    assertThatThrownBy(() -> service.getDetail("   ")).isSameAs(ex);

    verifyNoInteractions(attachmentReader, collectLogMapper);
  }

  @Test
  void 앞뒤_공백과_소문자_입력은_정리하지_않고_finder에_그대로_넘긴다() {
    given(finder.find(" r26bk01736987 ")).willReturn(notice());
    given(collectLogMapper.findLastBidSuccessEnd()).willReturn(Optional.empty());

    service.getDetail(" r26bk01736987 ");

    verify(finder).find(" r26bk01736987 ");
  }

  @Test
  void 공고일시는_사전규격_값을_덧붙인_뒤에도_공고_행_값이_남는다() {
    BidNotice n = notice();
    ReflectionTestUtils.setField(n, "noticedAt", LocalDateTime.of(2026, 12, 5, 14, 0));
    given(finder.find("R26BK01736987")).willReturn(n);
    given(collectLogMapper.findLastBidSuccessEnd()).willReturn(Optional.empty());
    given(attachmentReader.read(n)).willReturn(attachments());

    BidDetail res = service.getDetail("R26BK01736987");

    assertThat(res.noticedAt()).isEqualTo(LocalDateTime.of(2026, 12, 5, 14, 0));
  }
}
