package com.ssafy.bidalarm.ai.service;

import static org.assertj.core.api.Assertions.assertThat;

import com.ssafy.bidalarm.ai.client.AiChecklist;
import com.ssafy.bidalarm.ai.client.AiCitation;
import com.ssafy.bidalarm.ai.dto.AiQuestionDetail;
import com.ssafy.bidalarm.global.auth.AuthMember;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;
import java.util.List;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;
import org.springframework.jdbc.core.JdbcTemplate;

/** FR-PRESPEC-02.5 케이스 9. 내 질문 조회에 task·sections가 붙는다. H2 + 고정 시계(KST 2026-12-07 10:00). */
@SpringBootTest
class AiQuestionChecklistGetServiceTest {

  private static final ZoneId KST = ZoneId.of("Asia/Seoul");
  private static final AuthMember ME = new AuthMember(1, 10, "OWNER");

  private static final String CHECKLIST_JSON =
      "{\"sections\":[{\"name\":\"제출 서류\",\"items\":[\"사업자등록증 [근거 1]\"]},"
          + "{\"name\":\"투입 인력\",\"items\":[]},"
          + "{\"name\":\"수행 실적\",\"items\":[\"유사 실적 3건\"]}],"
          + "\"citations\":[{\"n\":1,\"title\":\"규격서.pdf\",\"location\":\"3쪽\",\"url\":null}],"
          + "\"notice\":\"참고용 안내\",\"docNotice\":\"일부 문서는 읽지 못했어요\"}";
  private static final String CHAT_JSON =
      "{\"answer\":\"마감은 12월 10일이에요\",\"citations\":[],\"notice\":null,\"docNotice\":null}";

  @TestConfiguration
  static class TestBeans {
    @Bean
    @Primary
    Clock fixedClock() {
      return Clock.fixed(Instant.parse("2026-12-07T01:00:00Z"), KST);
    }
  }

  @Autowired AiQuestionService service;
  @Autowired JdbcTemplate jdbc;

  @BeforeEach
  void setUp() {
    clean();
    jdbc.update("INSERT INTO company (id, name) VALUES (10, '가나다건설')");
    jdbc.update(
        "INSERT INTO member (id, company_id, email, password_hash, name, role, status)"
            + " VALUES (1, 10, 'owner@member.test', 'x', '홍길동', 'OWNER', 'ACTIVE')");
    jdbc.update("INSERT INTO bid (bid_no) VALUES ('R26BK001')");
    jdbc.update(
        "INSERT INTO pre_spec (pre_spec_no, title, raw_json, collected_at)"
            + " VALUES ('R26BD001', '사전규격', '{}', '2026-12-01 09:00:00')");
  }

  @AfterEach
  void tearDown() {
    clean();
  }

  private void clean() {
    jdbc.update("DELETE FROM ai_question");
    jdbc.update("DELETE FROM pre_spec");
    jdbc.update("DELETE FROM bid");
    jdbc.update("DELETE FROM refresh_token");
    jdbc.update("DELETE FROM member");
    jdbc.update("DELETE FROM company");
  }

  private long insertDone(String task, String targetType, String targetNo, String answerJson) {
    jdbc.update(
        "INSERT INTO ai_question (member_id, target_type, target_no, task, question, status,"
            + " answer_json, collected_at, created_at, finished_at)"
            + " VALUES (1, ?, ?, ?, '질문', 'DONE', ?, '2026-12-06 09:00:00',"
            + " '2026-12-07 09:59:00', '2026-12-07 09:59:30')",
        targetType,
        targetNo,
        task,
        answerJson);
    return jdbc.queryForObject("SELECT MAX(id) FROM ai_question", Long.class);
  }

  // 9
  @Test
  void 끝난_CHECKLIST_질문은_task와_네_칸이_나오고_answer는_null이다() {
    // Given
    long id = insertDone("CHECKLIST", "PRE_SPEC", "R26BD001", CHECKLIST_JSON);

    // When
    AiQuestionDetail detail = service.get(ME, id);

    // Then
    assertThat(detail.task()).isEqualTo("CHECKLIST");
    assertThat(detail.sections())
        .containsExactly(
            new AiChecklist.Section("제출 서류", List.of("사업자등록증 [근거 1]")),
            new AiChecklist.Section("투입 인력", List.of()),
            new AiChecklist.Section("수행 실적", List.of("유사 실적 3건")));
    assertThat(detail.citations()).containsExactly(new AiCitation(1, "규격서.pdf", "3쪽", null));
    assertThat(detail.notice()).isEqualTo("참고용 안내");
    assertThat(detail.docNotice()).isEqualTo("일부 문서는 읽지 못했어요");
    assertThat(detail.answer()).isNull();
  }

  // 9
  @Test
  void 끝난_CHAT_질문은_task_CHAT과_answer가_나오고_sections는_null이다() {
    // Given
    long id = insertDone("CHAT", "BID", "R26BK001", CHAT_JSON);

    // When
    AiQuestionDetail detail = service.get(ME, id);

    // Then
    assertThat(detail.task()).isEqualTo("CHAT");
    assertThat(detail.answer()).isEqualTo("마감은 12월 10일이에요");
    assertThat(detail.sections()).isNull();
  }
}
