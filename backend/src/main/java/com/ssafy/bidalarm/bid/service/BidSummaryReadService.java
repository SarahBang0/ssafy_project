package com.ssafy.bidalarm.bid.service;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.ssafy.bidalarm.bid.domain.BidNotice;
import com.ssafy.bidalarm.bid.domain.BidSummaryRow;
import com.ssafy.bidalarm.bid.dto.BidSummaryResponse;
import com.ssafy.bidalarm.bid.dto.BidSummaryResponse.Summary;
import com.ssafy.bidalarm.bid.mapper.BidSummaryMapper;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Optional;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

/** 저장된 3줄 요약 조회. FR-AI-02.5 */
@Service
public class BidSummaryReadService {

  private static final Logger log = LoggerFactory.getLogger(BidSummaryReadService.class);
  private static final ObjectMapper JSON = new ObjectMapper();
  private static final DateTimeFormatter ISO_SECONDS = DateTimeFormatter.ISO_LOCAL_DATE_TIME;
  private static final int LINE_COUNT = 3;

  private final BidNoticeFinder finder;
  private final BidSummaryMapper mapper;

  public BidSummaryReadService(BidNoticeFinder finder, BidSummaryMapper mapper) {
    this.finder = finder;
    this.mapper = mapper;
  }

  public BidSummaryResponse get(String bidNo) {
    return toResponse(finder.find(bidNo));
  }

  /** 이미 찾은 최신 차수 공고의 저장된 요약 응답. FR-AI-02.7도 쓴다. */
  public BidSummaryResponse toResponse(BidNotice latest) {
    return new BidSummaryResponse(
        latest.getBidNo(), latest.getBidOrd(), readSummary(latest.getBidNo(), latest.getBidOrd()));
  }

  private Summary readSummary(String bidNo, String bidOrd) {
    try {
      Optional<BidSummaryRow> row = mapper.find(bidNo, bidOrd);
      if (row.isEmpty()) {
        return null;
      }
      List<String> lines = JSON.readValue(row.get().linesJson(), new TypeReference<>() {});
      if (lines == null || lines.size() != LINE_COUNT) {
        log.warn("요약 줄 수가 3개가 아니에요: bidNo={}, bidOrd={}", bidNo, bidOrd);
        return null;
      }
      return new Summary(lines, row.get().madeAt().format(ISO_SECONDS) + "+09:00");
    } catch (JsonProcessingException e) {
      log.warn("요약 줄을 읽지 못했어요: bidNo={}, bidOrd={}", bidNo, bidOrd);
      return null;
    } catch (RuntimeException e) {
      log.warn("요약 읽기 실패: bidNo={}, bidOrd={}", bidNo, bidOrd);
      return null;
    }
  }
}
