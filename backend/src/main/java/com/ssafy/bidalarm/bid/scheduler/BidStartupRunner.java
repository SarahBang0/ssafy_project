package com.ssafy.bidalarm.bid.scheduler;

import com.ssafy.bidalarm.bid.service.BidCollectRound;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;

/** 앱 시작 직후 공고 한 회차를 바로 실행한다 (FR-DATA-05.8). 빈 껍데기. */
public class BidStartupRunner implements ApplicationRunner {

  public BidStartupRunner(BidCollectRound round) {}

  @Override
  public void run(ApplicationArguments args) {}
}
