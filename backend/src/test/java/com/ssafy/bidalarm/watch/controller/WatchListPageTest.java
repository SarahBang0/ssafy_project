package com.ssafy.bidalarm.watch.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.test.web.servlet.ResultActions;

/**
 * FR-WATCH-03.3 페이지·{@code sort} 검증. {@code page}·{@code size} 적용과 기본값, 400 검사, 마지막 쪽 너머, 쪽을 넘나드는
 * 순서 일관성을 확인한다 (케이스 5~13. 1~4는 {@link WatchListSortTest}, 14는 {@link WatchListTest}의 [3], 15는 기존
 * 테스트를 그대로 돌려 확인한다).
 */
@ExtendWith(OutputCaptureExtension.class)
class WatchListPageTest extends WatchApiTestBase {

  private static final DateTimeFormatter DB_TIME =
      DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

  /** 고정 시계(12/03 10:00)보다 hours 시간 뒤(음수면 앞). */
  private static String closeAt(int hours) {
    return LocalDateTime.of(2026, 12, 3, 10, 0).plusHours(hours).format(DB_TIME);
  }

  /** 서로 다른 마감의 찜 count개를 넣는다. 번호 1부터. */
  private void insertDistinctWatches(int count) {
    for (int n = 1; n <= count; n++) {
      insertSortBidWatch(n, closeAt(n));
    }
  }

  // 5
  @ParameterizedTest(name = "{displayName} (마감 전 {0}·지남 {1}·없음 {2})")
  @DisplayName("[5] 찜 7개를 size=3으로 1·2·3쪽 읽으면 3·3·1건이고, 이어 붙이면 size=20 한 번과 같은 전체 순서다")
  @CsvSource({"3,3,1", "2,3,2", "4,2,1"})
  void 쪽을_이어_붙이면_전체_순서와_같다(int future, int closed, int none) throws Exception {
    // Given 마감 전 future개·지남 closed개·없음 none개. 넣는 순서가 정답과 다르도록
    // 지남은 최근 것부터, 마감 전은 빠른 것부터 넣어 (id 내림차순이면 둘 다 정답과 반대), 없음은 마지막
    int n = 0;
    List<String> expectedFuture = new ArrayList<>();
    List<String> expectedClosed = new ArrayList<>();
    List<String> expectedNone = new ArrayList<>();
    for (int i = 1; i <= closed; i++) { // 지남: 12/02 10:00 - i시간 (i 작은 것이 더 최근)
      insertSortBidWatch(++n, closeAt(-24 - i));
      expectedClosed.add(sortBidNo(n)); // 먼저 넣은 것이 더 최근 → 정답에서도 앞
    }
    for (int i = 1; i <= future; i++) { // 마감 전: 12/04 10:00 + i시간
      insertSortBidWatch(++n, closeAt(24 + i));
      expectedFuture.add(sortBidNo(n));
    }
    for (int i = 0; i < none; i++) {
      insertSortBidWatch(++n, null);
      expectedNone.add(0, sortBidNo(n)); // id 큰 것 먼저
    }
    List<String> expected = new ArrayList<>(expectedFuture);
    expected.addAll(expectedClosed);
    expected.addAll(expectedNone);
    String authorization = 김철수();

    // When
    ResultActions page1 = getWatchesWithQuery(authorization, "size", "3", "page", "1");
    ResultActions page2 = getWatchesWithQuery(authorization, "size", "3", "page", "2");
    ResultActions page3 = getWatchesWithQuery(authorization, "size", "3", "page", "3");
    ResultActions whole = getWatchesWithQuery(authorization, "size", "20");

    // Then 쪽마다 3·3·1건, totalCount 7, 응답 page·size는 요청대로
    page1
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.data.items", hasSize(3)))
        .andExpect(jsonPath("$.data.page").value(1))
        .andExpect(jsonPath("$.data.size").value(3))
        .andExpect(jsonPath("$.data.totalCount").value(7));
    page2
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.data.items", hasSize(3)))
        .andExpect(jsonPath("$.data.page").value(2))
        .andExpect(jsonPath("$.data.totalCount").value(7));
    page3
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.data.items", hasSize(1)))
        .andExpect(jsonPath("$.data.page").value(3))
        .andExpect(jsonPath("$.data.totalCount").value(7));
    // And 이어 붙이면 기대한 전체 순서이고 size=20 한 번과 같다 (한 건이 두 쪽에 나오거나 빠지지 않는다)
    List<String> joined = new ArrayList<>(itemBidNos(page1));
    joined.addAll(itemBidNos(page2));
    joined.addAll(itemBidNos(page3));
    assertThat(joined).containsExactlyElementsOf(expected);
    assertThat(itemBidNos(whole)).containsExactlyElementsOf(joined);
  }

