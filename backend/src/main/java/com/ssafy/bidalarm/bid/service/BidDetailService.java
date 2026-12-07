package com.ssafy.bidalarm.bid.service;

import com.ssafy.bidalarm.bid.domain.BidNotice;
import com.ssafy.bidalarm.bid.dto.BidAttachment;
import com.ssafy.bidalarm.bid.dto.BidDetail;
import com.ssafy.bidalarm.bid.mapper.CollectLogMapper;
import com.ssafy.bidalarm.bid.mapper.PreSpecLeadMapper;
import java.time.LocalDateTime;
import java.util.List;
import org.springframework.stereotype.Service;

/** 공고 상세 응답 조립. FR-BID-03.3 */
@Service
public class BidDetailService {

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
    return BidDetail.from(notice, attachments, collectedAt);
  }
}
