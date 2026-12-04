package com.ssafy.bidalarm.board.dto;

/** 글쓴이 표시. 탈퇴했으면 companyId·companyName은 null. */
public record PostAuthor(Long companyId, String companyName, boolean withdrawn) {}
