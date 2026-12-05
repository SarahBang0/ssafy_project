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

/** FR-USER-03.6 면허 검색 API. DB를 읽지 않는다. 고정 시계(KST 2026-12-01 10:00). */
@SpringBootTest
@AutoConfigureMockMvc
class LicenseListTest {

  private static final ZoneId KST = ZoneId.of("Asia/Seoul");
  private static final String PATH = "/api/licenses";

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

  private List<String> keysOf(JsonNode node) {
    List<String> keys = new ArrayList<>();
    node.fieldNames().forEachRemaining(keys::add);
    return keys;
  }

  // 2
  @Test
  void 유효한_Access로_검색하면_200이고_정보통신공사업이_들어_있다() throws Exception {
    // Given 유효한 Access, 실제 목록 파일
    // When
    ResultActions result =
        mockMvc.perform(
            get(PATH).param("keyword", "정보통신공사").header("Authorization", "Bearer " + access()));

    // Then
    result.andExpect(status().isOk());
    JsonNode data =
        objectMapper.readTree(result.andReturn().getResponse().getContentAsString()).path("data");
    assertThat(keysOf(data)).containsExactly("licenses");
    boolean found = false;
    for (JsonNode license : data.path("licenses")) {
      assertThat(keysOf(license)).containsExactlyInAnyOrder("code", "name");
      if ("0036".equals(license.path("code").asText())
          && "정보통신공사업".equals(license.path("name").asText())) {
        found = true;
      }
    }
    assertThat(found).isTrue();
  }

  // 7 (회귀 보호: 연결만. 규칙은 LicenseCatalogTest)
  @Test
  void keyword가_없으면_200이고_licenses는_빈_배열이다() throws Exception {
    // When / Then
    mockMvc
        .perform(get(PATH).header("Authorization", "Bearer " + access()))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.success").value(true))
        .andExpect(jsonPath("$.data.licenses").isArray())
        .andExpect(jsonPath("$.data.licenses").isEmpty());
  }

  // 8 (회귀 보호)
  @Test
  void Access가_없으면_401이다() throws Exception {
    // When / Then
    mockMvc
        .perform(get(PATH).param("keyword", "정보통신공사"))
        .andExpect(status().isUnauthorized())
        .andExpect(jsonPath("$.success").value(false))
        .andExpect(jsonPath("$.error.code").value("UNAUTHORIZED"));
  }
}
