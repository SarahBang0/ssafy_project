package com.ssafy.bidalarm.bid.service;

import java.util.List;
import java.util.Map;

/** 한 구간의 지역·면허 제한을 끝 페이지까지 받은 결과. 호출 횟수는 지역 + 면허. */
public record CollectedLimits(
    List<Map<String, String>> regions, List<Map<String, String>> licenses, int callCount) {}
