package com.ssafy.bidalarm.agency.dto;

/** 리뷰 저장 값. MyBatis가 만든 번호를 id에 채운다. FR-REVIEW-02.1 */
public class AgencyReviewInsert {

  private long id;

  public long getId() {
    return id;
  }

  public void setId(long id) {
    this.id = id;
  }
}
