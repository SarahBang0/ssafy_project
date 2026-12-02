package com.ssafy.bidalarm.match.controller;

import com.ssafy.bidalarm.match.service.RecommendedPreSpecService;
import org.springframework.web.bind.annotation.RestController;

/** 맞춤 사전규격 목록 API (빈 껍데기). FR-MATCH-01.8 */
@RestController
public class RecommendedPreSpecController {

  private final RecommendedPreSpecService recommendedPreSpecService;

  public RecommendedPreSpecController(RecommendedPreSpecService recommendedPreSpecService) {
    this.recommendedPreSpecService = recommendedPreSpecService;
  }
}
