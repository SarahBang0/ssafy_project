package com.ssafy.bidalarm.company.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.ssafy.bidalarm.global.auth.AccessTokenProvider;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

/** FR-USER-03.1 지역 목록 API. DB를 읽지 않는다. 고정 시계(KST 2026-12-01 10:00). */
@SpringBootTest
@AutoConfigureMockMvc
class RegionListTest {

  private static final ZoneId KST = ZoneId.of("Asia/Seoul");
  private static final String PATH = "/api/regions";
  private static final List<String> SIDO_ORDER =
      List.of(
          "서울특별시",
          "부산광역시",
          "대구광역시",
          "인천광역시",
          "전남광주통합특별시",
          "대전광역시",
          "울산광역시",
          "세종특별자치시",
          "경기도",
          "강원특별자치도",
          "충청북도",
          "충청남도",
          "전북특별자치도",
          "경상북도",
          "경상남도",
          "제주특별자치도");

  @TestConfiguration
  static class TestBeans {
    @Bean
    @Primary
    Clock fixedClock() {
      return Clock.fixed(Instant.parse("2026-12-01T01:00:00Z"), KST);
    }
  }

  @Autowired MockMvc mockMvc;
  @Autowired ObjectMapper objectMapper;
  @Autowired AccessTokenProvider accessTokenProvider;

  private String access() {
    return accessTokenProvider.issue(1L, 10L, "OWNER").token();
  }

  private ResultActions regions(String accessToken) throws Exception {
    return mockMvc.perform(get(PATH).header("Authorization", "Bearer " + accessToken));
  }

  private JsonNode data() throws Exception {
    String json = regions(access()).andReturn().getResponse().getContentAsString();
    return objectMapper.readTree(json).path("data");
  }

  private JsonNode sido(String name) throws Exception {
    for (JsonNode region : data().path("regions")) {
      if (name.equals(region.path("name").asText())) {
        return region;
      }
    }
    throw new AssertionError("응답에 시·도가 없다: " + name);
  }

  private List<String> keysOf(JsonNode node) {
    List<String> keys = new ArrayList<>();
    node.fieldNames().forEachRemaining(keys::add);
    return keys;
  }

  private void 응답은_401_UNAUTHORIZED(ResultActions r) throws Exception {
    r.andExpect(status().isUnauthorized())
        .andExpect(jsonPath("$.success").value(false))
        .andExpect(jsonPath("$.error.code").value("UNAUTHORIZED"));
  }

  // 1
  @Test
  void 유효한_Access면_200이고_시도_16개가_정해진_순서로_온다() throws Exception {
    // Given 유효한 Access
    String token = access();

    // When
    ResultActions result = regions(token);

    // Then
    result.andExpect(status().isOk());
    JsonNode data =
        objectMapper.readTree(result.andReturn().getResponse().getContentAsString()).path("data");
    assertThat(keysOf(data)).containsExactly("regions");
    List<String> names = new ArrayList<>();
    int districtTotal = 0;
    for (JsonNode region : data.path("regions")) {
      assertThat(keysOf(region)).containsExactlyInAnyOrder("name", "districts");
      names.add(region.path("name").asText());
      districtTotal += region.path("districts").size();
    }
    assertThat(names).containsExactlyElementsOf(SIDO_ORDER);
    assertThat(districtTotal).isEqualTo(229);
  }

  // 2
  @Test
  void 서울특별시는_구_25개이고_강남구로_시작해_중랑구로_끝난다() throws Exception {
    // Given 유효한 Access
    // When
    JsonNode seoul = sido("서울특별시");

    // Then
    JsonNode districts = seoul.path("districts");
    assertThat(districts).hasSize(25);
    assertThat(districts.get(0).asText()).isEqualTo("강남구");
    assertThat(districts.get(24).asText()).isEqualTo("중랑구");
  }

  // 3
  @Test
  void 세종특별자치시는_districts가_null이_아니라_빈_배열이다() throws Exception {
    // Given 유효한 Access
    // When
    JsonNode sejong = sido("세종특별자치시");

    // Then
    assertThat(sejong.path("districts").isArray()).isTrue();
    assertThat(sejong.path("districts")).isEmpty();
  }

  // 4
  @Test
  void 모든_시도의_districts는_가나다순이다() throws Exception {
    // Given 유효한 Access
    // When
    JsonNode regions = data().path("regions");

    // Then
    assertThat(regions).hasSize(16);
    for (JsonNode region : regions) {
      List<String> districts = new ArrayList<>();
      region.path("districts").forEach(d -> districts.add(d.asText()));
      List<String> sorted = new ArrayList<>(districts);
      sorted.sort(null);
      assertThat(districts).as(region.path("name").asText()).isEqualTo(sorted);
    }
  }

  // 8 (회귀 보호)
  @Test
  void Access가_없으면_401이다() throws Exception {
    // When / Then
    응답은_401_UNAUTHORIZED(mockMvc.perform(get(PATH)));
  }

  // 8 (회귀 보호)
  @Test
  void 서명이_틀린_Access면_401이다() throws Exception {
    // Given 다른 비밀키로 서명한 토큰
    String forged =
        new AccessTokenProvider(
                "another-secret-another-secret-another-secret-0123456789",
                Clock.fixed(Instant.parse("2026-12-01T01:00:00Z"), KST))
            .issue(1L, 10L, "OWNER")
            .token();

    // When / Then
    응답은_401_UNAUTHORIZED(regions(forged));
  }
}
