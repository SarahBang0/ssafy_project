package com.ssafy.bidalarm.prespec.domain;

import java.time.LocalDateTime;

/** 공고의 최초 차수(000) 공고일시. FR-DATA-10.2 */
public record FirstNoticedAt(String bidNo, LocalDateTime noticedAt) {}
