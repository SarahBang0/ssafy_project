package com.ssafy.bidalarm.company.service;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.ssafy.bidalarm.company.dto.Region;
import java.io.IOException;
import java.io.InputStream;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Component;

/** 서버가 가진 지역 목록. FR-USER-03.1 */
@Component
public class RegionCatalog {

  private final List<Region> regions;
  private final Set<String> values = new HashSet<>();

  // 파일이 없거나 깨지면 빈 목록으로 넘어가지 않고 앱이 켜지지 않게 예외를 던진다.
  public RegionCatalog(ObjectMapper objectMapper) {
    try (InputStream in = new ClassPathResource("company/regions.json").getInputStream()) {
      this.regions = List.copyOf(objectMapper.readValue(in, new TypeReference<List<Region>>() {}));
    } catch (IOException e) {
      throw new IllegalStateException("지역 목록 파일(company/regions.json)을 읽지 못했습니다", e);
    }
    for (Region region : regions) {
      values.add(region.name());
      for (String district : region.districts()) {
        values.add(region.name() + " " + district);
      }
    }
  }

  public List<Region> regions() {
    return regions;
  }

  public boolean contains(String region) {
    return values.contains(region);
  }
}
