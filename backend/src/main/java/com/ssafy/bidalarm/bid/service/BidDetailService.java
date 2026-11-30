package com.ssafy.bidalarm.bid.service;

import com.ssafy.bidalarm.bid.dto.BidDetail;
import com.ssafy.bidalarm.bid.mapper.CollectLogMapper;
import org.springframework.stereotype.Service;

/** 공고 상세 응답 조립. FR-BID-03.3 */
@Service
public class BidDetailService {

  private final BidNoticeFinder finder;
  private final BidAttachmentReader attachmentReader;
  private final CollectLogMapper collectLogMapper;

  public BidDetailService(
      BidNoticeFinder finder,
      BidAttachmentReader attachmentReader,
      CollectLogMapper collectLogMapper) {
    this.finder = finder;
    this.attachmentReader = attachmentReader;
    this.collectLogMapper = collectLogMapper;
  }

  public BidDetail getDetail(String bidNo) {
    throw new UnsupportedOperationException("FR-BID-03.3 미구현");
  }
}
