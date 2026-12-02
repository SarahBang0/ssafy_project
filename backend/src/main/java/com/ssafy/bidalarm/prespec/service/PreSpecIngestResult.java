package com.ssafy.bidalarm.prespec.service;

/** 사전규격 구간 하나 적재 결과: 호출 수·저장 수·건너뜀 수 (FR-DATA-09.5). */
public record PreSpecIngestResult(int callCount, int saved, int skipped) {}
