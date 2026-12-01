package com.ssafy.bidalarm.bid.dto;

import java.time.LocalDate;

/** 공고 검색 요청 쿼리. FR-BID-02.7 */
public record BidSearchRequest(
    String keyword,
    String agency,
    Long minPrice,
    Long maxPrice,
    LocalDate closeFrom,
    LocalDate closeTo,
    String category,
    Boolean negotiation,
    Boolean includeClosed,
    String sort,
    Integer page,
    Integer size) {}
