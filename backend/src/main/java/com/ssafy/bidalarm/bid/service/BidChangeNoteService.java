package com.ssafy.bidalarm.bid.service;

import com.ssafy.bidalarm.ai.client.AiClient;
import com.ssafy.bidalarm.bid.mapper.BidChangeMapper;
import com.ssafy.bidalarm.bid.mapper.BidChangeNoteMapper;
import com.ssafy.bidalarm.bid.mapper.BidChangeReadMapper;
import java.time.Clock;
import org.springframework.stereotype.Service;

/** 공고 한 차수의 변경 해설을 만들어 저장한다. FR-AI-06.3 (빈 껍데기) */
@Service
public class BidChangeNoteService {

  public BidChangeNoteService(
      BidChangeNoteMapper noteMapper,
      BidChangeMapper changeMapper,
      BidChangeReadMapper readMapper,
      BidChangeNoteInputBuilder inputBuilder,
      AiClient aiClient,
      Clock clock) {}

  public BidChangeNoteResult make(String bidNo, String bidOrd) {
    throw new UnsupportedOperationException();
  }
}
