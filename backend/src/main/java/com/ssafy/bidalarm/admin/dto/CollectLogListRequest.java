package com.ssafy.bidalarm.admin.dto;

/** 수집 이력 목록 쿼리 (FR-ADMIN-01.3). 값 검사는 서비스에서 한다. */
public record CollectLogListRequest(Integer page, Integer size, String jobType, String status) {}
