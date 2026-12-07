package com.ssafy.bidalarm.prespec.scheduler;

import com.ssafy.bidalarm.prespec.service.PreSpecLinkService;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

/** 2시간마다 사전규격 연결 서비스를 부른다 (FR-DATA-10.3). 껍데기. */
@Component
@ConditionalOnProperty(name = "collect.schedule.enabled", havingValue = "true")
public class PreSpecLinkScheduler {

  private final PreSpecLinkService service;

  public PreSpecLinkScheduler(PreSpecLinkService service) {
    this.service = service;
  }

  public void run() {}
}
