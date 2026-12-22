package com.ssafy.bidalarm.agency.mapper;

import static org.assertj.core.api.Assertions.assertThat;

import javax.sql.DataSource;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;

/** FR-PRESPEC-01.12 이름으로 기관 코드 찾기 (케이스 1~5). */
@SpringBootTest
class AgencySoleCodeByNameTest {

  @Autowired AgencyMapper mapper;
  @Autowired DataSource dataSource;

  JdbcTemplate jdbc;

  @BeforeEach
  void setUp() {
    jdbc = new JdbcTemplate(dataSource);
    jdbc.update("DELETE FROM agency");
  }

  @AfterEach
  void tearDown() {
    jdbc.update("DELETE FROM agency");
  }

  private void agency(String code, String name) {
    jdbc.update("INSERT INTO agency (code, name) VALUES (?, ?)", code, name);
  }

  // 1
  @Test
  void 이름이_같은_기관이_하나면_그_코드를_돌려준다() {
    agency("A1", "서울특별시 강남구");

    assertThat(mapper.findSoleCodeByName("서울특별시 강남구")).contains("A1");
  }

  // 2
  @Test
  void 이름이_같은_기관이_둘이면_비어_있다() {
    agency("A1", "서울특별시 강남구");
    agency("A2", "서울특별시 강남구");

    assertThat(mapper.findSoleCodeByName("서울특별시 강남구")).isEmpty();
  }

  // 3
  @Test
  void 그_이름의_기관이_없으면_비어_있다() {
    agency("A1", "서울특별시 서초구");

    assertThat(mapper.findSoleCodeByName("서울특별시 강남구")).isEmpty();
  }

  // 4
  @Test
  void 기관_이름_끝에_공백이_있어도_공백_없는_이름으로_찾는다() {
    agency("A1", "강남구 ");

    assertThat(mapper.findSoleCodeByName("강남구")).contains("A1");
  }

  // 5
  @Test
  void 띄어쓰기만_다른_이름은_찾지_못한다() {
    agency("A1", "서울특별시 강남구");

    assertThat(mapper.findSoleCodeByName("서울특별시강남구")).isEmpty();
  }
}
