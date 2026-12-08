package com.ssafy.bidalarm.prespec.domain;

/** 연결된 찜 행 하나. FR-DATA-10.2 */
public record LinkedWatch(long watchId, long companyId, String bidNo, String preSpecNo) {}
