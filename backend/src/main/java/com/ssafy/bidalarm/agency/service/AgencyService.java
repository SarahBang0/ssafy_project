package com.ssafy.bidalarm.agency.service;

import com.ssafy.bidalarm.agency.dto.AgencyDetail;
import com.ssafy.bidalarm.agency.mapper.AgencyMapper;
import com.ssafy.bidalarm.global.exception.BusinessException;
import com.ssafy.bidalarm.global.exception.ErrorCode;
import org.springframework.stereotype.Service;

/** 기관 상세 조회. FR-REVIEW-01.2 */
@Service
public class AgencyService {

  private final AgencyMapper agencyMapper;

  public AgencyService(AgencyMapper agencyMapper) {
    this.agencyMapper = agencyMapper;
  }

  public AgencyDetail getDetail(String code) {
    return agencyMapper
        .findByCode(code)
        // MySQL utf8mb4_bin은 PAD SPACE라 'ABC '로도 ABC 행이 나온다. 받은 글자 그대로인지 한 번 더 본다 (#757 리뷰).
        .filter(agency -> agency.agencyCode().equals(code))
        .orElseThrow(() -> new BusinessException(ErrorCode.AGENCY_NOT_FOUND));
  }
}
