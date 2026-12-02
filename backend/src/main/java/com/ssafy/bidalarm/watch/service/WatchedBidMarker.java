package com.ssafy.bidalarm.watch.service;

import com.ssafy.bidalarm.bid.dto.BidSearchResponse;
import com.ssafy.bidalarm.bid.dto.BidSummary;
import com.ssafy.bidalarm.bid.dto.HomeResponse;
import com.ssafy.bidalarm.bid.dto.HomeSectionResponse;
import com.ssafy.bidalarm.global.auth.AuthMember;
import com.ssafy.bidalarm.watch.mapper.WatchMapper;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import org.springframework.stereotype.Service;

/**
 * 홈·검색 카드의 {@code watched}를 그 회사의 찜 여부로 채운다. 로그인하지 않았거나 카드가 없으면 찜을 조회하지 않고 그대로 돌려주며, 아니면 응답 하나당 한
 * 번만 조회한다. FR-WATCH-01.3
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
    Set<String> watched =
        findWatched(member, Stream.concat(closingSoon.stream(), today.stream()).toList());
    if (watched == null) {
      return home;
    }
    return new HomeResponse(
        home.collectedAt(),
        new HomeSectionResponse(home.closingSoon().totalCount(), apply(closingSoon, watched)),
        new HomeSectionResponse(home.today().totalCount(), apply(today, watched)));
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
