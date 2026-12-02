package com.ssafy.bidalarm.company.controller;

import com.ssafy.bidalarm.company.dto.RegionList;
import com.ssafy.bidalarm.global.response.ApiResponse;
import java.util.List;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** 지역 목록 API. FR-USER-03.1 (빈 껍데기) */
@RestController
@RequestMapping("/api/regions")
public class RegionController {

  @GetMapping
  public ApiResponse<RegionList> regions() {
    return ApiResponse.ok(new RegionList(List.of()));
  }
}
