package com.ssafy.bidalarm.bid.service;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.ssafy.bidalarm.bid.domain.BidNotice;
import com.ssafy.bidalarm.bid.dto.BidAttachment;
import com.ssafy.bidalarm.bid.mapper.BidNoticeMapper;
import com.ssafy.bidalarm.global.parse.G2bValues;
import java.util.ArrayList;
import java.util.List;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

/** 공고 첨부파일 읽기 (최신 차수 raw_json의 ntceSpecDocUrl·ntceSpecFileNm 1~10). FR-BID-03.3 · FR-BID-03.5 */
@Component
public class BidAttachmentReader {

  private static final Logger log = LoggerFactory.getLogger(BidAttachmentReader.class);
  private static final int MAX_ATTACHMENTS = 10;

  private final BidNoticeMapper bidNoticeMapper;
  private final ObjectMapper objectMapper;

  public BidAttachmentReader(BidNoticeMapper bidNoticeMapper, ObjectMapper objectMapper) {
    this.bidNoticeMapper = bidNoticeMapper;
    this.objectMapper = objectMapper;
  }

  public List<BidAttachment> read(BidNotice notice) {
    JsonNode root;
    try {
      root = objectMapper.readTree(bidNoticeMapper.findRawJson(notice.getId()));
    } catch (JsonProcessingException e) {
      log.warn("첨부 목록 raw_json 파싱 실패 bidNo={} bidOrd={}", notice.getBidNo(), notice.getBidOrd(), e);
      return List.of();
    }
    List<BidAttachment> result = new ArrayList<>();
    for (int n = 1; n <= MAX_ATTACHMENTS; n++) {
      String url = text(root, "ntceSpecDocUrl" + n);
      if (url == null) {
        continue;
      }
      result.add(new BidAttachment(text(root, "ntceSpecFileNm" + n), url));
    }
    return result;
  }

  private static String text(JsonNode root, String field) {
    JsonNode node = root.get(field);
    return node != null && node.isTextual() ? G2bValues.text(node.asText()) : null;
  }
}
