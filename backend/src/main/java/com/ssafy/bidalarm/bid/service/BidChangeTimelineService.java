package com.ssafy.bidalarm.bid.service;

import com.ssafy.bidalarm.bid.domain.BidChange;
import com.ssafy.bidalarm.bid.domain.BidChangeStep;
import com.ssafy.bidalarm.bid.domain.BidChangeType;
import com.ssafy.bidalarm.bid.domain.BidNotice;
import com.ssafy.bidalarm.bid.dto.BidChangeTimelineResponse;
import com.ssafy.bidalarm.bid.mapper.BidChangeMapper;
import com.ssafy.bidalarm.bid.mapper.BidChangeReadMapper;
import com.ssafy.bidalarm.bid.mapper.CollectLogMapper;
import java.util.List;
import org.springframework.stereotype.Service;

/** 공고 변경 타임라인 조립 (FR-BID-05.2). */
@Service
public class BidChangeTimelineService {

  private final BidNoticeFinder finder;
  private final BidChangeMapper changeMapper;
  private final BidChangeReadMapper readMapper;
  private final CollectLogMapper collectLogMapper;

  public BidChangeTimelineService(
      BidNoticeFinder finder,
      BidChangeMapper changeMapper,
      BidChangeReadMapper readMapper,
      CollectLogMapper collectLogMapper) {
    this.finder = finder;
    this.changeMapper = changeMapper;
    this.readMapper = readMapper;
    this.collectLogMapper = collectLogMapper;
  }

  /** 공고번호의 차수별 변경 타임라인. 일시 값에는 +09:00을 붙인다. */
  public BidChangeTimelineResponse getTimeline(String bidNo) {
    BidNotice notice = finder.find(bidNo);
    String no = notice.getBidNo();
    List<BidChangeStep> steps =
        new BidChangeTimelineAssembler()
            .assemble(changeMapper.findByBidNo(no), readMapper.findOrds(no));
    List<BidChangeTimelineResponse.Step> result =
        steps.stream()
            .map(
                s ->
                    new BidChangeTimelineResponse.Step(
                        s.bidNoticeOrd(),
                        s.prevBidOrd(),
                        s.changedAt(),
                        s.changes().stream().map(BidChangeTimelineService::withOffset).toList()))
            .toList();
    return new BidChangeTimelineResponse(
        no, result, collectLogMapper.findLastBidSuccessEnd().orElse(null));
  }

  private static BidChange withOffset(BidChange c) {
    if (c.type() != BidChangeType.CLOSE_AT && c.type() != BidChangeType.OPEN_AT) {
      return c;
    }
    return new BidChange(c.type(), plus(c.oldValue()), plus(c.newValue()));
  }

  private static String plus(String v) {
    return v == null ? null : v + "+09:00";
  }
}
