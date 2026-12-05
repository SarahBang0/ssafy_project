package com.ssafy.bidalarm.prespec.controller;

import com.ssafy.bidalarm.global.response.ApiResponse;
import com.ssafy.bidalarm.prespec.dto.PreSpecDetail;
import com.ssafy.bidalarm.prespec.service.PreSpecDetailService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** 사전규격 상세 API. FR-PRESPEC-01.5 */
@RestController
@RequestMapping("/api/pre-specs")
public class PreSpecDetailController {

  private final PreSpecDetailService preSpecDetailService;

  public PreSpecDetailController(PreSpecDetailService preSpecDetailService) {
    this.preSpecDetailService = preSpecDetailService;
  }

  @GetMapping("/{preSpecNo}")
  public ApiResponse<PreSpecDetail> getDetail(@PathVariable String preSpecNo) {
    throw new UnsupportedOperationException("FR-PRESPEC-01.5 미구현");
  }
}
