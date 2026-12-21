package com.ssafy.bidalarm.prespec.service;

import com.ssafy.bidalarm.bid.mapper.CollectLogMapper;
import com.ssafy.bidalarm.prespec.dto.PreSpecSearchResponse;
import org.springframework.stereotype.Service;

/** 사전규격 검색 응답 조립. FR-BID-02.35 */
@Service
public class PreSpecSearchService {

  private final PreSpecSearchReader reader;
  private final CollectLogMapper collectLogMapper;

  public PreSpecSearchService(PreSpecSearchReader reader, CollectLogMapper collectLogMapper) {
    this.reader = reader;
    this.collectLogMapper = collectLogMapper;
  }

  public PreSpecSearchResponse search(PreSpecSearchCondition condition) {
    throw new UnsupportedOperationException("FR-BID-02.35 미구현");
  }
}
