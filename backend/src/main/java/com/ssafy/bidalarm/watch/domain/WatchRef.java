package com.ssafy.bidalarm.watch.domain;

/** 찜 한 건의 id와 보드 단계(watch.status). FR-WATCH-01.1 */
public record WatchRef(long id, String status) {}
