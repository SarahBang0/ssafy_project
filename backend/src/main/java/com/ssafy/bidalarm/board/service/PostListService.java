package com.ssafy.bidalarm.board.service;

import com.ssafy.bidalarm.board.dto.PostAuthor;
import com.ssafy.bidalarm.board.dto.PostListItem;
import com.ssafy.bidalarm.board.dto.PostListRequest;
import com.ssafy.bidalarm.board.dto.PostListResponse;
import com.ssafy.bidalarm.board.mapper.PostMapper;
import com.ssafy.bidalarm.global.exception.BusinessException;
import com.ssafy.bidalarm.global.exception.ErrorCode;
import java.util.List;
import java.util.Set;
import org.springframework.stereotype.Service;

/** 값 검사 후 글 목록 한 쪽. FR-BOARD-02.1 */
@Service
public class PostListService {

  private static final int DEFAULT_PAGE = 1;
  private static final int DEFAULT_SIZE = 20;
  private static final int MAX_SIZE = 100;
  private static final Set<String> CATEGORIES = Set.of("FREE", "QUESTION", "BID_TALK");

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
    if (category != null && !CATEGORIES.contains(category)) {
      throw new BusinessException(ErrorCode.INVALID_INPUT);
    }
    long offset = (long) (page - 1) * size;
    List<PostListItem> items =
        postMapper.findPage(category, size, offset).stream()
            .map(
                r ->
                    new PostListItem(
                        r.id(),
                        r.category(),
                        r.title(),
                        PostAuthor.of(r.memberStatus(), r.companyId(), r.companyName()),
                        r.createdAt()))
            .toList();
    return new PostListResponse(items, page, size, postMapper.count(category));
  }
}
