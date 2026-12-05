package com.ssafy.bidalarm.company.service;

import static org.assertj.core.api.Assertions.assertThat;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.ssafy.bidalarm.company.dto.Region;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

/** FR-USER-03.1 서버 지역 목록. Spring 없이 파일에서 읽는다. */
class RegionCatalogTest {

  private final RegionCatalog catalog = new RegionCatalog(new ObjectMapper());

  // 5
  @Test
  void 저장할_수_있는_값은_245개이고_겹침_공백_길이초과_금지_이름이_없다() {
    // Given 서버 목록 파일
    // When 시·도, "시·도 시·군·구" 값을 만든다
    List<String> values = new ArrayList<>();
    List<String> parts = new ArrayList<>();
    for (Region region : catalog.regions()) {
      values.add(region.name());
      parts.add(region.name());
      for (String district : region.districts()) {
        values.add(region.name() + " " + district);
        parts.add(district);
      }
    }

    // Then
    assertThat(values).hasSize(245);
    Set<String> unique = new HashSet<>(values);
    assertThat(unique).hasSize(245);
    assertThat(parts).noneMatch(p -> p.contains(" "));
    assertThat(values).allMatch(v -> v.length() <= 30);
    assertThat(unique).doesNotContain("광주광역시", "전라남도");
  }

  // 6
  @ParameterizedTest
  @ValueSource(strings = {"경기도 수원시", "경기도", "세종특별자치시"})
  void 목록에_있는_값은_contains가_true다(String value) {
    // When / Then
    assertThat(catalog.contains(value)).isTrue();
  }

  // 7
  @ParameterizedTest
  @ValueSource(strings = {"수원시", "경기도 강남구", "경기도  수원시", "광주광역시"})
  void 목록에_없는_값은_contains가_false다(String value) {
    // Given 목록이 실제로 읽혀 있다
    assertThat(catalog.contains("경기도")).isTrue();

    // When / Then
    assertThat(catalog.contains(value)).isFalse();
  }
}
