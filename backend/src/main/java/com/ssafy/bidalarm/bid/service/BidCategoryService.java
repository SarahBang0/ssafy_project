package com.ssafy.bidalarm.bid.service;

import com.ssafy.bidalarm.bid.domain.BidCategoryCount;
import com.ssafy.bidalarm.bid.dto.BidCategoryFilterRequest;
import com.ssafy.bidalarm.bid.dto.BidCategoryGroup;
import com.ssafy.bidalarm.bid.dto.BidCategoryItem;
import com.ssafy.bidalarm.bid.dto.BidCategoryResponse;
import com.ssafy.bidalarm.bid.mapper.BidCategoryMapper;
import com.ssafy.bidalarm.bid.mapper.CollectLogMapper;
import java.time.Clock;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.springframework.stereotype.Service;

/** 분류 목록 조립. FR-BID-02.19 */
@Service
public class BidCategoryService {

  private static final ZoneId KST = ZoneId.of("Asia/Seoul");

  private final Clock clock;
  private final BidCategoryMapper mapper;
  private final CollectLogMapper collectLogMapper;

  public BidCategoryService(
      Clock clock, BidCategoryMapper mapper, CollectLogMapper collectLogMapper) {
    this.clock = clock;
    this.mapper = mapper;
    this.collectLogMapper = collectLogMapper;
  }

  /** 분류 목록 조립. 정한 것 51~56 (docs/requirements/BID.md FR-BID-02.19). */
  public BidCategoryResponse read(BidCategoryFilterRequest filter) {
    // 51 전: 현재 시각은 Clock이 UTC여도 KST
    LocalDateTime now = LocalDateTime.now(clock.withZone(KST));
    List<BidCategoryCount> rows = count(filter, now);

    // 51 대소문자 합치기: 소문자 키가 같은 행은 한 중분류
    Map<String, List<BidCategoryCount>> byKey =
        rows.stream().collect(Collectors.groupingBy(r -> r.midName().toLowerCase(Locale.ROOT)));

    // 52 겹침: 중분류마다 대분류 한 곳만 정해 그 대분류 묶음에 모은다 (null 대분류 키 허용)
    Map<String, List<BidCategoryItem>> byLarge = new HashMap<>();
    byKey
        .values()
        .forEach(g -> byLarge.computeIfAbsent(pickLarge(g), k -> new ArrayList<>()).add(toItem(g)));

    // 54 정렬: 중분류는 건수 내림차순·이름순, 묶음은 건수 내림차순·이름순·null 맨 끝
    Comparator<BidCategoryItem> itemOrder =
        Comparator.comparingLong(BidCategoryItem::count)
            .reversed()
            .thenComparing(BidCategoryItem::name);
    List<BidCategoryGroup> groups =
        byLarge.entrySet().stream()
            .map(
                e -> {
                  List<BidCategoryItem> items = e.getValue().stream().sorted(itemOrder).toList();
                  // 53 대분류 null 묶음은 largeName null
                  return new BidCategoryGroup(
                      e.getKey(), items.stream().mapToLong(BidCategoryItem::count).sum(), items);
                })
            .sorted(
                Comparator.comparing((BidCategoryGroup g) -> g.largeName() == null)
                    .thenComparing(Comparator.comparingLong(BidCategoryGroup::count).reversed())
                    .thenComparing(
                        BidCategoryGroup::largeName,
                        Comparator.nullsLast(Comparator.naturalOrder())))
            .toList();

    // 55 기준 시각: 마지막 성공 수집 끝
    return new BidCategoryResponse(groups, collectLogMapper.findLastBidSuccessEnd().orElse(null));
  }

  private List<BidCategoryCount> count(BidCategoryFilterRequest filter, LocalDateTime now) {
    if (BidCategoryFilterRequest.empty().equals(filter)) {
      return mapper.countByCategory(now);
    }
    // includeClosed는 WHERE에서 마감 필터를 빼려고 true로 고정하고, 건수에만 요청 값을 쓴다 (category는 반영 안 함)
    return mapper.countByFilter(
        now,
        Boolean.TRUE.equals(filter.includeClosed()),
        true,
        SearchParams.toKeywords(filter.keyword()),
        SearchParams.toAgency(filter.agency()),
        SearchParams.toAgencyCode(filter.agencyCode()),
        filter.minPrice(),
        filter.maxPrice(),
        SearchParams.toCloseFromAt(filter.closeFrom()),
        SearchParams.toCloseToBefore(filter.closeTo()),
        null,
        SearchParams.toNegotiationCode(filter.negotiation()));
  }

  /** 52 대분류별 건수 합이 가장 큰 대분류. 같으면 이름 앞, null은 동점이면 진다. */
  private String pickLarge(List<BidCategoryCount> group) {
    return pickMost(
        group, BidCategoryCount::largeName, Comparator.nullsLast(Comparator.naturalOrder()));
  }

  /** 51 표시 이름은 표기별 건수 합이 가장 많은 표기(같으면 앞), 건수는 전체 합. */
  private BidCategoryItem toItem(List<BidCategoryCount> group) {
    String name = pickMost(group, BidCategoryCount::midName, Comparator.naturalOrder());
    return new BidCategoryItem(name, group.stream().mapToLong(BidCategoryCount::count).sum());
  }

  /** 키별 건수 합이 가장 큰 키. 합이 같으면 keyOrder 앞. 키는 null 가능(HashMap). */
  private static <K> K pickMost(
      List<BidCategoryCount> group, Function<BidCategoryCount, K> key, Comparator<K> keyOrder) {
    Map<K, Long> sums = new HashMap<>();
    group.forEach(r -> sums.merge(key.apply(r), r.count(), Long::sum));
    return sums.entrySet().stream()
        .min(
            Map.Entry.<K, Long>comparingByValue()
                .reversed()
                .thenComparing(Map.Entry::getKey, keyOrder))
        .get()
        .getKey();
  }
}
