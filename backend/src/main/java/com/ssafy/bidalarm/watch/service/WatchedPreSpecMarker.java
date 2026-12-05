package com.ssafy.bidalarm.watch.service;

import com.ssafy.bidalarm.global.auth.AuthMember;
import com.ssafy.bidalarm.prespec.dto.PreSpecDetail;
import com.ssafy.bidalarm.watch.mapper.WatchMapper;
import org.springframework.stereotype.Component;

/** 사전규격 상세의 watched·memo를 그 회사의 찜으로 채운다. FR-PRESPEC-01.6 (Red 껍데기) */
@Component
public class WatchedPreSpecMarker {

  private final WatchMapper watchMapper;

  public WatchedPreSpecMarker(WatchMapper watchMapper) {
    this.watchMapper = watchMapper;
  }

  public PreSpecDetail mark(AuthMember member, PreSpecDetail detail) {
    return detail;
  }
}
