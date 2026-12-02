package com.ssafy.bidalarm.match.service;

import com.ssafy.bidalarm.bid.mapper.CollectLogMapper;
import com.ssafy.bidalarm.company.service.CompanyConditionService;
import com.ssafy.bidalarm.global.auth.AuthMember;
import com.ssafy.bidalarm.match.dto.RecommendedBidResponse;
import org.springframework.stereotype.Service;

/** 맞춤 목록 응답 조립 (공고만). FR-MATCH-01.4 */
@Service
public class RecommendedBidService {

  public RecommendedBidService(
      CompanyConditionService companyConditionService,
      RecommendedBidReader recommendedBidReader,
      CollectLogMapper collectLogMapper) {}

  public RecommendedBidResponse recommend(AuthMember member, int page, int size) {
    throw new UnsupportedOperationException();
  }
}
