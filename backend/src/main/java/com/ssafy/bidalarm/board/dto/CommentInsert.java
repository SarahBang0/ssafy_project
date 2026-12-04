package com.ssafy.bidalarm.board.dto;

import java.time.LocalDateTime;

/** 댓글 저장 값. MyBatis가 만든 번호를 id에 채운다. */
public class CommentInsert {

  private final long postId;
  private final long memberId;
  private final String content;
  private final LocalDateTime now;
  private long id;

  public CommentInsert(long postId, long memberId, String content, LocalDateTime now) {
    this.postId = postId;
    this.memberId = memberId;
    this.content = content;
    this.now = now;
  }

  public long getPostId() {
    return postId;
  }

  public long getMemberId() {
    return memberId;
  }

  public String getContent() {
    return content;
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
