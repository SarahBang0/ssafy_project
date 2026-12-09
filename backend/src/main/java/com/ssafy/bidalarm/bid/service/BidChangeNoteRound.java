package com.ssafy.bidalarm.bid.service;

import com.ssafy.bidalarm.bid.mapper.BidChangeNoteMapper;
import java.time.Clock;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

/** 변경 해설 만들기 한 회차. FR-AI-06.4 (빈 껍데기) */
@Component
public class BidChangeNoteRound {

  @Autowired
  public BidChangeNoteRound(
      BidChangeNoteMapper mapper,
      BidChangeNoteService service,
      Clock clock,
      @Value("${ai.changenote.batch-size:5}") int batchSize) {}

  public void runOnce() {
    throw new UnsupportedOperationException("FR-AI-06.4 미구현");
  }
}
