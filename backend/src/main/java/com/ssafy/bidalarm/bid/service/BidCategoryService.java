package com.ssafy.bidalarm.bid.service;

import com.ssafy.bidalarm.bid.dto.BidCategoryResponse;
import com.ssafy.bidalarm.bid.mapper.BidCategoryMapper;
import com.ssafy.bidalarm.bid.mapper.CollectLogMapper;
import java.time.Clock;
import java.util.List;
import org.springframework.stereotype.Service;

/** 분류 목록 조립. FR-BID-02.19 (빈 껍데기) */
@Service
public class BidCategoryService {

  private final Clock clock;
  private final BidCategoryMapper mapper;
  private final CollectLogMapper collectLogMapper;

  public BidCategoryService(
      Clock clock, BidCategoryMapper mapper, CollectLogMapper collectLogMapper) {
    this.clock = clock;
    this.mapper = mapper;
    this.collectLogMapper = collectLogMapper;
  }

  public BidCategoryResponse read() {
    return new BidCategoryResponse(List.of(), null);
  }
}
