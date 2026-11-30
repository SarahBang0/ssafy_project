package com.ssafy.bidalarm.bid.service;

/** 공고 저장 결과: 저장한 건수와 필수값이 비어 건너뛴 건수 (FR-DATA-01.4). */
public record SaveResult(int saved, int skipped) {}
