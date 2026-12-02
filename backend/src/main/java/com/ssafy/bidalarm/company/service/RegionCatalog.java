package com.ssafy.bidalarm.company.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.ssafy.bidalarm.company.dto.Region;
import java.util.List;
import org.springframework.stereotype.Component;

/** 서버가 가진 지역 목록. FR-USER-03.1 (빈 껍데기) */
@Component
public class RegionCatalog {

  public RegionCatalog(ObjectMapper objectMapper) {}

  public List<Region> regions() {
    return List.of();
  }

  public boolean contains(String region) {
    return false;
  }
}
