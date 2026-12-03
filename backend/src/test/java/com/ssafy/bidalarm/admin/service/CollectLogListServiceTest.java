package com.ssafy.bidalarm.admin.service;

import static org.assertj.core.api.Assertions.assertThat;

import com.ssafy.bidalarm.admin.dto.CollectLogItem;
import com.ssafy.bidalarm.admin.dto.CollectLogListResponse;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;

/** FR-ADMIN-01.2 수집 이력 꺼내기. */
@SpringBootTest
class CollectLogListServiceTest {

  private static final LocalDateTime BASE = LocalDateTime.of(2026, 12, 3, 0, 0);

  @Autowired CollectLogListService service;
  @Autowired JdbcTemplate jdbc;

  @BeforeEach
  @AfterEach
  void clean() {
    jdbc.update("DELETE FROM collect_log");
  }

  private void insert(long id, String jobType, String status, LocalDateTime startedAt) {
    jdbc.update(
        "INSERT INTO collect_log (id, job_type, range_start, range_end, status, started_at,"
            + " finished_at) VALUES (?, ?, ?, ?, ?, ?, ?)",
        id,
        jobType,
        startedAt.minusHours(1),
        startedAt,
        status,
        startedAt,
        startedAt);
  }

  private void insertWithError(long id, String errorMessage) {
    jdbc.update(
        "INSERT INTO collect_log (id, job_type, range_start, range_end, status, error_code,"
            + " error_message, started_at, finished_at) VALUES (?, 'BID', ?, ?, 'FAILED', '22',"
            + " ?, ?, ?)",
        id,
        BASE,
        BASE,
        errorMessage,
        BASE,
        BASE);
  }

  private List<Long> ids(CollectLogListResponse r) {
    return r.items().stream().map(CollectLogItem::id).toList();
  }

  @Test
  @DisplayName("[1] 시작 시각이 늦은 순으로, 같으면 id가 큰 순으로 나온다")
  void 시작시각_내림차순_같으면_id_내림차순() {
    insert(20, "BID", "SUCCESS", BASE.withHour(10));
    insert(10, "BID", "SUCCESS", BASE.withHour(14));
    insert(30, "BID", "SUCCESS", BASE.withHour(12));
    insert(40, "BID", "SUCCESS", BASE.withHour(14));

    CollectLogListResponse r = service.list(null, null, 1, 20);

    assertThat(ids(r)).containsExactly(40L, 10L, 30L, 20L);
  }

  @Test
  @DisplayName("[2] 21건을 20건씩 나누면 20건과 1건이고 겹치거나 빠진 id가 없다")
  void 쪽나눔_20건과_1건() {
    for (int i = 1; i <= 21; i++) {
      insert(i, "BID", "SUCCESS", BASE.plusMinutes(i));
    }

    CollectLogListResponse p1 = service.list(null, null, 1, 20);
    CollectLogListResponse p2 = service.list(null, null, 2, 20);

    List<Long> all = new ArrayList<>(ids(p1));
    all.addAll(ids(p2));
    assertThat(p1.items()).hasSize(20);
    assertThat(p2.items()).hasSize(1);
    assertThat(all).doesNotHaveDuplicates().hasSize(21);
    assertThat(p1.totalCount()).isEqualTo(21);
    assertThat(p2.totalCount()).isEqualTo(21);
    assertThat(p1.page()).isEqualTo(1);
    assertThat(p1.size()).isEqualTo(20);
    assertThat(p2.page()).isEqualTo(2);
    assertThat(p2.size()).isEqualTo(20);
  }

  @Test
  @DisplayName("[3a] 0건이면 빈 목록과 totalCount 0")
  void 영건이면_빈_목록() {
    CollectLogListResponse r = service.list(null, null, 1, 20);

    assertThat(r.items()).isEmpty();
    assertThat(r.totalCount()).isZero();
  }

  @Test
  @DisplayName("[3b] 3건에 2쪽을 요청하면 빈 목록이고 totalCount는 3")
  void 범위를_넘는_쪽은_빈_목록() {
    for (int i = 1; i <= 3; i++) {
      insert(i, "BID", "SUCCESS", BASE.plusMinutes(i));
    }

    CollectLogListResponse r = service.list(null, null, 2, 20);

    assertThat(r.items()).isEmpty();
    assertThat(r.totalCount()).isEqualTo(3);
  }

  @Test
  @DisplayName("[3c] page가 int 최댓값이어도 예외 없이 빈 목록이고 totalCount는 3")
  void 쪽_번호가_int_최댓값이어도_빈_목록() {
    for (int i = 1; i <= 3; i++) {
      insert(i, "BID", "SUCCESS", BASE.plusMinutes(i));
    }

    CollectLogListResponse r = service.list(null, null, Integer.MAX_VALUE, 20);

    assertThat(r.items()).isEmpty();
    assertThat(r.totalCount()).isEqualTo(3);
  }

  private void insertFilterData() {
    String[] types = {"BID", "PRE_SPEC"};
    String[] statuses = {"RUNNING", "SUCCESS", "FAILED"};
    long id = 1;
    int n = 1;
    for (String t : types) {
      for (String s : statuses) {
        for (int k = 0; k < n; k++) {
          insert(id, t, s, BASE.plusMinutes(id));
          id++;
        }
        n++;
      }
    }
    // BID: RUNNING 1, SUCCESS 2, FAILED 3 / PRE_SPEC: RUNNING 4, SUCCESS 5, FAILED 6
  }

