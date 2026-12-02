package com.ssafy.bidalarm.watch.domain;

/** 찜 한 건의 id와 메모(watch.memo, 없으면 null). id를 함께 읽어 메모가 NULL이어도 행이 있음을 알린다. FR-WATCH-01.4 */
public record WatchMemo(long id, String memo) {}
