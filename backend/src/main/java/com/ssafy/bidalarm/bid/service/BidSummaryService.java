package com.ssafy.bidalarm.bid.service;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.ssafy.bidalarm.ai.client.AiCallException;
import com.ssafy.bidalarm.ai.client.AiClient;
import com.ssafy.bidalarm.ai.client.AiSummary;
import com.ssafy.bidalarm.bid.domain.BidLimits;
import com.ssafy.bidalarm.bid.domain.BidNotice;
import com.ssafy.bidalarm.bid.domain.BidSummaryInput;
import com.ssafy.bidalarm.bid.domain.BidSummaryInputStatus;
import com.ssafy.bidalarm.bid.mapper.BidSummaryMapper;
import java.time.Clock;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

/** 공고 한 건의 3줄 요약을 만들어 저장한다. FR-AI-02.3 */
@Service
public class BidSummaryService {

  private static final Logger log = LoggerFactory.getLogger(BidSummaryService.class);
  private static final ObjectMapper JSON = new ObjectMapper();

  private final BidSummaryMapper mapper;
  private final BidSummaryInputBuilder inputBuilder;
  private final BidLimitReader limitReader;
  private final AiClient aiClient;
  private final Clock clock;

  public BidSummaryService(
      BidSummaryMapper mapper,
      BidSummaryInputBuilder inputBuilder,
      BidLimitReader limitReader,
      AiClient aiClient,
      Clock clock) {
    this.mapper = mapper;
    this.inputBuilder = inputBuilder;
    this.limitReader = limitReader;
    this.aiClient = aiClient;
    this.clock = clock;
  }

  public BidSummaryResult make(BidNotice notice) {
    String bidNo = notice.getBidNo();
    String bidOrd = notice.getBidOrd();
    try {
      if (mapper.exists(bidNo, bidOrd)) {
        return BidSummaryResult.EXISTS;
      }
      BidLimits limits = limitReader.read(bidNo, bidOrd, notice.getRegisteredAt());
      BidSummaryInput input = inputBuilder.build(notice, limits);
      if (input.status() == BidSummaryInputStatus.NOT_TARGET) {
        return BidSummaryResult.NOT_TARGET;
      }
      if (input.status() == BidSummaryInputStatus.NOT_YET) {
        return BidSummaryResult.NOT_YET;
      }
      AiSummary summary = aiClient.summary(bidNo, bidOrd, input);
      List<String> lines = checkedLines(summary);
      if (lines == null) {
        log.warn("요약 줄이 올바르지 않아요: bidNo={}", bidNo);
        return BidSummaryResult.FAILED;
      }
      int inserted = mapper.insertIgnore(bidNo, bidOrd, toJson(lines), LocalDateTime.now(clock));
      return inserted == 1 ? BidSummaryResult.SAVED : BidSummaryResult.EXISTS;
    } catch (AiCallException e) {
      log.warn("요약 만들기 실패: bidNo={}, code={}", bidNo, e.code());
      return BidSummaryResult.FAILED;
    } catch (RuntimeException | JsonProcessingException e) {
      log.warn("요약 만들기 실패: bidNo={}, error={}", bidNo, e.getClass().getSimpleName());
      return BidSummaryResult.FAILED;
    }
  }

  private static List<String> checkedLines(AiSummary summary) {
    if (summary == null || summary.lines() == null || summary.lines().size() != 3) {
      return null;
    }
    List<String> result = new ArrayList<>();
    for (String line : summary.lines()) {
      if (line == null || line.strip().isEmpty()) {
        return null;
      }
      result.add(line.strip());
    }
    return result;
  }

  private static String toJson(List<String> lines) throws JsonProcessingException {
    return JSON.writeValueAsString(lines);
  }
}
