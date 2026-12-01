package com.ssafy.bidalarm.bid.service;

import com.ssafy.bidalarm.bid.dto.BidSearchResponse;
import com.ssafy.bidalarm.bid.dto.BidSummary;
import com.ssafy.bidalarm.bid.mapper.CollectLogMapper;
import org.springframework.stereotype.Service;

/** 검색 응답 조립. FR-BID-02.6 */
@Service
public class BidSearchService {

  private final BidSearchReader bidSearchReader;
  private final CollectLogMapper collectLogMapper;

  public BidSearchService(BidSearchReader bidSearchReader, CollectLogMapper collectLogMapper) {
    this.bidSearchReader = bidSearchReader;
    this.collectLogMapper = collectLogMapper;
  }

  public BidSearchResponse search(BidSearchCondition condition) {
    BidSearchResult result = bidSearchReader.read(condition);
    return new BidSearchResponse(
        result.items().stream().map(BidSummary::from).toList(),
        condition.getPage(),
        condition.getSize(),
        result.totalCount(),
        collectLogMapper.findLastBidSuccessEnd().orElse(null));
  }
}
