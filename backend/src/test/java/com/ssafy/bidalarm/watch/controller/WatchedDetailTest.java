package com.ssafy.bidalarm.watch.controller;

import static org.hamcrest.Matchers.hasKey;
import static org.hamcrest.Matchers.nullValue;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.ssafy.bidalarm.watch.mapper.WatchMapper;
import java.net.URI;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

/**
 * FR-WATCH-01.4 공고 상세 {@code GET /api/bids/{bidNo}}의 {@code watched}·{@code memo}. 공고는 {@link
 * WatchApiTestBase#MAIN}(차수 000·001)을 쓴다. 찜 조회는 매퍼 메서드 이름에 기대지 않고 {@code WatchMapper} 전체 호출 여부로만
 * 센다.
 */
class WatchedDetailTest extends WatchApiTestBase {

  private static final String MEMO = "제안서 12/2";

  @MockitoSpyBean WatchMapper watchMapper;

  /** 공고 상세 GET. 경로는 이미 URL 인코딩된 문자열이다. authorization이 null이면 헤더 없음. */
  private ResultActions getDetail(String authorization, String encodedPath) throws Exception {
    MockHttpServletRequestBuilder request = get(URI.create("/api/bids/" + encodedPath));
    if (authorization != null) {
      request.header("Authorization", authorization);
    }
    return mockMvc.perform(request);
  }

  @Test
  @DisplayName("[1] 우리 회사가 메모와 함께 찜한 공고의 상세는 watched true, memo는 저장된 값")
  void 메모와_함께_찜한_공고는_watched가_true이고_메모가_나온다() throws Exception {
    insertBidWatch(COMPANY_A, MAIN, KIM, "NOTICE", null, MEMO);

    getDetail(김철수(), MAIN)
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.data.watched").value(true))
        .andExpect(jsonPath("$.data.memo").value(MEMO));
  }

  @Test
  @DisplayName("[2] 메모 없이 찜한 공고의 상세는 watched true, memo는 null")
  void 메모_없이_찜한_공고는_watched가_true이고_메모는_null이다() throws Exception {
    insertBidWatch(COMPANY_A, MAIN, KIM);

    getDetail(김철수(), MAIN)
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.data.watched").value(true))
        .andExpect(jsonPath("$.data.memo").value(nullValue()));
  }

  @Test
  @DisplayName("[3] 찜하지 않은 공고의 상세는 watched false, memo null (memo 키는 있다)")
  void 찜하지_않은_공고는_watched가_false이고_메모는_null이다() throws Exception {
    getDetail(김철수(), MAIN)
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.data.watched").value(false))
        .andExpect(jsonPath("$.data").value(hasKey("memo")))
        .andExpect(jsonPath("$.data.memo").value(nullValue()));
  }

  @Test
  @DisplayName("[3] 다른 회사(9002)만 찜한 공고의 상세는 watched false, memo null (그 회사 메모가 새지 않는다)")
  void 다른_회사만_찜한_공고는_watched가_false이고_메모는_null이다() throws Exception {
    insertBidWatch(COMPANY_B, MAIN, PARK, "NOTICE", null, "박민수 회사 메모");

    getDetail(김철수(), MAIN)
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.data.watched").value(false))
        .andExpect(jsonPath("$.data").value(hasKey("memo")))
        .andExpect(jsonPath("$.data.memo").value(nullValue()));
  }

  @Test
  @DisplayName("[3] 비로그인으로 부른 찜한 공고의 상세는 watched false, memo null (memo 키는 있다)")
  void 비로그인이면_찜한_공고도_watched가_false이고_메모는_null이다() throws Exception {
    insertBidWatch(COMPANY_A, MAIN, KIM, "NOTICE", null, MEMO);

    getDetail(null, MAIN)
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.data.watched").value(false))
        .andExpect(jsonPath("$.data").value(hasKey("memo")))
        .andExpect(jsonPath("$.data.memo").value(nullValue()));
  }

  @Test
  @DisplayName("[4] 소문자·앞뒤 공백 경로로 찜한 공고를 불러도 watched true, 메모 그대로")
  void 소문자_공백_경로로_불러도_찜이_맞게_나온다() throws Exception {
    insertBidWatch(COMPANY_A, MAIN, KIM, "NOTICE", null, MEMO);

    getDetail(김철수(), "%20" + MAIN.toLowerCase() + "%20")
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.data.bidNoticeNo").value(MAIN))
        .andExpect(jsonPath("$.data.watched").value(true))
        .andExpect(jsonPath("$.data.memo").value(MEMO));
  }

  @Test
  @DisplayName("[5] 포기한 찜의 공고 상세도 watched true, 메모 그대로")
  void 포기한_찜도_watched가_true이고_메모가_그대로다() throws Exception {
    insertBidWatch(COMPANY_A, MAIN, KIM, "NOTICE", "2026-12-01 10:00:00", MEMO);

    getDetail(김철수(), MAIN)
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.data.watched").value(true))
        .andExpect(jsonPath("$.data.memo").value(MEMO));
  }

  @ParameterizedTest(name = "[6] 로그인해도 {0} 번호는 {1} {2}이고 찜 매퍼를 부르지 않는다")
  @CsvSource({
    "공백뿐인, %20%20%20, 400, INVALID_INPUT",
    "없는, R26BK99999999, 404, BID_NOT_FOUND",
  })
  void 오류_응답이면_찜_매퍼를_부르지_않는다(String situation, String encodedPath, int status, String code)
      throws Exception {
    insertBidWatch(COMPANY_A, MAIN, KIM, "NOTICE", null, MEMO);

    getDetail(김철수(), encodedPath)
        .andExpect(status().is(status))
        .andExpect(jsonPath("$.success").value(false))
        .andExpect(jsonPath("$.error.code").value(code));

    verifyNoInteractions(watchMapper);
  }

  @Test
  @DisplayName("[7] 잘못된 토큰이면 공고 상세는 401 UNAUTHORIZED (기존 동작 그대로)")
  void 잘못된_토큰이면_상세는_401이다() throws Exception {
    getDetail("Bearer not-a-token", MAIN)
        .andExpect(status().isUnauthorized())
        .andExpect(jsonPath("$.error.code").value("UNAUTHORIZED"));
  }
}
