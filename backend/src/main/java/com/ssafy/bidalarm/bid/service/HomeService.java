package com.ssafy.bidalarm.bid.service;

import com.ssafy.bidalarm.bid.dto.BidSummary;
import com.ssafy.bidalarm.bid.dto.HomeFieldResponse;
import com.ssafy.bidalarm.bid.dto.HomeResponse;
import com.ssafy.bidalarm.bid.dto.HomeSectionResponse;
import com.ssafy.bidalarm.bid.dto.HomeTodayResponse;
import com.ssafy.bidalarm.bid.mapper.CollectLogMapper;
import java.util.List;
import org.springframework.stereotype.Service;

/** 홈 응답 조립. FR-BID-01.4 */
@Service
public class HomeService {

  static final int SECTION_LIMIT = 6;

  private final CollectLogMapper collectLogMapper;
  private final TodayBidReader todayBidReader;
  private final ClosingSoonBidReader closingSoonBidReader;

  public HomeService(
      CollectLogMapper collectLogMapper,
      TodayBidReader todayBidReader,
      ClosingSoonBidReader closingSoonBidReader) {
    this.collectLogMapper = collectLogMapper;
    this.todayBidReader = todayBidReader;
    this.closingSoonBidReader = closingSoonBidReader;
  }

  public HomeResponse getHome() {
    return new HomeResponse(
        collectLogMapper.findLastBidSuccessEnd().orElse(null),
        toResponse(closingSoonBidReader.read(SECTION_LIMIT)),
        toTodayResponse(todayBidReader.read(SECTION_LIMIT), todayBidReader.readFields()));
  }

  private static HomeTodayResponse toTodayResponse(HomeSection section, List<TodayField> fields) {
    return new HomeTodayResponse(
        section.totalCount(),
        section.items().stream().map(BidSummary::from).toList(),
        fields.stream()
            .map(
                f ->
                    new HomeFieldResponse(
                        f.name(), f.count(), f.items().stream().map(BidSummary::from).toList()))
            .toList());
  }

  private static HomeSectionResponse toResponse(HomeSection section) {
    return new HomeSectionResponse(
        section.totalCount(), section.items().stream().map(BidSummary::from).toList());
  }
}
