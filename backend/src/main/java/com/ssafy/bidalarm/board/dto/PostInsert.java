package com.ssafy.bidalarm.board.dto;

import java.time.LocalDateTime;

/** 글 저장 값. MyBatis가 만든 번호를 id에 채운다. */
public class PostInsert {

  private final long memberId;
  private final String category;
  private final String title;
  private final String content;
  private final String bidNo;
  private final LocalDateTime now;
  private long id;

  public PostInsert(
      long memberId,
      String category,
      String title,
      String content,
      String bidNo,
      LocalDateTime now) {
    this.memberId = memberId;
    this.category = category;
    this.title = title;
    this.content = content;
    this.bidNo = bidNo;
    this.now = now;
  }

  public long getMemberId() {
    return memberId;
  }

  public String getCategory() {
    return category;
  }

  public String getTitle() {
    return title;
  }

  public String getContent() {
    return content;
  }

  public String getBidNo() {
    return bidNo;
  }

  public LocalDateTime getNow() {
    return now;
  }

  public long getId() {
    return id;
  }

  public void setId(long id) {
    this.id = id;
  }
}
