package com.ssafy.bidalarm.agency.dto;

import java.time.LocalDateTime;

/** 리뷰 저장 값. MyBatis가 만든 번호를 id에 채운다. FR-REVIEW-02.1 */
public class AgencyReviewInsert {

  private long id;
  private final long agencyId;
  private final long memberId;
  private final int ratingChange;
  private final int ratingPayment;
  private final int ratingCommunication;
  private final String content;
  private final LocalDateTime now;

  public AgencyReviewInsert(
      long agencyId,
      long memberId,
      int ratingChange,
      int ratingPayment,
      int ratingCommunication,
      String content,
      LocalDateTime now) {
    this.agencyId = agencyId;
    this.memberId = memberId;
    this.ratingChange = ratingChange;
    this.ratingPayment = ratingPayment;
    this.ratingCommunication = ratingCommunication;
    this.content = content;
    this.now = now;
  }

  public long getId() {
    return id;
  }

  public void setId(long id) {
    this.id = id;
  }

  public long getAgencyId() {
    return agencyId;
  }

  public long getMemberId() {
    return memberId;
  }

  public int getRatingChange() {
    return ratingChange;
  }

  public int getRatingPayment() {
    return ratingPayment;
  }

  public int getRatingCommunication() {
    return ratingCommunication;
  }

  public String getContent() {
    return content;
  }

  public LocalDateTime getNow() {
    return now;
  }
}
