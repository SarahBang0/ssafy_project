package com.ssafy.bidalarm.agency.service;

import com.ssafy.bidalarm.agency.dto.AgencyBidList;
import com.ssafy.bidalarm.agency.dto.AgencyDetail;
import com.ssafy.bidalarm.agency.mapper.AgencyMapper;
import com.ssafy.bidalarm.bid.dto.BidSummary;
import com.ssafy.bidalarm.global.exception.BusinessException;
import com.ssafy.bidalarm.global.exception.ErrorCode;
import java.time.Clock;
import java.time.LocalDateTime;
import java.time.ZoneId;
import org.springframework.stereotype.Service;

/** 기관 상세 조회. FR-REVIEW-01.2·01.3 */
@Service
public class AgencyService {

  private static final int LIST_LIMIT = 10;

  private final AgencyMapper agencyMapper;
  private final Clock clock;

  public AgencyService(AgencyMapper agencyMapper, Clock clock) {
    this.agencyMapper = agencyMapper;
    this.clock = clock;
  }

  public AgencyDetail getDetail(String code) {
    AgencyDetail agency =
        agencyMapper
            .findByCode(code)
            .orElseThrow(() -> new BusinessException(ErrorCode.AGENCY_NOT_FOUND));
    LocalDateTime now = LocalDateTime.now(clock.withZone(ZoneId.of("Asia/Seoul")));
    AgencyBidList open =
        new AgencyBidList(
            agencyMapper.findOpenBids(code, now, LIST_LIMIT).stream()
                .map(BidSummary::from)
                .toList(),
            agencyMapper.countOpenBids(code, now));
    AgencyBidList recent =
        new AgencyBidList(
            agencyMapper.findRecentBids(code, LIST_LIMIT).stream().map(BidSummary::from).toList(),
            agencyMapper.countRecentBids(code));
    return new AgencyDetail(agency.agencyCode(), agency.agencyName(), open, recent);
  }
}
