package com.ssafy.bidalarm.watch.dto;

/** 찜 목록 탭 건수. FR-WATCH-03.9 */
public record WatchCounts(long all, long active, long closed, long stopped) {}
