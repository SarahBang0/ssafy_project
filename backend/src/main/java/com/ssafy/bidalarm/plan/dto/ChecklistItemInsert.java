package com.ssafy.bidalarm.plan.dto;

/** 항목 저장 입력. 저장 뒤 id에 생성된 키가 채워진다. FR-PLAN-02.2 */
public class ChecklistItemInsert {

  private long watchId;
  private long companyId;
  private String title;
  private long id;

  public ChecklistItemInsert(long watchId, long companyId, String title) {
    this.watchId = watchId;
    this.companyId = companyId;
    this.title = title;
  }

  public long getWatchId() {
    return watchId;
  }

  public long getCompanyId() {
    return companyId;
  }

  public String getTitle() {
    return title;
  }

  public long getId() {
    return id;
  }

  public void setId(long id) {
    this.id = id;
  }
}
