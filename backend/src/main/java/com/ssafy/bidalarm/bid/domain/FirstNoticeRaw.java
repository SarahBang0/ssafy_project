package com.ssafy.bidalarm.bid.domain;

import java.time.LocalDateTime;

/** 공고의 최초 차수(000) 행에서 읽은 원문과 공고일시. FR-DATA-10.1 */
public record FirstNoticeRaw(String rawJson, LocalDateTime noticedAt) {}
