package com.ssafy.bidalarm.watch.controller;

import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.ssafy.bidalarm.global.exception.BusinessException;
import com.ssafy.bidalarm.global.exception.ErrorCode;
import com.ssafy.bidalarm.prespec.service.PreSpecDetailService;
import com.ssafy.bidalarm.watch.mapper.WatchMapper;
import java.net.URI;
import org.junit.jupiter.api.Test;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;

/** FR-PRESPEC-01.6 케이스 8: 서비스가 404·400이면 찜 매퍼를 부르지 않는다. */
class WatchedPreSpecDetailErrorTest extends WatchApiTestBase {

  @MockitoBean PreSpecDetailService preSpecDetailService;
  @MockitoSpyBean WatchMapper watchMapper;

  @Test
  void 서비스가_404면_404이고_찜_매퍼를_부르지_않는다() throws Exception {
    given(preSpecDetailService.getDetail(anyString()))
        .willThrow(new BusinessException(ErrorCode.PRE_SPEC_NOT_FOUND));

    mockMvc
        .perform(get(URI.create("/api/pre-specs/R26BD99999999")).header("Authorization", 김철수()))
        .andExpect(status().isNotFound())
        .andExpect(jsonPath("$.error.code").value("PRE_SPEC_NOT_FOUND"));

    verifyNoInteractions(watchMapper);
  }

  @Test
  void 서비스가_400이면_400이고_찜_매퍼를_부르지_않는다() throws Exception {
    given(preSpecDetailService.getDetail(anyString()))
        .willThrow(new BusinessException(ErrorCode.INVALID_INPUT));

    mockMvc
        .perform(get(URI.create("/api/pre-specs/%20%20")).header("Authorization", 김철수()))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.error.code").value("INVALID_INPUT"));

    verifyNoInteractions(watchMapper);
  }
}
