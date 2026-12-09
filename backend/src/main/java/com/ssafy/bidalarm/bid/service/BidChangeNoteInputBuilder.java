package com.ssafy.bidalarm.bid.service;

import com.ssafy.bidalarm.bid.domain.BidChangeNoteInput;
import com.ssafy.bidalarm.bid.domain.BidChangeStep;
import java.util.Optional;
import org.springframework.stereotype.Component;

/** 변경 단계로 AI 해설 입력을 만든다. FR-AI-06.2 */
@Component
public class BidChangeNoteInputBuilder {

  public Optional<BidChangeNoteInput> build(BidChangeStep step) {
    throw new UnsupportedOperationException();
  }
}
