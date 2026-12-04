package com.ssafy.bidalarm.board.service;

import com.ssafy.bidalarm.board.dto.PostCreateRequest;
import com.ssafy.bidalarm.global.exception.BusinessException;
import com.ssafy.bidalarm.global.exception.ErrorCode;
import org.springframework.stereotype.Component;

/** 글 쓰기 입력 검사. 카테고리 → 제목 → 본문 순서로 첫 문구만 준다. FR-BOARD-01.2 */
@Component
public class PostInputValidator {

  private static final int TITLE_MAX = 100;
  private static final int CONTENT_MAX = 2000;

  /** 통과하면 저장할 제목(앞뒤 공백 뺀 값)을 돌려준다. */
  public String validate(PostCreateRequest request) {
    if (request.category() == null || !PostCategories.ALL.contains(request.category())) {
      throw invalid("카테고리를 골라 주세요");
    }
    String title = request.title() == null ? "" : request.title().strip();
    int titleLength = title.codePointCount(0, title.length());
    if (titleLength < 1 || titleLength > TITLE_MAX) {
      throw invalid("제목은 1~100자로 입력해 주세요");
    }
    if (title.indexOf('\n') >= 0 || title.indexOf('\r') >= 0) {
      throw invalid("제목은 한 줄로 입력해 주세요");
    }
    String content = request.content();
    if (content == null || content.strip().isEmpty()) {
      throw invalid("내용을 입력해 주세요");
    }
    if (content.codePointCount(0, content.length()) > CONTENT_MAX) {
      throw invalid("내용은 2,000자까지 쓸 수 있어요");
    }
    return title;
  }

  private BusinessException invalid(String message) {
    return new BusinessException(ErrorCode.INVALID_INPUT, message);
  }
}
