package com.ssafy.bidalarm.prespec.service;

/** 사전규격 저장 결과: 저장한 건수와 건너뛴 건수 (FR-DATA-09.4). */
public record PreSpecSaveResult(int saved, int skipped) {}
