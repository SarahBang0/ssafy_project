package com.ssafy.bidalarm.bid.service;

import com.ssafy.bidalarm.bid.domain.BidNotice;
import com.ssafy.bidalarm.bid.dto.BidAttachment;
import java.util.List;
import org.springframework.stereotype.Component;

/** 공고 첨부파일 읽기 (지금은 빈 몸체). FR-BID-03.3 */
@Component
public class BidAttachmentReader {

  public List<BidAttachment> read(BidNotice notice) {
    return List.of();
  }
}
