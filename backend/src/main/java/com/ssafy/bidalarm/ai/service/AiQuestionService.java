package com.ssafy.bidalarm.ai.service;

import com.ssafy.bidalarm.ai.dto.AiQuestionCreated;
import com.ssafy.bidalarm.ai.dto.AiQuestionRequest;
import com.ssafy.bidalarm.global.auth.AuthMember;
import org.springframework.stereotype.Service;

/** 질문 접수. FR-AI-01.7 */
@Service
public class AiQuestionService {

  public AiQuestionCreated create(AuthMember member, AiQuestionRequest request) {
    throw new UnsupportedOperationException();
  }
}
