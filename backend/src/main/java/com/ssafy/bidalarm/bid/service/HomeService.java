package com.ssafy.bidalarm.bid.service;

import com.ssafy.bidalarm.bid.dto.HomeResponse;
import com.ssafy.bidalarm.bid.mapper.CollectLogMapper;
import org.springframework.stereotype.Service;

/** 홈 응답 조립. FR-BID-01.4 */
@Service
public class HomeService {

  public HomeService(
      CollectLogMapper collectLogMapper,
      TodayBidReader todayBidReader,
      ClosingSoonBidReader closingSoonBidReader) {}

  public HomeResponse getHome() {
    return null;
  }
}
