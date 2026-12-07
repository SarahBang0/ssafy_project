package com.ssafy.bidalarm.ai.controller;

import com.ssafy.bidalarm.ai.dto.AiQuestionCreated;
import com.ssafy.bidalarm.ai.dto.AiQuestionRequest;
import com.ssafy.bidalarm.ai.service.AiQuestionService;
import com.ssafy.bidalarm.global.auth.AuthMember;
import com.ssafy.bidalarm.global.response.ApiResponse;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/** AI 질문 API. FR-AI-01.7 접수 (Swagger 설명은 Green에서) */
@RestController
@RequestMapping("/api/ai/questions")
public class AiQuestionController {

  private final AiQuestionService aiQuestionService;

  public AiQuestionController(AiQuestionService aiQuestionService) {
    this.aiQuestionService = aiQuestionService;
  }

  @PostMapping
  @ResponseStatus(HttpStatus.ACCEPTED)
  public ApiResponse<AiQuestionCreated> create(
      @RequestBody AiQuestionRequest request, @AuthenticationPrincipal AuthMember member) {
    return ApiResponse.ok(aiQuestionService.create(member, request));
  }
}
