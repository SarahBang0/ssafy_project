package com.ssafy.bidalarm.bid.service;

import com.ssafy.bidalarm.bid.domain.BidNotice;
import com.ssafy.bidalarm.bid.domain.FirstNoticeRaw;
import com.ssafy.bidalarm.bid.dto.BidAttachment;
import com.ssafy.bidalarm.bid.dto.BidDetail;
import com.ssafy.bidalarm.bid.dto.PreSpecLead;
import com.ssafy.bidalarm.bid.mapper.CollectLogMapper;
import com.ssafy.bidalarm.bid.mapper.PreSpecLeadMapper;
import java.time.LocalDateTime;
import java.util.List;
import org.springframework.stereotype.Service;

/** 공고 상세 응답 조립. FR-BID-03.3 */
@Service
public class BidDetailService {

  private static final PreSpecLeadCalculator LEAD_CALCULATOR = new PreSpecLeadCalculator();

  private final BidNoticeFinder finder;
  private final BidAttachmentReader attachmentReader;
  private final CollectLogMapper collectLogMapper;
  private final PreSpecLeadMapper preSpecLeadMapper;

  public BidDetailService(
      BidNoticeFinder finder,
      BidAttachmentReader attachmentReader,
      CollectLogMapper collectLogMapper,
      PreSpecLeadMapper preSpecLeadMapper) {
    this.finder = finder;
    this.attachmentReader = attachmentReader;
    this.collectLogMapper = collectLogMapper;
    this.preSpecLeadMapper = preSpecLeadMapper;
  }

  public BidDetail getDetail(String bidNo) {
    BidNotice notice = finder.find(bidNo);
    List<BidAttachment> attachments = attachmentReader.read(notice);
    LocalDateTime collectedAt = collectLogMapper.findLastBidSuccessEnd().orElse(null);
    FirstNoticeRaw first = preSpecLeadMapper.findFirstNotice(notice.getBidNo());
    PreSpecLead lead =
        first == null
            ? new PreSpecLead(null, null)
            : LEAD_CALCULATOR.calculate(
                first.rawJson(), first.noticedAt(), preSpecLeadMapper::findPreSpec);
    return BidDetail.from(notice, attachments, collectedAt)
        .withPreSpec(lead.preSpecNo(), lead.leadDays());
  }
}
