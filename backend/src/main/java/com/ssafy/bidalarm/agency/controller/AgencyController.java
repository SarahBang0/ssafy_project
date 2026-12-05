package com.ssafy.bidalarm.agency.controller;

import com.ssafy.bidalarm.agency.dto.AgencyDetail;
import com.ssafy.bidalarm.agency.service.AgencyService;
import com.ssafy.bidalarm.global.response.ApiResponse;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** 기관 상세 API. FR-REVIEW-01.2 */
@RestController
@RequestMapping("/api/agencies")
public class AgencyController {

  private final AgencyService agencyService;

  public AgencyController(AgencyService agencyService) {
    this.agencyService = agencyService;
  }

  @GetMapping("/{code}")
  public ApiResponse<AgencyDetail> getDetail(@PathVariable String code) {
    return ApiResponse.ok(agencyService.getDetail(code));
  }
}
