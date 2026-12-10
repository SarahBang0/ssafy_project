package com.ssafy.bidalarm.bid.domain;

import java.util.List;

/** 판정 이유 한 건. 쓰지 않는 칸은 null (FR-BID-06.4 응답 모양). */
public record QualificationReason(
    String code,
    Integer groupNo,
    List<String> required,
    List<String> missing,
    List<String> limits,
    String companyRegion) {}
