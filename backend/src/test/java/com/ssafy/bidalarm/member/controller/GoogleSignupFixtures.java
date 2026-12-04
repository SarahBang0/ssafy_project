package com.ssafy.bidalarm.member.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders;

/** FR-USER-10.3 테스트 공용: 고정 시각, 요청 만들기, 표별 행 수. */
public final class GoogleSignupFixtures {

  public static final ZoneId KST = ZoneId.of("Asia/Seoul");

  /** 2026-12-03 12:00:00 KST */
  public static final Instant T1200 = Instant.parse("2026-12-03T03:00:00Z");

  public static final String SUB = "sub-new-1";
  public static final String EMAIL = "newbie@gmail.com";
  public static final String NAME_MSG = "이름은 1~50자로 입력해 주세요";
  public static final String COMPANY_MSG = "회사명은 1~100자로 입력해 주세요";

  private GoogleSignupFixtures() {}

  /** 테스트가 시각을 옮길 수 있는 시계. 시작은 2026-12-03 12:00 KST. */
  public static final class MutableClock extends Clock {
    private volatile Instant instant = T1200;

    public void set(Instant next) {
      this.instant = next;
    }

    @Override
    public ZoneId getZone() {
      return KST;
    }

    @Override
    public Clock withZone(ZoneId zone) {
      return this;
    }

    @Override
    public Instant instant() {
      return instant;
    }
  }

  /** extra는 ticket·name·companyName 말고 더 보낼 칸(예: email). */
  public static MockHttpServletRequestBuilder signupRequest(
      ObjectMapper mapper, String ticket, String name, String companyName, Map<String, ?> extra) {
    Map<String, Object> body = new HashMap<>(extra);
    body.put("ticket", ticket);
    body.put("name", name);
    body.put("companyName", companyName);
    try {
      return MockMvcRequestBuilders.post("/api/auth/google/signup")
          .contentType(MediaType.APPLICATION_JSON)
          .content(mapper.writeValueAsString(body));
    } catch (Exception e) {
      throw new IllegalStateException(e);
    }
  }

  public static MockHttpServletRequestBuilder signupRequest(
      ObjectMapper mapper, String ticket, String name, String companyName) {
    return signupRequest(mapper, ticket, name, companyName, Map.of());
  }

  public static Map<String, Integer> counts(JdbcTemplate jdbc) {
    Map<String, Integer> counts = new LinkedHashMap<>();
    for (String table : List.of("company", "member", "member_oauth", "refresh_token")) {
      counts.put(table, jdbc.queryForObject("SELECT COUNT(*) FROM " + table, Integer.class));
    }
    return counts;
  }

  public static void clean(JdbcTemplate jdbc) {
    jdbc.update("DELETE FROM member_oauth");
    jdbc.update("DELETE FROM refresh_token");
    jdbc.update("DELETE FROM member");
    jdbc.update("DELETE FROM company");
  }
}
