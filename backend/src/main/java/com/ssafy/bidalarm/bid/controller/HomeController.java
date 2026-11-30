package com.ssafy.bidalarm.bid.controller;

import com.ssafy.bidalarm.bid.service.HomeService;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** 홈 화면 API. FR-BID-01.5 (빈 껍데기) */
@RestController
@RequestMapping("/api/home")
public class HomeController {

  private final HomeService homeService;

  public HomeController(HomeService homeService) {
    this.homeService = homeService;
  }
}
