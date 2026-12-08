package com.ssafy.bidalarm.follow.dto;

import java.util.List;

/** 회사 작성 글 한 쪽. FR-FOLLOW-01.10 */
public record CompanyPostsResponse(
    List<CompanyPostItem> items, int page, int size, long totalCount) {}
