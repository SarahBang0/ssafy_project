package com.ssafy.bidalarm.prespec.service;

import com.ssafy.bidalarm.agency.mapper.AgencyMapper;
import com.ssafy.bidalarm.bid.mapper.CollectLogMapper;
import com.ssafy.bidalarm.prespec.domain.CleanedPreSpec;
import com.ssafy.bidalarm.prespec.dto.PreSpecDetail;
import com.ssafy.bidalarm.prespec.dto.PreSpecRawValues;
import java.time.LocalDateTime;
import org.springframework.stereotype.Service;

/** 사전규격 상세 응답 조립. FR-PRESPEC-01.4 */
@Service
public class PreSpecDetailService {

  private final PreSpecFinder finder;
  private final PreSpecRawReader rawReader;
  private final CollectLogMapper collectLogMapper;
  private final AgencyMapper agencyMapper;

  public PreSpecDetailService(
      PreSpecFinder finder,
      PreSpecRawReader rawReader,
      CollectLogMapper collectLogMapper,
      AgencyMapper agencyMapper) {
    this.finder = finder;
    this.rawReader = rawReader;
    this.collectLogMapper = collectLogMapper;
    this.agencyMapper = agencyMapper;
  }

  public PreSpecDetail getDetail(String preSpecNo) {
    CleanedPreSpec row = finder.find(preSpecNo);
    PreSpecRawValues raw = rawReader.read(row);
    LocalDateTime collectedAt = collectLogMapper.findLastPreSpecSuccessEnd().orElse(null);
    return PreSpecDetail.from(row, raw, collectedAt, false, null, null);
  }
}
