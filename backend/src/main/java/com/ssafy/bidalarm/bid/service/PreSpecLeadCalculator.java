package com.ssafy.bidalarm.bid.service;

import com.ssafy.bidalarm.bid.domain.PreSpecRegistered;
import com.ssafy.bidalarm.bid.dto.PreSpecLead;
import java.time.LocalDateTime;
import java.util.function.Function;

/** 최초 차수 원문에서 사전규격 번호를 꺼내 KST 날짜 차이로 「○일 먼저」를 계산한다. FR-DATA-10.1 */
public class PreSpecLeadCalculator {

  /**
   * @param noticeRawJson 000 행의 raw_json (000 행이 없으면 null)
   * @param noticedAt 000 행의 noticed_at (null 가능)
   * @param preSpecLookup 사전규격번호 → pre_spec 행 (없으면 null). 번호가 없으면 부르지 않는다.
   */
  public PreSpecLead calculate(
      String noticeRawJson,
      LocalDateTime noticedAt,
      Function<String, PreSpecRegistered> preSpecLookup) {
    throw new UnsupportedOperationException("FR-DATA-10.1 미구현");
  }
}
