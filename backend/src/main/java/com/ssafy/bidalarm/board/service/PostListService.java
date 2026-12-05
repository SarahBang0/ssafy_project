package com.ssafy.bidalarm.board.service;

import com.ssafy.bidalarm.bid.service.BlankText;
import com.ssafy.bidalarm.board.dto.PostAuthor;
import com.ssafy.bidalarm.board.dto.PostListItem;
import com.ssafy.bidalarm.board.dto.PostListRequest;
import com.ssafy.bidalarm.board.dto.PostListResponse;
import com.ssafy.bidalarm.board.mapper.PostMapper;
import com.ssafy.bidalarm.global.exception.BusinessException;
import com.ssafy.bidalarm.global.exception.ErrorCode;
import java.util.ArrayList;
import java.util.List;
import org.springframework.stereotype.Service;

/** 값 검사 후 글 목록 한 쪽. FR-BOARD-02.1·02.2 */
@Service
public class PostListService {

  private static final int DEFAULT_PAGE = 1;
  private static final int DEFAULT_SIZE = 20;
  private static final int MAX_SIZE = 100;
  private static final int MAX_KEYWORD_LENGTH = 100;

  private final PostMapper postMapper;

  public PostListService(PostMapper postMapper) {
    this.postMapper = postMapper;
  }

  public PostListResponse list(PostListRequest request) {
    int page = request.page() == null ? DEFAULT_PAGE : request.page();
    int size = request.size() == null ? DEFAULT_SIZE : request.size();
    if (page < 1 || size < 1 || size > MAX_SIZE) {
      throw new BusinessException(ErrorCode.INVALID_INPUT);
    }
    String category = request.category();
    if (category != null && category.isEmpty()) {
      category = null;
    }
    if (category != null && !PostCategories.ALL.contains(category)) {
      throw new BusinessException(ErrorCode.INVALID_INPUT);
    }
    List<String> keywords = toKeywords(request.keyword());
    long offset = (long) (page - 1) * size;
    List<PostListItem> items =
        postMapper.findPage(category, keywords, size, offset).stream()
            .map(
                r ->
                    new PostListItem(
                        r.id(),
                        r.category(),
                        r.title(),
                        PostAuthor.of(r.memberStatus(), r.companyId(), r.companyName()),
                        r.createdAt(),
                        r.commentCount()))
            .toList();
    return new PostListResponse(items, page, size, postMapper.count(category, keywords));
  }

  private static List<String> toKeywords(String keyword) {
    String trimmed = BlankText.trim(keyword);
    List<String> words = new ArrayList<>();
    if (trimmed == null) {
      return words;
    }
    if (trimmed.length() > MAX_KEYWORD_LENGTH) {
      throw new BusinessException(ErrorCode.INVALID_INPUT);
    }
    StringBuilder word = new StringBuilder();
    for (char c : trimmed.toCharArray()) {
      if (BlankText.isBlank(c)) {
        if (word.length() > 0) {
          words.add(escapeLike(word.toString()));
          word.setLength(0);
        }
      } else {
        word.append(c);
      }
    }
    if (word.length() > 0) {
      words.add(escapeLike(word.toString()));
    }
    return words;
  }

  private static String escapeLike(String s) {
    return s.replace("!", "!!").replace("%", "!%").replace("_", "!_");
  }
}
