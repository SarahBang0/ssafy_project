package com.ssafy.bidalarm.watch.domain;

import com.ssafy.bidalarm.bid.domain.BidNotice;
import java.time.LocalDateTime;
import lombok.Getter;

/** 내 찜 목록의 공고 찜 한 줄: 찜 행의 값과 그 공고의 최신 차수. MyBatis가 필드에 직접 채운다. FR-WATCH-03.1 */
@Getter
public class WatchBidRow {
  private long watchId;
  private String status;
  private String memo;
  private LocalDateTime gaveUpAt;
  private BidNotice bid;
}
