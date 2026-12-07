package com.ssafy.bidalarm.prespec.domain;

/** 본공고 번호를 채울 대상 찜 행 하나와 그 사전규격의 후보 번호 문자열. FR-DATA-10.2 */
public record LinkTarget(long watchId, long companyId, String preSpecNo, String bidNoticeNos) {}
