package com.ssafy.bidalarm.bid.controller;

import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.verify;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.ssafy.bidalarm.bid.dto.ChangedBidsResponse;
import com.ssafy.bidalarm.bid.service.BidChangedService;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

/** FR-BID-05.4 GET /api/bids/changed 로그인 없이 열림, 공고 상세로 가지 않음 (보안·주소). */
@SpringBootTest
@AutoConfigureMockMvc
class BidChangedSecurityTest {

  @Autowired MockMvc mockMvc;

  @MockitoBean BidChangedService changedService;

  // 케이스 7
  @Test
  void 토큰_없이_부르면_200이고_변경됨_서비스가_불린다() throws Exception {
    given(changedService.find("A")).willReturn(new ChangedBidsResponse(List.of()));

    mockMvc.perform(get("/api/bids/changed").param("bidNos", "A")).andExpect(status().isOk());

    verify(changedService).find("A");
  }
}
