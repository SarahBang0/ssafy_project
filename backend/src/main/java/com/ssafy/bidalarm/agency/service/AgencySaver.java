package com.ssafy.bidalarm.agency.service;

import com.ssafy.bidalarm.agency.mapper.AgencyMapper;
import com.ssafy.bidalarm.bid.domain.CleanedBidNotice;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import org.springframework.stereotype.Service;

/** 공고를 받을 때 새 수요기관 코드를 agency에 넣는다 (FR-REVIEW-01.1). */
@Service
public class AgencySaver {

  private final AgencyMapper mapper;

  public AgencySaver(AgencyMapper mapper) {
    this.mapper = mapper;
  }

  /**
   * 트랜잭션 없이 행마다 바로 커밋한다. 한 행이 실패하면 예외가 그대로 올라간다. 같은 코드는 먼저 나온 것만 보낸다 (초기 적재 때 INSERT 수를 줄인다, #755
   * 리뷰 참고 2). 대소문자는 구분한다.
   */
  public void saveNew(List<CleanedBidNotice> notices) {
    Set<String> sent = new HashSet<>();
    for (CleanedBidNotice notice : notices) {
      if (!notice.hasRequired()
          || notice.demandAgencyCode() == null
          || !sent.add(notice.demandAgencyCode())) {
        continue;
      }
      String name =
          notice.demandAgencyName() != null ? notice.demandAgencyName() : notice.demandAgencyCode();
      mapper.insertIfAbsent(notice.demandAgencyCode(), name);
    }
  }
}
