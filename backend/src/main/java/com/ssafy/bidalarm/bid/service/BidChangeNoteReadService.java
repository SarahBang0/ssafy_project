package com.ssafy.bidalarm.bid.service;

import com.ssafy.bidalarm.bid.domain.BidChangeNoteRow;
import com.ssafy.bidalarm.bid.dto.BidChangeNoteView;
import com.ssafy.bidalarm.bid.mapper.BidChangeNoteMapper;
import java.time.format.DateTimeFormatter;
import java.util.HashMap;
import java.util.Map;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

/** 저장된 변경 해설 조회. FR-AI-06.5 */
@Service
public class BidChangeNoteReadService {

  private static final Logger log = LoggerFactory.getLogger(BidChangeNoteReadService.class);
  private static final DateTimeFormatter ISO_SECONDS = DateTimeFormatter.ISO_LOCAL_DATE_TIME;

  private final BidChangeNoteMapper mapper;

  public BidChangeNoteReadService(BidChangeNoteMapper mapper) {
    this.mapper = mapper;
  }

  /** 차수 → 해설. 해설이 없는 차수는 키가 없다. */
  public Map<String, BidChangeNoteView> findByBidNo(String bidNo) {
    try {
      Map<String, BidChangeNoteView> result = new HashMap<>();
      for (BidChangeNoteRow row : mapper.findByBidNo(bidNo)) {
        if (row.noteText() == null || row.noteText().isBlank()) {
          continue;
        }
        result.put(
            row.bidOrd(),
            new BidChangeNoteView(row.noteText(), row.madeAt().format(ISO_SECONDS) + "+09:00"));
      }
      return result;
    } catch (RuntimeException e) {
      log.warn("변경 해설 읽기 실패: bidNo={}, 오류={}", bidNo, e.getClass().getSimpleName());
      return Map.of();
    }
  }
}