  // 6
  @Test
  @DisplayName("[6] 쿼리가 없으면 page 1·size 20이고 totalCount는 우리 회사 전체 찜 수다")
  void 쿼리가_없으면_기본_page와_size이고_totalCount는_회사_전체다() throws Exception {
    // Given 우리 회사 찜 21개와 다른 회사 찜 1개
    insertDistinctWatches(21);
    insertBidWatch(COMPANY_B, CLOSED, PARK);

    // When
    ResultActions result = getWatches(김철수());

    // Then 첫 20건, totalCount 21 (다른 회사 제외)
    result
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.data.items", hasSize(20)))
        .andExpect(jsonPath("$.data.page").value(1))
        .andExpect(jsonPath("$.data.size").value(20))
        .andExpect(jsonPath("$.data.totalCount").value(21));
  }

  // 7
  @ParameterizedTest(name = "{displayName} ({0}={1})")
  @DisplayName("[7] page·size가 범위 밖이거나 숫자가 아니면 400 INVALID_INPUT이고 서비스를 부르지 않는다")
  @CsvSource({"page,0", "page,-1", "page,abc", "size,0", "size,101", "size,abc"})
  void 잘못된_page_size는_400이고_서비스를_안_부른다(String name, String value) throws Exception {
    // Given 찜 1개, 토큰 발급은 카운트에 들지 않는다
    insertDistinctWatches(1);
    String authorization = 김철수();
    clock.reset();

    // When
    ResultActions result = getWatchesWithQuery(authorization, name, value);

    // Then 400이고 서비스가 시각을 읽지 않았다 (서비스 진입 전에 막힘)
    result
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.success").value(false))
        .andExpect(jsonPath("$.error.code").value("INVALID_INPUT"));
    assertThat(clock.watchReads()).isZero();
  }

  // 8
  @ParameterizedTest(name = "{displayName} (size={0})")
  @DisplayName("[8] size 경계 1·100은 200이고 응답 size가 그 값이다")
  @ValueSource(ints = {1, 100})
  void size_경계값은_200이다(int size) throws Exception {
    // Given 찜 2개
    insertDistinctWatches(2);

    // When
    ResultActions result = getWatchesWithQuery(김철수(), "size", String.valueOf(size));

    // Then
    result
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.data.size").value(size))
        .andExpect(jsonPath("$.data.items", hasSize(Math.min(size, 2))))
        .andExpect(jsonPath("$.data.totalCount").value(2));
  }

  // 9
  @ParameterizedTest(name = "{displayName} ({0}=)")
  @DisplayName("[9] page=·size=·sort= 빈 값은 기본값(page 1·size 20)으로 본다")
  @ValueSource(strings = {"page", "size", "sort"})
  void 빈_값은_기본값이다(String name) throws Exception {
    // Given 찜 2개
    insertDistinctWatches(2);

    // When
    ResultActions result = getWatchesWithQuery(김철수(), name, "");

    // Then
    result
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.data.page").value(1))
        .andExpect(jsonPath("$.data.size").value(20))
        .andExpect(jsonPath("$.data.items", hasSize(2)));
  }

