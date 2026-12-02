package com.ssafy.bidalarm.match.service;

import com.ssafy.bidalarm.bid.mapper.CollectLogMapper;
import com.ssafy.bidalarm.company.service.CompanyConditionService;
import com.ssafy.bidalarm.global.auth.AuthMember;
import com.ssafy.bidalarm.match.dto.RecommendedPreSpecResponse;
import com.ssafy.bidalarm.watch.mapper.WatchMapper;
import org.springframework.stereotype.Service;

/** 맞춤 사전규격 응답 조립 (FR-MATCH-01.7). */
@Service
public class RecommendedPreSpecService {

  private final CompanyConditionService companyConditionService;
  private final RecommendedPreSpecReader recommendedPreSpecReader;
  private final CollectLogMapper collectLogMapper;
  private final WatchMapper watchMapper;

  public RecommendedPreSpecService(
      CompanyConditionService companyConditionService,
      RecommendedPreSpecReader recommendedPreSpecReader,
      CollectLogMapper collectLogMapper,
      WatchMapper watchMapper) {
    this.companyConditionService = companyConditionService;
    this.recommendedPreSpecReader = recommendedPreSpecReader;
    this.collectLogMapper = collectLogMapper;
    this.watchMapper = watchMapper;
  }

  public RecommendedPreSpecResponse recommend(AuthMember member, int page, int size) {
    return null;
  }
}
