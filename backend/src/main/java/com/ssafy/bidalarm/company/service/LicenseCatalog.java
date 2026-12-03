package com.ssafy.bidalarm.company.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.ssafy.bidalarm.company.dto.License;
import java.util.List;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

/** 서버가 가진 면허 목록과 이름 검색. FR-USER-03.6 (빈 껍데기) */
@Component
public class LicenseCatalog {

  @Autowired
  public LicenseCatalog(ObjectMapper objectMapper) {
    // 실제 파일(company/licenses.json)을 읽는 것은 Green에서
  }

  // 작은 목록으로 규칙을 확인하는 테스트용
  LicenseCatalog(List<License> licenses) {}

  public List<License> licenses() {
    return List.of();
  }

  public List<License> search(String keyword) {
    return List.of();
  }
}
