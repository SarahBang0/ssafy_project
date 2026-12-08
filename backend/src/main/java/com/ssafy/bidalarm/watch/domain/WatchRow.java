package com.ssafy.bidalarm.watch.domain;

import com.ssafy.bidalarm.bid.domain.BidNotice;
import com.ssafy.bidalarm.prespec.domain.PreSpec;
import java.time.LocalDateTime;
import lombok.Getter;

/**
 * 내 찜 목록의 한 줄: 찜 행의 값과, 공고 찜이면 그 공고의 최신 차수, 사전규격 찜이면 그 사전규격. 둘 중 하나만 채워진다. MyBatis가 필드에 직접 채운다.
 * FR-WATCH-03.1·03.4
 */
@Getter
public class WatchRow {
  private long watchId;
  private String targetType;
  private String status;
  private String memo;
  private LocalDateTime gaveUpAt;
  private BidNotice bid;
  private PreSpec preSpec;
  private boolean fromPreSpec;
}
