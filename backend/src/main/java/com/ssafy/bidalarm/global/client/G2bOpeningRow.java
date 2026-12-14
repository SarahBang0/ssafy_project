package com.ssafy.bidalarm.global.client;

/** 개찰결과 한 줄. 조달청 글자 그대로이며, 필드가 없거나 JSON null이면 null. */
public record G2bOpeningRow(
    String rank,
    String companyName,
    String businessNo,
    String bidAmount,
    String bidRate,
    String remark,
    String bidOrd,
    String rebidNo) {}
