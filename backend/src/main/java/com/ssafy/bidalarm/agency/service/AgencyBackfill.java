package com.ssafy.bidalarm.agency.service;

import com.ssafy.bidalarm.agency.mapper.AgencyMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

/** 이미 저장된 공고에서 agency를 채운다 (FR-REVIEW-01.5). */
@Service
public class AgencyBackfill {

  private static final Logger log = LoggerFactory.getLogger(AgencyBackfill.class);

  private final AgencyMapper mapper;

  public AgencyBackfill(AgencyMapper mapper) {
    this.mapper = mapper;
  }

  /** 넣은 행 수를 돌려주고 INFO 로그를 한 줄 남긴다. */
  public int run() {
    int inserted = mapper.fillFromNotices();
    log.info("agency 채우기: {}건 추가", inserted);
    return inserted;
  }
}
