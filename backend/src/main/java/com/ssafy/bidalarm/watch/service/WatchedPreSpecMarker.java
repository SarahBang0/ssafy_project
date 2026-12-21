package com.ssafy.bidalarm.watch.service;

import com.ssafy.bidalarm.global.auth.AuthMember;
import com.ssafy.bidalarm.prespec.dto.PreSpecDetail;
import com.ssafy.bidalarm.prespec.dto.PreSpecSearchResponse;
import com.ssafy.bidalarm.prespec.dto.PreSpecSummary;
import com.ssafy.bidalarm.watch.domain.WatchMemo;
import com.ssafy.bidalarm.watch.mapper.WatchMapper;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import org.springframework.stereotype.Component;

/** 사전규격 상세의 watched·memo를 그 회사의 찜으로 채운다. FR-PRESPEC-01.6 */
@Component
public class WatchedPreSpecMarker {

  private final WatchMapper watchMapper;

  public WatchedPreSpecMarker(WatchMapper watchMapper) {
    this.watchMapper = watchMapper;
  }

  /**
   * 비로그인이면 조회 없이 그대로, 아니면 그 회사의 찜을 한 번 조회해 watched·memo를 채운다. 번호는 서비스가 정리한 상세의 DB 번호를 쓴다.
   * FR-PRESPEC-01.6
   */
  public PreSpecDetail mark(AuthMember member, PreSpecDetail detail) {
    if (member == null) {
      return detail;
    }
    WatchMemo row =
        watchMapper.findMemoByCompanyAndPreSpecNo(member.companyId(), detail.preSpecNo());
    return detail.withWatch(row != null, row == null ? null : row.memo());
  }

  /** 검색 카드의 watched를 채운다. 비로그인·빈 목록이면 조회 없이 그대로. FR-BID-02.36 */
  public PreSpecSearchResponse mark(AuthMember member, PreSpecSearchResponse search) {
    if (member == null || search.items().isEmpty()) {
      return search;
    }
    List<String> nos = search.items().stream().map(PreSpecSummary::preSpecNo).distinct().toList();
    Set<String> watched = new HashSet<>(watchMapper.findWatchedPreSpecNos(member.companyId(), nos));
    return new PreSpecSearchResponse(
        search.items().stream()
            .map(
                c ->
                    new PreSpecSummary(
                        c.preSpecNo(),
                        c.title(),
                        c.demandAgencyName(),
                        c.budgetAmount(),
                        c.opinionCloseAt(),
                        c.registeredAt(),
                        c.attachmentUrl(),
                        watched.contains(c.preSpecNo())))
            .toList(),
        search.page(),
        search.size(),
        search.totalCount(),
        search.collectedAt());
  }
}
