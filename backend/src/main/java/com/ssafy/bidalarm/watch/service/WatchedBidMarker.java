package com.ssafy.bidalarm.watch.service;

import com.ssafy.bidalarm.agency.dto.AgencyBidList;
import com.ssafy.bidalarm.agency.dto.AgencyDetail;
import com.ssafy.bidalarm.bid.dto.BidDetail;
import com.ssafy.bidalarm.bid.dto.BidSearchResponse;
import com.ssafy.bidalarm.bid.dto.BidSummary;
import com.ssafy.bidalarm.bid.dto.HomeFieldResponse;
import com.ssafy.bidalarm.bid.dto.HomeResponse;
import com.ssafy.bidalarm.bid.dto.HomeSectionResponse;
import com.ssafy.bidalarm.bid.dto.HomeTodayResponse;
import com.ssafy.bidalarm.global.auth.AuthMember;
import com.ssafy.bidalarm.match.dto.RecommendedBidResponse;
import com.ssafy.bidalarm.match.dto.RecommendedBidSummary;
import com.ssafy.bidalarm.watch.domain.WatchMemo;
import com.ssafy.bidalarm.watch.mapper.WatchMapper;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import org.springframework.stereotype.Service;

/**
 * 홈·검색 카드의 {@code watched}와 상세의 {@code watched}·{@code memo}를 그 회사의 찜으로 채운다. 로그인하지 않았거나 카드가 없으면 찜을
 * 조회하지 않고 그대로 돌려주며, 아니면 응답 하나당 한 번만 조회한다. FR-WATCH-01.3·01.4
 */
@Service
public class WatchedBidMarker {

  private final WatchMapper watchMapper;

  public WatchedBidMarker(WatchMapper watchMapper) {
    this.watchMapper = watchMapper;
  }

  /** 홈: 두 구역 카드의 공고번호를 합쳐 한 번만 조회한다. */
  public HomeResponse mark(AuthMember member, HomeResponse home) {
    List<BidSummary> closingSoon = home.closingSoon().items();
    List<BidSummary> today = home.today().items();
    List<HomeFieldResponse> fields = home.today().fields();
    List<BidSummary> all =
        Stream.concat(
                Stream.concat(closingSoon.stream(), today.stream()),
                fields.stream().flatMap(f -> f.items().stream()))
            .toList();
    Set<String> watched = findWatched(member, all);
    if (watched == null) {
      return home;
    }
    return new HomeResponse(
        home.collectedAt(),
        new HomeSectionResponse(home.closingSoon().totalCount(), apply(closingSoon, watched)),
        new HomeTodayResponse(
            home.today().totalCount(),
            apply(today, watched),
            fields.stream()
                .map(f -> new HomeFieldResponse(f.name(), f.count(), apply(f.items(), watched)))
                .toList()));
  }

  /** 검색: 결과 카드의 공고번호로 한 번 조회한다. totalCount·page·size·collectedAt은 그대로. */
  public BidSearchResponse mark(AuthMember member, BidSearchResponse search) {
    Set<String> watched = findWatched(member, search.items());
    if (watched == null) {
      return search;
    }
    return new BidSearchResponse(
        apply(search.items(), watched),
        search.page(),
        search.size(),
        search.totalCount(),
        search.collectedAt());
  }

  /** 기관 상세: 두 목록 카드의 공고번호를 합쳐 한 번만 조회한다. FR-REVIEW-01.3 */
  public AgencyDetail mark(AuthMember member, AgencyDetail agency) {
    List<BidSummary> open = agency.openBids().items();
    List<BidSummary> recent = agency.recentBids().items();
    Set<String> watched =
        findWatched(member, Stream.concat(open.stream(), recent.stream()).toList());
    if (watched == null) {
      return agency;
    }
    return new AgencyDetail(
        agency.agencyCode(),
        agency.agencyName(),
        agency.reviewSummary(),
        new AgencyBidList(apply(open, watched), agency.openBids().totalCount()),
        new AgencyBidList(apply(recent, watched), agency.recentBids().totalCount()),
        agency.recentYearBidCount(),
        agency.collectedAt(),
        agency.following());
  }

  /** 맞춤 목록: 카드의 공고번호로 한 번 조회한다. FR-MATCH-01.4 */
  public RecommendedBidResponse mark(AuthMember member, RecommendedBidResponse response) {
    List<RecommendedBidSummary> items = response.items();
    if (member == null || items.isEmpty()) {
      return response;
    }
    List<String> bidNos =
        items.stream().map(RecommendedBidSummary::bidNoticeNo).distinct().toList();
    Set<String> watched =
        watchMapper.findWatchedBidNos(member.companyId(), bidNos).stream()
            .collect(Collectors.toSet());
    return new RecommendedBidResponse(
        items.stream().map(c -> c.withWatched(watched.contains(c.bidNoticeNo()))).toList(),
        response.page(),
        response.size(),
        response.totalCount(),
        response.closingThisWeekCount(),
        response.collectedAt());
  }

  /**
   * 상세: 비로그인이면 조회 없이 그대로, 아니면 그 회사의 찜을 한 번 조회해 watched·memo·watchId를 채운다. 공고번호는 서비스가 정리한 상세의 번호를
   * 쓴다. FR-WATCH-01.4·01.9
   */
  public BidDetail mark(AuthMember member, BidDetail detail) {
    if (member == null) {
      return detail;
    }
    WatchMemo row = watchMapper.findMemoByCompanyAndBidNo(member.companyId(), detail.bidNoticeNo());
    if (row == null) {
      return detail.withWatch(false, null);
    }
    return detail.withWatch(true, row.memo()).withWatchId(row.id());
  }

  /** 조회할 필요가 없으면(비로그인·카드 0장) null. */
  private Set<String> findWatched(AuthMember member, List<BidSummary> cards) {
    if (member == null || cards.isEmpty()) {
      return null;
    }
    List<String> bidNos = cards.stream().map(BidSummary::bidNoticeNo).distinct().toList();
    return watchMapper.findWatchedBidNos(member.companyId(), bidNos).stream()
        .collect(Collectors.toSet());
  }

  private static List<BidSummary> apply(List<BidSummary> cards, Set<String> watched) {
    return cards.stream().map(c -> c.withWatched(watched.contains(c.bidNoticeNo()))).toList();
  }
}
