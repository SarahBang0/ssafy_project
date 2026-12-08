package com.ssafy.bidalarm.bid.dto;

/** 본공고 상세의 사전규격 번호와 「○일 먼저 공개」 일수. 둘 다 없을 수 있다. FR-DATA-10.1 */
public record PreSpecLead(String preSpecNo, Integer leadDays) {}
