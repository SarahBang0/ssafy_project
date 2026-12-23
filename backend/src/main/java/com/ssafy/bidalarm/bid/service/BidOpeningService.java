package com.ssafy.bidalarm.bid.service;

import com.ssafy.bidalarm.bid.domain.BidNotice;
import com.ssafy.bidalarm.bid.domain.BidOpeningResult;
import com.ssafy.bidalarm.bid.domain.BidOpeningRow;
import com.ssafy.bidalarm.bid.domain.BidOpeningStatus;
import com.ssafy.bidalarm.bid.domain.BidStatus;
import com.ssafy.bidalarm.bid.dto.BidOpeningResponse;
import com.ssafy.bidalarm.company.mapper.CompanyProfileMapper;
import com.ssafy.bidalarm.global.auth.AuthMember;
import com.ssafy.bidalarm.global.client.G2bApiException;
import com.ssafy.bidalarm.global.client.G2bAwardClient;
import com.ssafy.bidalarm.global.client.G2bCallException;
import com.ssafy.bidalarm.global.client.G2bConfigException;
import com.ssafy.bidalarm.global.client.G2bFailures;
import com.ssafy.bidalarm.global.exception.BusinessException;
import com.ssafy.bidalarm.global.exception.ErrorCode;
import java.time.Clock;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Optional;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.dao.PessimisticLockingFailureException;
import org.springframework.stereotype.Service;

/** 개찰 결과 조회 (FR-BID-07.4). */
@Service
public class BidOpeningService {

  private static final Logger log = LoggerFactory.getLogger(BidOpeningService.class);
  private static final ZoneId KST = ZoneId.of("Asia/Seoul");
  private static final DateTimeFormatter ISO_SECONDS = DateTimeFormatter.ISO_LOCAL_DATE_TIME;

  private final BidNoticeFinder noticeFinder;
  private final BidOpeningStore store;
  private final G2bAwardClient g2bAwardClient;
  private final Clock clock;
  private final CompanyProfileMapper companyProfileMapper;
  private final BidOpeningRowCleaner cleaner = new BidOpeningRowCleaner();

  public BidOpeningService(
      BidNoticeFinder noticeFinder,
      BidOpeningStore store,
      G2bAwardClient g2bAwardClient,
      Clock clock) {
    this(noticeFinder, store, g2bAwardClient, clock, null);
  }

  @Autowired
  public BidOpeningService(
      BidNoticeFinder noticeFinder,
      BidOpeningStore store,
      G2bAwardClient g2bAwardClient,
      Clock clock,
      CompanyProfileMapper companyProfileMapper) {
    this.noticeFinder = noticeFinder;
    this.store = store;
    this.g2bAwardClient = g2bAwardClient;
    this.clock = clock;
    this.companyProfileMapper = companyProfileMapper;
  }

  public BidOpeningResponse get(String bidNo) {
    return get(bidNo, null);
  }

  public BidOpeningResponse get(String bidNo, AuthMember viewer) {
    BidNotice notice = noticeFinder.find(bidNo);
    String no = notice.getBidNo();
    LocalDateTime now = LocalDateTime.now(clock.withZone(KST)).truncatedTo(ChronoUnit.SECONDS);

    if (notice.getStatus() == BidStatus.CANCELED) {
      return empty(no, "CANCELED");
    }
    if (notice.getOpenAt() == null || notice.getOpenAt().isAfter(now)) {
      return empty(no, "NOT_OPENED");
    }

    Optional<BidOpeningResult> saved = store.find(no);
    if (saved.isPresent()) {
      BidOpeningResult s = saved.get();
      if (s.status() == BidOpeningStatus.OK || s.fetchedAt().plusHours(1).isAfter(now)) {
        return respond(no, s, viewer);
      }
    }

    List<BidOpeningRow> rows;
    try {
      rows = cleaner.clean(g2bAwardClient.fetchOpeningRows(no));
    } catch (G2bCallException | G2bApiException | G2bConfigException e) {
      log.warn("개찰 결과 조달청 실패: bidNo={} {}", no, G2bFailures.describe(e));
      throw new BusinessException(ErrorCode.G2B_UNAVAILABLE);
    }
    BidOpeningStatus status = rows.isEmpty() ? BidOpeningStatus.EMPTY : BidOpeningStatus.OK;
    try {
      store.replace(no, status, now, rows);
    } catch (DuplicateKeyException e) {
      return respond(no, store.find(no).orElseThrow(() -> e), viewer);
    } catch (PessimisticLockingFailureException e) {
      // MySQL에서 동시 첫 저장은 교착으로 끝날 수 있다. 이긴 쪽이 아직 커밋 전일 수 있어 다시 읽지 않고
      // 방금 가져온 줄로 응답한다 (#1526 리뷰).
      return respond(no, new BidOpeningResult(status, now, rows), viewer);
    }
    return respond(no, new BidOpeningResult(status, now, rows), viewer);
  }

  private String companyBusinessNo(AuthMember viewer) {
    if (viewer == null || companyProfileMapper == null) {
      return null;
    }
    String raw = companyProfileMapper.findBusinessNo(viewer.companyId());
    if (raw == null) {
      return null;
    }
    String digits = raw.replace("-", "");
    return digits.matches("\\d{10}") ? digits : null;
  }

  private BidOpeningResponse empty(String bidNo, String status) {
    return new BidOpeningResponse(bidNo, status, null, 0, null, List.of());
  }

  private BidOpeningResponse respond(String bidNo, BidOpeningResult result, AuthMember viewer) {
    String fetchedAt = result.fetchedAt().format(ISO_SECONDS) + "+09:00";
    if (result.status() != BidOpeningStatus.OK) {
      return new BidOpeningResponse(bidNo, result.status().name(), fetchedAt, 0, null, List.of());
    }
    String myNo = result.rows().isEmpty() ? null : companyBusinessNo(viewer);
    List<BidOpeningResponse.Row> rows =
        result.rows().stream()
            .map(
                r ->
                    new BidOpeningResponse.Row(
                        r.rank(),
                        r.companyName(),
                        r.bidAmount(),
                        r.bidRate(),
                        r.remark(),
                        isMine(myNo, r)))
            .toList();
    BidOpeningResponse.FirstPlace first =
        cleaner
            .firstPlace(result.rows())
            .map(
                r ->
                    new BidOpeningResponse.FirstPlace(
                        r.companyName(), r.bidAmount(), r.bidRate(), isMine(myNo, r)))
            .orElse(null);
    return new BidOpeningResponse(bidNo, "OK", fetchedAt, rows.size(), first, rows);
  }

  private static boolean isMine(String myNo, BidOpeningRow row) {
    return myNo != null && myNo.equals(row.businessNo());
  }
}