  // 10
  @ParameterizedTest(name = "{displayName} (sort={0})")
  @DisplayName("[10] sort는 closeAt만 되고 그 밖의 값(대소문자 다름 포함)은 400 INVALID_INPUT이다")
  @ValueSource(strings = {"CLOSEAT", "latest", "price"})
  void closeAt_말고_다른_sort는_400이다(String sort) throws Exception {
    // Given 찜 1개
    insertDistinctWatches(1);

    // When
    ResultActions result = getWatchesWithQuery(김철수(), "sort", sort);

    // Then
    result
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.success").value(false))
        .andExpect(jsonPath("$.error.code").value("INVALID_INPUT"));
  }

  @Test
  @DisplayName("[10] sort=closeAt은 200이다")
  void sort_closeAt은_200이다() throws Exception {
    // Given 찜 1개
    insertDistinctWatches(1);

    // When
    ResultActions result = getWatchesWithQuery(김철수(), "sort", "closeAt");

    // Then
    result.andExpect(status().isOk()).andExpect(jsonPath("$.data.items", hasSize(1)));
  }

  // 11
  @ParameterizedTest(name = "{displayName} (page={0})")
  @DisplayName("[11] 마지막 쪽을 넘긴 page는 200이고 items는 비며 totalCount는 그대로다")
  @ValueSource(strings = {"2", "2147483647"})
  void 마지막_쪽을_넘기면_빈_items이고_totalCount는_그대로다(String page) throws Exception {
    // Given 찜 3개, 기본 size 20이면 1쪽이 마지막
    insertDistinctWatches(3);

    // When
    ResultActions result = getWatchesWithQuery(김철수(), "page", page);

    // Then
    result
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.success").value(true))
        .andExpect(jsonPath("$.data.items", hasSize(0)))
        .andExpect(jsonPath("$.data.page").value(Integer.parseInt(page)))
        .andExpect(jsonPath("$.data.totalCount").value(3));
  }

  // 12
  @Test
  @DisplayName("[12] 모르는 쿼리 파라미터는 무시하고 200이다")
  void 모르는_파라미터는_무시한다() throws Exception {
    // Given 찜 2개
    insertDistinctWatches(2);

    // When
    ResultActions result = getWatchesWithQuery(김철수(), "foo", "bar", "includeClosed", "false");

    // Then
    result
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.data.items", hasSize(2)))
        .andExpect(jsonPath("$.data.page").value(1))
        .andExpect(jsonPath("$.data.size").value(20))
        .andExpect(jsonPath("$.data.totalCount").value(2));
  }

  // 13
  @Test
  @DisplayName("[13] 공고 행 없는 찜이 있어도 page=2를 부르면 WARN 로그를 남기지 않는다 (1쪽에서만 남긴다)")
  void 둘째_쪽에서는_공고_행_없는_찜_WARN을_남기지_않는다(CapturedOutput output) throws Exception {
    // Given 공고 행 없는 찜 1과 정상 찜 2개 (size=1이면 정상 찜이 1·2쪽에 하나씩)
    insertBidWithoutNotice();
    long brokenId = insertBidWatch(COMPANY_A, NO_NOTICE, KIM);
    insertDistinctWatches(2);

    // When 2쪽만 부른다
    ResultActions result = getWatchesWithQuery(김철수(), "page", "2", "size", "1");

    // Then 200이고 그 찜의 WARN 줄이 없다
    result
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.data.page").value(2))
        .andExpect(jsonPath("$.data.size").value(1))
        .andExpect(jsonPath("$.data.items", hasSize(1)));
    assertThat(output.getAll().lines())
        .noneMatch(
            line ->
                line.contains("WARN")
                    && (line.contains(NO_NOTICE) || line.contains(String.valueOf(brokenId))));
  }
}
