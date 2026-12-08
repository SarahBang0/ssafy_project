package com.ssafy.bidalarm.notification.service;

import com.ssafy.bidalarm.company.dto.CompanyConditions;
import com.ssafy.bidalarm.company.service.CompanyConditionService;
import com.ssafy.bidalarm.match.domain.ScoredBidNotice;
import com.ssafy.bidalarm.match.dto.RecommendedBidResult;
import com.ssafy.bidalarm.match.service.RecommendedBidReader;
import com.ssafy.bidalarm.notification.dto.CompanyMember;
import com.ssafy.bidalarm.notification.dto.NewNotification;
import com.ssafy.bidalarm.notification.mapper.MatchNewBidMapper;
import java.time.Clock;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.springframework.stereotype.Component;

/**
 * 맞춤 새 공고 알림 만들기. FR-NOTI-01.6 (정한 것 7·8·12·14·19).
 *
 * <p>최근 4시간 안에 처음 수집된 공고 중, 관심 키워드·분류가 있는 회사의 맞춤 결과에 든 공고를 그 회사 ACTIVE 회원마다 알린다.
 */
@Component
public class MatchNewBidNotifier {

  private static final ZoneId KST = ZoneId.of("Asia/Seoul");
  private static final int PAGE_SIZE = 100;

  private final MatchNewBidMapper mapper;
  private final CompanyConditionService conditionService;
  private final RecommendedBidReader reader;
  private final NotificationWriter writer;
  private final Clock clock;

  public MatchNewBidNotifier(
      MatchNewBidMapper mapper,
      CompanyConditionService conditionService,
      RecommendedBidReader reader,
      NotificationWriter writer,
      Clock clock) {
    this.mapper = mapper;
    this.conditionService = conditionService;
    this.reader = reader;
    this.writer = writer;
    this.clock = clock;
  }

  /** 새로 저장된 알림 건수를 돌려준다. */
  public int run() {
    LocalDateTime now = LocalDateTime.now(clock.withZone(KST)).truncatedTo(ChronoUnit.SECONDS);
    Set<String> newBidNos = new HashSet<>(mapper.findNewBidNos(now.minusHours(4)));
    if (newBidNos.isEmpty()) {
      return 0;
    }
    Map<Long, List<Long>> membersByCompany = new LinkedHashMap<>();
    for (CompanyMember m : mapper.findActiveMembers()) {
      membersByCompany.computeIfAbsent(m.companyId(), k -> new ArrayList<>()).add(m.memberId());
    }
    List<NewNotification> notifications = new ArrayList<>();
    for (List<Long> memberIds : membersByCompany.values()) {
      CompanyConditions conditions = conditionService.getConditions(memberIds.get(0));
      if (isEmpty(conditions.includeKeywords()) && isEmpty(conditions.categories())) {
        continue;
      }
      for (String bidNo : matched(conditions, newBidNos)) {
        for (long memberId : memberIds) {
          notifications.add(new NewNotification(memberId, "MATCH_NEW", bidNo, bidNo));
        }
      }
    }
    return writer.saveAll(notifications);
  }

  private boolean isEmpty(List<String> list) {
    return list == null || list.isEmpty();
  }

  /** 맞춤 결과를 쪽마다 끝까지 읽어, 새 공고번호만 모은다. */
  private Set<String> matched(CompanyConditions conditions, Set<String> newBidNos) {
    Set<String> result = new HashSet<>();
    long read = 0;
    for (int page = 1; ; page++) {
      RecommendedBidResult r = reader.read(conditions, page, PAGE_SIZE);
      for (ScoredBidNotice item : r.items()) {
        if (newBidNos.contains(item.getBidNo())) {
          result.add(item.getBidNo());
        }
      }
      read += r.items().size();
      if (r.items().size() < PAGE_SIZE || read >= r.totalCount()) {
        return result;
      }
    }
  }
}