  @Test
  @DisplayName("[4a] 종류만 거르면 그 종류의 행만 나오고 totalCount도 거른 수")
  void 종류만_거른다() {
    insertFilterData();

    CollectLogListResponse r = service.list("PRE_SPEC", null, 1, 50);

    assertThat(r.items()).hasSize(15).allMatch(i -> i.jobType().equals("PRE_SPEC"));
    assertThat(r.totalCount()).isEqualTo(15);
  }

  @Test
  @DisplayName("[4b] 상태만 거르면 그 상태의 행만 나오고 totalCount도 거른 수")
  void 상태만_거른다() {
    insertFilterData();

    CollectLogListResponse r = service.list(null, "FAILED", 1, 50);

    assertThat(r.items()).hasSize(9).allMatch(i -> i.status().equals("FAILED"));
    assertThat(r.totalCount()).isEqualTo(9);
  }

  @Test
  @DisplayName("[4c] 종류와 상태를 함께 거르면 둘 다 맞는 행만 나온다")
  void 종류와_상태를_함께_거른다() {
    insertFilterData();

    CollectLogListResponse r = service.list("BID", "SUCCESS", 1, 50);

    assertThat(r.items())
        .hasSize(2)
        .allMatch(i -> i.jobType().equals("BID") && i.status().equals("SUCCESS"));
    assertThat(r.totalCount()).isEqualTo(2);
  }

  @Test
  @DisplayName("[5a] 모든 칸이 저장된 값 그대로 나오고 소요 시간은 끝-시작 초")
  void 실패행은_저장값_그대로_소요시간_75초() {
    LocalDateTime start = LocalDateTime.of(2026, 12, 2, 23, 59, 50);
    LocalDateTime end = LocalDateTime.of(2026, 12, 3, 0, 1, 5);
    jdbc.update(
        "INSERT INTO collect_log (id, job_type, range_start, range_end, status, inserted_count,"
            + " updated_count, failed_count, retry_count, error_code, error_message, started_at,"
            + " finished_at) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)",
        77L,
        "PRE_SPEC",
        LocalDateTime.of(2026, 12, 2, 20, 0),
        LocalDateTime.of(2026, 12, 2, 21, 30),
        "FAILED",
        11,
        22,
        33,
        4,
        "22",
        "한도 초과",
        start,
        end);

    CollectLogListResponse r = service.list(null, null, 1, 20);

    assertThat(r.items())
        .containsExactly(
            new CollectLogItem(
                77L,
                "PRE_SPEC",
                "FAILED",
                LocalDateTime.of(2026, 12, 2, 20, 0),
                LocalDateTime.of(2026, 12, 2, 21, 30),
                11,
                22,
                33,
                4,
                "22",
                "한도 초과",
                start,
                end,
                75L));
  }

  @Test
  @DisplayName("[5b] 시작과 끝이 같으면 소요 시간 0, 성공 행의 오류 칸은 null")
  void 성공행은_소요시간_0_오류칸_null() {
    insert(1, "BID", "SUCCESS", BASE.withHour(9));

    CollectLogItem item = service.list(null, null, 1, 20).items().get(0);

    assertThat(item.durationSeconds()).isEqualTo(0L);
    assertThat(item.errorCode()).isNull();
    assertThat(item.errorMessage()).isNull();
  }

  @Test
  @DisplayName("[6] 끝 시각이 없는 RUNNING 행은 finishedAt·durationSeconds가 null이고 건수는 0")
  void 진행중_행은_끝시각과_소요시간이_null() {
    jdbc.update(
        "INSERT INTO collect_log (id, job_type, range_start, range_end, status, started_at)"
            + " VALUES (1, 'BID', ?, ?, 'RUNNING', ?)",
        BASE.minusHours(1),
        BASE,
        BASE);

    CollectLogItem item = service.list(null, null, 1, 20).items().get(0);

    assertThat(item.finishedAt()).isNull();
    assertThat(item.durationSeconds()).isNull();
    assertThat(item.insertedCount()).isZero();
    assertThat(item.updatedCount()).isZero();
    assertThat(item.failedCount()).isZero();
    assertThat(item.retryCount()).isZero();
  }

  @Test
  @DisplayName("[7a] 오류 글이 200자면 그대로 나온다")
  void 오류글_200자는_그대로() {
    String msg = "가".repeat(200);
    insertWithError(1, msg);

    assertThat(service.list(null, null, 1, 20).items().get(0).errorMessage()).isEqualTo(msg);
  }

  @Test
  @DisplayName("[7b] 오류 글이 201자면 앞 200자만 나오고 DB의 글은 그대로")
  void 오류글_201자는_앞_200자() {
    String msg = "가".repeat(200) + "나";
    insertWithError(1, msg);

    String shown = service.list(null, null, 1, 20).items().get(0).errorMessage();

    assertThat(shown).isEqualTo("가".repeat(200));
    assertThat(
            jdbc.queryForObject("SELECT error_message FROM collect_log WHERE id = 1", String.class))
        .isEqualTo(msg);
  }

  @Test
  @DisplayName("[7c] 200번째 글자가 이모지 앞 절반이면 이모지를 뺀 199자로 자른다")
  void 오류글_이모지가_200자_경계에_걸리면_뺀다() {
    String head = "가".repeat(199);
    insertWithError(1, head + "😀" + "나");

    assertThat(service.list(null, null, 1, 20).items().get(0).errorMessage()).isEqualTo(head);
  }

  @Test
  @DisplayName("[7d] 이모지가 200자 안에 끝나면 이모지까지 포함해 자른다")
  void 오류글_이모지가_200자_안에_끝나면_포함한다() {
    String head = "가".repeat(198);
    insertWithError(1, head + "😀" + "나");

    assertThat(service.list(null, null, 1, 20).items().get(0).errorMessage())
        .isEqualTo(head + "😀");
  }
}
