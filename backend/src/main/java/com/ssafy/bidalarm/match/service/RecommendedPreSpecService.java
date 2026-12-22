package com.ssafy.bidalarm.match.service;

import com.ssafy.bidalarm.bid.mapper.CollectLogMapper;
import com.ssafy.bidalarm.company.dto.CompanyConditions;
import com.ssafy.bidalarm.company.service.CompanyConditionService;
import com.ssafy.bidalarm.global.auth.AuthMember;
import com.ssafy.bidalarm.match.dto.RecommendedPreSpecResponse;
import com.ssafy.bidalarm.match.dto.RecommendedPreSpecResult;
import com.ssafy.bidalarm.match.dto.RecommendedPreSpecSummary;
import com.ssafy.bidalarm.prespec.domain.PreSpec;
import com.ssafy.bidalarm.watch.mapper.WatchMapper;
import java.time.LocalDateTime;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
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

  public RecommendedPreSpecResponse recommend(
      AuthMember member, RecommendedPreSpecSort sort, int page, int size) {
    CompanyConditions conditions = companyConditionService.getConditions(member.memberId());
    LocalDateTime collectedAt = collectLogMapper.findLastPreSpecSuccessEnd().orElse(null);
    if (CompanyConditionCheck.isEmpty(conditions)) {
      return new RecommendedPreSpecResponse(List.of(), page, size, 0, collectedAt);
    }
    RecommendedPreSpecResult result = recommendedPreSpecReader.read(conditions, sort, page, size);
    Set<String> watched = Set.of();
    if (!result.items().isEmpty()) {
      List<String> nos = result.items().stream().map(PreSpec::getPreSpecNo).toList();
      watched = new HashSet<>(watchMapper.findWatchedPreSpecNos(member.companyId(), nos));
    }
    Set<String> watchedNos = watched;
    List<String> keywordTexts = KeywordWords.toKeywordTexts(conditions.includeKeywords());
    return new RecommendedPreSpecResponse(
        result.items().stream()
            .map(
                p ->
                    RecommendedPreSpecSummary.from(
                        p, watchedNos.contains(p.getPreSpecNo()), keywordTexts))
            .toList(),
        page,
        size,
        result.totalCount(),
        collectedAt);
  }
}
