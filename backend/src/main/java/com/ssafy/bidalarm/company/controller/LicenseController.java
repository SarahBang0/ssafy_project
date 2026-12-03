package com.ssafy.bidalarm.company.controller;

import com.ssafy.bidalarm.company.dto.LicenseList;
import com.ssafy.bidalarm.company.service.LicenseCatalog;
import com.ssafy.bidalarm.global.response.ApiResponse;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** 면허 검색 API. FR-USER-03.6 */
@RestController
@RequestMapping("/api/licenses")
public class LicenseController {

  private final LicenseCatalog licenseCatalog;

  public LicenseController(LicenseCatalog licenseCatalog) {
    this.licenseCatalog = licenseCatalog;
  }

  @GetMapping
  public ApiResponse<LicenseList> search(@RequestParam(required = false) String keyword) {
    return ApiResponse.ok(new LicenseList(licenseCatalog.search(keyword)));
  }
}
