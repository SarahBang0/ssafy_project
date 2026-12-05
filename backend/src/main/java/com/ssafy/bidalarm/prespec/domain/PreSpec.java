package com.ssafy.bidalarm.prespec.domain;

import java.time.LocalDateTime;
import lombok.Getter;

/** pre_spec 행에서 카드에 쓰는 칼럼만 담는다. MyBatis가 필드에 직접 채운다. FR-WATCH-03.4 */
@Getter
public class PreSpec {
  private String preSpecNo;
  private String title;
  private String demandAgencyName;
  private Long budgetAmount;
  private LocalDateTime opinionCloseAt;
  private LocalDateTime registeredAt;
  private String specDocUrl;
}
