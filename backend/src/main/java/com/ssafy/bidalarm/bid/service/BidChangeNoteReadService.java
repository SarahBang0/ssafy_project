package com.ssafy.bidalarm.bid.service;

import com.ssafy.bidalarm.bid.dto.BidChangeNoteView;
import com.ssafy.bidalarm.bid.mapper.BidChangeNoteMapper;
import java.util.Map;
import org.springframework.stereotype.Service;

/** 저장된 변경 해설 조회. FR-AI-06.5 */
@Service
public class BidChangeNoteReadService {

  private final BidChangeNoteMapper mapper;

  public BidChangeNoteReadService(BidChangeNoteMapper mapper) {
    this.mapper = mapper;
  }

  /** 차수 → 해설. 해설이 없는 차수는 키가 없다. */
  public Map<String, BidChangeNoteView> findByBidNo(String bidNo) {
    throw new UnsupportedOperationException("FR-AI-06.5 미구현");
  }
}
