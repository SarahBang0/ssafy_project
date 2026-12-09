package com.ssafy.bidalarm.bid.scheduler;

import com.ssafy.bidalarm.bid.service.BidChangeNoteRound;
import org.springframework.stereotype.Component;

/** 변경 해설 만들기 정기 실행. FR-AI-06.4 (빈 껍데기) */
@Component
public class BidChangeNoteScheduler {

  public BidChangeNoteScheduler(BidChangeNoteRound round) {}

  public void run() {}
}
