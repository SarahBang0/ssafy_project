package com.ssafy.bidalarm.global.client;

import java.util.List;
import java.util.Map;

/** 제한(지역·면허) 한 쪽 응답. 한 행은 받은 필드 이름 → 값이다. FR-DATA-07.1 */
public record G2bLimitPage(
    String resultCode,
    int totalCount,
    int pageNo,
    int numOfRows,
    List<Map<String, String>> items) {}
