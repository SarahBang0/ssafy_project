package com.ssafy.bidalarm.bid.dto;

import java.time.LocalDateTime;

/** 홈 응답. FR-BID-01.4 */
public record HomeResponse(
    LocalDateTime collectedAt, HomeSectionResponse closingSoon, HomeSectionResponse today) {}
