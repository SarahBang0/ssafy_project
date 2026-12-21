package com.ssafy.bidalarm.prespec.controller;

import com.ssafy.bidalarm.global.auth.AuthMember;
import com.ssafy.bidalarm.global.response.ApiResponse;
import com.ssafy.bidalarm.prespec.dto.PreSpecSearchRequest;
import com.ssafy.bidalarm.prespec.dto.PreSpecSearchResponse;
import com.ssafy.bidalarm.prespec.service.PreSpecSearchService;
import com.ssafy.bidalarm.watch.service.WatchedPreSpecMarker;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** 사전규격 검색 API. FR-BID-02.36 (빈 껍데기) */
@RestController
@RequestMapping("/api/pre-specs")
public class PreSpecSearchController {

  private final PreSpecSearchService preSpecSearchService;
  private final WatchedPreSpecMarker watchedPreSpecMarker;

  public PreSpecSearchController(
      PreSpecSearchService preSpecSearchService, WatchedPreSpecMarker watchedPreSpecMarker) {
    this.preSpecSearchService = preSpecSearchService;
    this.watchedPreSpecMarker = watchedPreSpecMarker;
  }

  @GetMapping
  public ApiResponse<PreSpecSearchResponse> search(
      PreSpecSearchRequest request, @AuthenticationPrincipal AuthMember member) {
    throw new UnsupportedOperationException("FR-BID-02.36 미구현");
  }
}
