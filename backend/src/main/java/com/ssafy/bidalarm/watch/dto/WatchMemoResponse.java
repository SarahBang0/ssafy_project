package com.ssafy.bidalarm.watch.dto;

/** 메모 변경 응답 data. 메모를 지웠으면 memo는 null. FR-WATCH-02.1 */
public record WatchMemoResponse(long watchId, String memo) {}
