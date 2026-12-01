package com.ssafy.bidalarm.bid.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.ssafy.bidalarm.bid.domain.BidNotice;
import com.ssafy.bidalarm.bid.dto.BidAttachment;
import com.ssafy.bidalarm.bid.mapper.BidNoticeMapper;
import java.util.List;
import org.springframework.stereotype.Component;

/** 공고 첨부파일 읽기 (지금은 빈 몸체). FR-BID-03.3 · FR-BID-03.5 */
@Component
public class BidAttachmentReader {

  private final BidNoticeMapper bidNoticeMapper;
  private final ObjectMapper objectMapper;

  public BidAttachmentReader(BidNoticeMapper bidNoticeMapper, ObjectMapper objectMapper) {
    this.bidNoticeMapper = bidNoticeMapper;
    this.objectMapper = objectMapper;
  }

  public List<BidAttachment> read(BidNotice notice) {
    return List.of();
  }
}
