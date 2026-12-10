package com.ssafy.bidalarm.agency.service;

import com.ssafy.bidalarm.agency.dto.AgencyBidList;
import com.ssafy.bidalarm.agency.dto.AgencyDetail;
import com.ssafy.bidalarm.agency.mapper.AgencyMapper;
import com.ssafy.bidalarm.bid.domain.BidNotice;
import com.ssafy.bidalarm.bid.dto.BidSummary;
import com.ssafy.bidalarm.bid.mapper.CollectLogMapper;
import com.ssafy.bidalarm.follow.mapper.AgencyFollowMapper;
import com.ssafy.bidalarm.global.auth.AuthMember;
import com.ssafy.bidalarm.global.exception.BusinessException;
import com.ssafy.bidalarm.global.exception.ErrorCode;
import com.ssafy.bidalarm.member.mapper.MemberMapper;
import java.time.Clock;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.List;
import org.springframework.stereotype.Service;

/** 기관 상세 조회. FR-REVIEW-01.2·01.3 */
@Service
public class AgencyService {

  private static final ZoneId KST = ZoneId.of("Asia/Seoul");
  private static final int LIST_LIMIT = 10;

  private final AgencyMapper agencyMapper;
  private final AgencyReviewService agencyReviewService;
  private final CollectLogMapper collectLogMapper;
  private final AgencyFollowMapper agencyFollowMapper;
  private final MemberMapper memberMapper;
  private final Clock clock;

  public AgencyService(
      AgencyMapper agencyMapper,
      AgencyReviewService agencyReviewService,
      CollectLogMapper collectLogMapper,
      AgencyFollowMapper agencyFollowMapper,
      MemberMapper memberMapper,
      Clock clock) {
    this.agencyMapper = agencyMapper;
    this.agencyReviewService = agencyReviewService;
    this.collectLogMapper = collectLogMapper;
    this.agencyFollowMapper = agencyFollowMapper;
    this.memberMapper = memberMapper;
    this.clock = clock;
  }

  public AgencyDetail getDetail(String code) {
    return getDetail(code, null);
  }

  /** viewer는 로그인하지 않았으면 null이다. 로그인한 ACTIVE 회원일 때만 following을 채운다. FR-FOLLOW-03.4 */
  public AgencyDetail getDetail(String code, AuthMember viewer) {
    AgencyDetail agency =
        agencyMapper
            .findByCode(code)
            // MySQL utf8mb4_bin은 PAD SPACE라 'ABC '로도 ABC 행이 나온다. 받은 글자 그대로인지 한 번 더 본다 (#757 리뷰).
            .filter(found -> found.agencyCode().equals(code))
            .orElseThrow(() -> new BusinessException(ErrorCode.AGENCY_NOT_FOUND));
    LocalDateTime now = LocalDateTime.now(clock.withZone(KST));
    AgencyBidList open =
        toBidList(
            agencyMapper.findOpenBids(code, now, LIST_LIMIT),
            agencyMapper.countOpenBids(code, now));
    AgencyBidList recent =
        toBidList(
            agencyMapper.findRecentBids(code, LIST_LIMIT), agencyMapper.countRecentBids(code));
    return new AgencyDetail(
        agency.agencyCode(),
        agency.agencyName(),
        agencyReviewService.summaryByCode(code),
        open,
        recent,
        agencyMapper.countRecentYearBids(code, now.minusYears(1)),
        collectLogMapper.findLastBidSuccessEnd().orElse(null),
        isFollowing(viewer, code));
  }

  private boolean isFollowing(AuthMember viewer, String code) {
    return viewer != null
        && memberMapper.findActiveInfoById(viewer.memberId()) != null
        && agencyMapper
            .findIdByCode(code)
            .map(agencyId -> agencyFollowMapper.exists(viewer.memberId(), agencyId))
            .orElse(false);
  }

  private AgencyBidList toBidList(List<BidNotice> bids, long total) {
    return new AgencyBidList(bids.stream().map(BidSummary::from).toList(), total);
  }
}
