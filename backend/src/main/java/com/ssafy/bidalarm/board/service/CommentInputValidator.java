package com.ssafy.bidalarm.board.service;

import com.ssafy.bidalarm.global.exception.BusinessException;
import com.ssafy.bidalarm.global.exception.ErrorCode;
import org.springframework.stereotype.Component;

/** 댓글 본문 검사. FR-BOARD-04.3 */
@Component
public class CommentInputValidator {

  private static final int CONTENT_MAX = 500;

  public void validate(String content) {
    if (content == null || content.strip().isEmpty()) {
      throw new BusinessException(ErrorCode.INVALID_INPUT, "댓글을 입력해 주세요");
    }
    if (content.codePointCount(0, content.length()) > CONTENT_MAX) {
      throw new BusinessException(ErrorCode.INVALID_INPUT, "댓글은 500자까지 쓸 수 있어요");
    }
  }
}
