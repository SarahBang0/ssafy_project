package com.ssafy.bidalarm.agency.service;

import com.ssafy.bidalarm.agency.mapper.AgencyMapper;
import com.ssafy.bidalarm.bid.domain.CleanedBidNotice;
import java.util.List;
import org.springframework.stereotype.Service;

/** 공고를 받을 때 새 수요기관 코드를 agency에 넣는다 (FR-REVIEW-01.1). */
@Service
public class AgencySaver {

  private final AgencyMapper mapper;

  public AgencySaver(AgencyMapper mapper) {
    this.mapper = mapper;
  }

  public void saveNew(List<CleanedBidNotice> notices) {}
}
