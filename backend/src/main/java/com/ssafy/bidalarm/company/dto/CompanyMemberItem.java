package com.ssafy.bidalarm.company.dto;

import java.time.OffsetDateTime;

/** 우리 회사 구성원 목록의 한 줄. FR-USER-07.19 */
public record CompanyMemberItem(long id, String name, String role, OffsetDateTime joinedAt) {}
