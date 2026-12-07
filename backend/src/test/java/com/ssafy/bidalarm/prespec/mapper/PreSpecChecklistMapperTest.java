package com.ssafy.bidalarm.prespec.mapper;

import static org.assertj.core.api.Assertions.assertThat;

import com.ssafy.bidalarm.prespec.dto.PreSpecChecklistRow;
import java.time.LocalDateTime;
import java.util.Optional;
import javax.sql.DataSource;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mybatis.spring.boot.test.autoconfigure.MybatisTest;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.jdbc.AutoConfigureTestDatabase;
import org.springframework.jdbc.core.JdbcTemplate;

/** FR-PRESPEC-02.3 체크리스트 저장본 읽기 (테이블 pre_spec_checklist). */
@MybatisTest
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
class PreSpecChecklistMapperTest {

  private static final String NO = "R26BD00271675";
  private static final String RESULT_JSON =
      "{\"sections\":[{\"name\":\"제출 서류\",\"items\":[\"사업자등록증 [근거 1]\"]},"
          + "{\"name\":\"투입 인력\",\"items\":[]},"
          + "{\"name\":\"수행 실적\",\"items\":[\"유사 실적 3건\"]}],"
          + "\"citations\":[{\"n\":1,\"title\":\"규격서.pdf\",\"location\":\"3쪽\",\"url\":null}],"
          + "\"notice\":null}";

  @Autowired PreSpecChecklistMapper mapper;
  @Autowired DataSource dataSource;

  JdbcTemplate jdbc;

  @BeforeEach
  void setUp() {
    jdbc = new JdbcTemplate(dataSource);
    jdbc.update("DELETE FROM pre_spec_checklist");
  }

  // 케이스 1
  @Test
  void 저장된_행의_결과_JSON과_만든_시각을_읽는다() {
    jdbc.update(
        "INSERT INTO pre_spec_checklist (pre_spec_no, result_json, made_at) VALUES (?, ? FORMAT JSON, ?)",
        NO,
        RESULT_JSON,
        LocalDateTime.of(2026, 12, 7, 10, 0, 0));

    Optional<PreSpecChecklistRow> row = mapper.findByNo(NO);

    assertThat(row).isPresent();
    assertThat(row.get().preSpecNo()).isEqualTo(NO);
    assertThat(row.get().resultJson()).contains("\"sections\"").contains("사업자등록증 [근거 1]");
    assertThat(row.get().madeAt()).isEqualTo(LocalDateTime.of(2026, 12, 7, 10, 0, 0));
  }

  // 케이스 2
  @Test
  void 저장된_행이_없으면_빈_값이다() {
    assertThat(mapper.findByNo(NO)).isEmpty();
  }
}
