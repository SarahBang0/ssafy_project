package com.ssafy.bidalarm.agency.service;

import com.ssafy.bidalarm.agency.mapper.AgencyMapper;
import com.ssafy.bidalarm.bid.domain.CleanedBidNotice;
import java.util.List;
import org.springframework.stereotype.Service;

/** 공고를 받을 때 새 수요기관 코드를 agency에 넣는다 (FR-REVIEW-01.1). */
@Service
public class AgencySaver {

  private final AgencyMapper mapper;

  public AgencySaver(AgencyMapper mapper) {
    this.mapper = mapper;
  }

  /** 트랜잭션 없이 행마다 바로 커밋한다. 한 행이 실패하면 예외가 그대로 올라간다. */
  public void saveNew(List<CleanedBidNotice> notices) {
    for (CleanedBidNotice notice : notices) {
      if (!notice.hasRequired() || notice.demandAgencyCode() == null) {
        continue;
      }
      String name =
          notice.demandAgencyName() != null ? notice.demandAgencyName() : notice.demandAgencyCode();
      mapper.insertIfAbsent(notice.demandAgencyCode(), name);
    }
  }
}
