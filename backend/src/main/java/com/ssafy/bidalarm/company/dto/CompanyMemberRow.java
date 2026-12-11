package com.ssafy.bidalarm.company.dto;

import java.time.LocalDateTime;

/** 구성원 목록 조회 한 줄(DB 값). FR-USER-07.19 */
public record CompanyMemberRow(long id, String name, String role, LocalDateTime joinedAt) {}
