package com.ssafy.bidalarm.bid.service;

import com.ssafy.bidalarm.bid.domain.BidNotice;
import com.ssafy.bidalarm.bid.domain.BidStatus;
import com.ssafy.bidalarm.bid.dto.BidSummaryResponse;
import com.ssafy.bidalarm.bid.service.BidSummaryOnOpenQueue.SubmitResult;
import com.ssafy.bidalarm.global.exception.BusinessException;
import com.ssafy.bidalarm.global.exception.ErrorCode;
import java.time.Clock;
import java.time.LocalDateTime;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

/** 요약 만들기 접수. FR-AI-02.7 */
@Service
public class BidSummaryCreateService {

  /** accepted가 true면 대기열에 넣었다(202), false면 바로 답했다(200). */
  public record Result(BidSummaryResponse body, boolean accepted) {}

  private final BidNoticeFinder finder;
  private final BidSummaryReadService readService;
  private final BidSummaryOnOpenQueue queue;
  private final Clock clock;
  private final boolean enabled;

  public BidSummaryCreateService(
      BidNoticeFinder finder,
      BidSummaryReadService readService,
      BidSummaryOnOpenQueue queue,
      Clock clock,
      @Value("${ai.summary.enabled:false}") boolean enabled) {
    this.finder = finder;
    this.readService = readService;
    this.queue = queue;
    this.clock = clock;
    this.enabled = enabled;
  }

  public Result create(String bidNo) {
    BidNotice latest = finder.find(bidNo);
    BidSummaryResponse body = readService.toResponse(latest);
    if (body.summary() != null || !enabled) {
      return new Result(body, false);
    }
    if (!canMake(latest)) {
      throw new BusinessException(ErrorCode.SUMMARY_NOT_AVAILABLE);
    }
    if (queue.submit(latest) == SubmitResult.FULL) {
      throw new BusinessException(ErrorCode.TOO_MANY_REQUESTS);
    }
    return new Result(body, true);
  }

  /** 취소가 아니고, 마감(없으면 개찰)이 지금보다 뒤여야 한다. 스케줄러 대상 조건과 같은 뜻. */
  private boolean canMake(BidNotice n) {
    if (n.getStatus() == BidStatus.CANCELED) {
      return false;
    }
    LocalDateTime end = n.getCloseAt() != null ? n.getCloseAt() : n.getOpenAt();
    return end != null && end.isAfter(LocalDateTime.now(clock));
  }
}
