package com.ssafy.bidalarm.ai.dto;

import java.time.LocalDateTime;

/** ai_question INSERT 값. id는 INSERT 뒤 채워진다. FR-AI-01.7 */
public class AiQuestionInsert {
  private Long id;
  private final long memberId;
  private final String targetType;
  private final String targetNo;
  private final String question;
  private final String task;
  private final LocalDateTime createdAt;

  public AiQuestionInsert(
      long memberId, String targetType, String targetNo, String question, LocalDateTime createdAt) {
    this(memberId, targetType, targetNo, question, createdAt, "CHAT");
  }

  public AiQuestionInsert(
      long memberId,
      String targetType,
      String targetNo,
      String question,
      LocalDateTime createdAt,
      String task) {
    this.task = task;
    this.memberId = memberId;
    this.targetType = targetType;
    this.targetNo = targetNo;
    this.question = question;
    this.createdAt = createdAt;
  }

  public Long getId() {
    return id;
  }

  public void setId(Long id) {
    this.id = id;
  }

  public long getMemberId() {
    return memberId;
  }

  public String getTargetType() {
    return targetType;
  }

  public String getTargetNo() {
    return targetNo;
  }

  public String getQuestion() {
    return question;
  }

  public String getTask() {
    return task;
  }

  public LocalDateTime getCreatedAt() {
    return createdAt;
  }
}
