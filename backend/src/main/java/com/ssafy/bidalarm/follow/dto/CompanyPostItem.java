package com.ssafy.bidalarm.follow.dto;

import java.time.LocalDateTime;

/** 회사 작성 글의 한 줄. FR-FOLLOW-01.10 */
public record CompanyPostItem(
    long postId, String category, String title, LocalDateTime createdAt, long commentCount) {}
