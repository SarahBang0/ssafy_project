package com.ssafy.bidalarm.prespec.controller;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.BDDMockito.given;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.ssafy.bidalarm.ai.dto.AiQuestionCreated;
import com.ssafy.bidalarm.global.auth.AccessTokenProvider;
import com.ssafy.bidalarm.prespec.dto.PreSpecChecklistCreateResult;
import com.ssafy.bidalarm.prespec.dto.PreSpecChecklistResponse;
import com.ssafy.bidalarm.prespec.service.PreSpecChecklistService;
import java.time.LocalDateTime;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

/** FR-PRESPEC-02.4 POST /api/pre-specs/{preSpecNo}/checklist 응답 모양과 연결 (가짜 서비스). */
@SpringBootTest
@AutoConfigureMockMvc
class PreSpecChecklistCreateControllerTest {

  private static final String NO = "R26BD00310745";

  @Autowired MockMvc mockMvc;
  @Autowired AccessTokenProvider accessTokenProvider;
  @MockitoBean PreSpecChecklistService service;

  private String bearer() {
    return "Bearer " + accessTokenProvider.issue(1, 10, "OWNER").token();
  }

  // 케이스 9 (회귀 보호)
  @Test
  void Access_없이_만들면_401이다() throws Exception {
    mockMvc
        .perform(post("/api/pre-specs/" + NO + "/checklist"))
        .andExpect(status().isUnauthorized())
        .andExpect(jsonPath("$.error.code").value("UNAUTHORIZED"));
  }

  // 케이스 10
  @Test
  void 서비스가_접수를_돌려주면_202와_questionId_status를_준다() throws Exception {
    given(service.create(any(), eq(NO)))
        .willReturn(new PreSpecChecklistCreateResult(new AiQuestionCreated(12, "PENDING"), null));

    mockMvc
        .perform(post("/api/pre-specs/" + NO + "/checklist").header("Authorization", bearer()))
        .andExpect(status().isAccepted())
        .andExpect(jsonPath("$.success").value(true))
        .andExpect(jsonPath("$.data.questionId").value(12))
        .andExpect(jsonPath("$.data.status").value("PENDING"));
  }

  // 케이스 10
  @Test
  void 서비스가_저장본을_돌려주면_200과_preSpecNo_checklist를_준다() throws Exception {
    PreSpecChecklistResponse saved =
        new PreSpecChecklistResponse(
            NO,
            new PreSpecChecklistResponse.Checklist(
                List.of(new PreSpecChecklistResponse.Section("제출 서류", List.of("사업자등록증"))),
                List.of(),
                null,
                LocalDateTime.of(2026, 12, 7, 10, 0, 0)));
    given(service.create(any(), eq(NO))).willReturn(new PreSpecChecklistCreateResult(null, saved));

    mockMvc
        .perform(post("/api/pre-specs/" + NO + "/checklist").header("Authorization", bearer()))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.success").value(true))
        .andExpect(jsonPath("$.data.preSpecNo").value(NO))
        .andExpect(jsonPath("$.data.checklist.sections[0].name").value("제출 서류"))
        .andExpect(jsonPath("$.data.checklist.madeAt").value("2026-12-07T10:00:00+09:00"));
  }
}
