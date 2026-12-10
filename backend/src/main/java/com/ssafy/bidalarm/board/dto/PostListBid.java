package com.ssafy.bidalarm.board.dto;

/** 글 목록 한 줄에 붙는 공고 요약(최신 차수). FR-BOARD-03.8 */
public record PostListBid(String bidNoticeNo, String title, String status) {}
