package com.ssafy.bidalarm.board.dto;

/** 글쓴이 표시. 탈퇴했으면 companyId·companyName은 null. */
public record PostAuthor(Long companyId, String companyName, boolean withdrawn) {

  /** 회원 상태가 ACTIVE가 아니면 탈퇴로 본다. 글 보기·글 목록이 같이 쓴다. */
  public static PostAuthor of(String memberStatus, Long companyId, String companyName) {
    if (!"ACTIVE".equals(memberStatus)) {
      return new PostAuthor(null, null, true);
    }
    return new PostAuthor(companyId, companyName, false);
  }
}
