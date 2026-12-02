package com.ssafy.bidalarm.match.service;

import com.ssafy.bidalarm.bid.mapper.CollectLogMapper;
import com.ssafy.bidalarm.company.dto.CompanyConditions;
import com.ssafy.bidalarm.company.service.CompanyConditionService;
import com.ssafy.bidalarm.global.auth.AuthMember;
import com.ssafy.bidalarm.match.dto.RecommendedBidResponse;
import com.ssafy.bidalarm.match.dto.RecommendedBidResult;
import com.ssafy.bidalarm.match.dto.RecommendedBidSummary;
import java.time.LocalDateTime;
import java.util.List;
import java.util.function.Function;
import org.springframework.stereotype.Service;

/** 맞춤 목록 응답 조립 (공고만). FR-MATCH-01.4·01.9 */
@Service
public class RecommendedBidService {

  private final CompanyConditionService companyConditionService;
  private final RecommendedBidReader recommendedBidReader;
  private final CollectLogMapper collectLogMapper;

  public RecommendedBidService(
      CompanyConditionService companyConditionService,
      RecommendedBidReader recommendedBidReader,
      CollectLogMapper collectLogMapper) {
    this.companyConditionService = companyConditionService;
    this.recommendedBidReader = recommendedBidReader;
    this.collectLogMapper = collectLogMapper;
  }

  public RecommendedBidResponse recommend(
      AuthMember member, RecommendedBidSort sort, int page, int size) {
    return assemble(
        member, page, size, conditions -> recommendedBidReader.read(conditions, sort, page, size));
  }

  public RecommendedBidResponse recommend(AuthMember member, int page, int size) {
    return assemble(
        member, page, size, conditions -> recommendedBidReader.read(conditions, page, size));
  }

  private RecommendedBidResponse assemble(
      AuthMember member,
      int page,
      int size,
      Function<CompanyConditions, RecommendedBidResult> reader) {
    CompanyConditions conditions = companyConditionService.getConditions(member.memberId());
    LocalDateTime collectedAt = collectLogMapper.findLastBidSuccessEnd().orElse(null);
    if (isEmpty(conditions)) {
      return new RecommendedBidResponse(List.of(), page, size, 0, collectedAt);
    }
    RecommendedBidResult result = reader.apply(conditions);
    return new RecommendedBidResponse(
        result.items().stream().map(RecommendedBidSummary::from).toList(),
        page,
        size,
        result.totalCount(),
        collectedAt);
  }

  private static boolean isEmpty(CompanyConditions c) {
    return isBlank(c.includeKeywords())
        && isBlank(c.excludeKeywords())
        && isBlank(c.categories())
        && c.budgetMin() == null
        && c.budgetMax() == null
        && !c.negotiationOnly();
  }

  private static boolean isBlank(List<String> list) {
    return list == null || list.isEmpty();
  }
}
