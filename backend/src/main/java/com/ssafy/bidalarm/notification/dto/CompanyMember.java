package com.ssafy.bidalarm.notification.dto;

/** 회사와 그 회사의 ACTIVE 회원 한 명. FR-NOTI-01.6 */
public record CompanyMember(long companyId, long memberId) {}
