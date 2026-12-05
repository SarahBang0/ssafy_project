package com.ssafy.bidalarm.prespec.service;

import com.ssafy.bidalarm.bid.mapper.CollectLogMapper;
import com.ssafy.bidalarm.prespec.dto.PreSpecDetail;
import org.springframework.stereotype.Service;

/** 사전규격 상세 응답 조립. FR-PRESPEC-01.4 */
@Service
public class PreSpecDetailService {

  private final PreSpecFinder finder;
  private final PreSpecRawReader rawReader;
  private final CollectLogMapper collectLogMapper;

  public PreSpecDetailService(
      PreSpecFinder finder, PreSpecRawReader rawReader, CollectLogMapper collectLogMapper) {
    this.finder = finder;
    this.rawReader = rawReader;
    this.collectLogMapper = collectLogMapper;
  }

  public PreSpecDetail getDetail(String preSpecNo) {
    throw new UnsupportedOperationException("not implemented");
  }
}
