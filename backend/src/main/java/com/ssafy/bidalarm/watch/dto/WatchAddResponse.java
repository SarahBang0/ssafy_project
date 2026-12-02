package com.ssafy.bidalarm.watch.dto;

/** 찜 응답 data. stage는 보드 단계. FR-WATCH-01.1 */
public record WatchAddResponse(long watchId, String stage) {}
