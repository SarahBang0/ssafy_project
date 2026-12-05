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
        .orElseThrow(() -> new BusinessException(ErrorCode.AGENCY_NOT_FOUND));
  }
}
