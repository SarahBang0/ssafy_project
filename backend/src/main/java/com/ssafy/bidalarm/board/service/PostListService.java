package com.ssafy.bidalarm.board.service;

import com.ssafy.bidalarm.bid.service.BlankText;
import com.ssafy.bidalarm.board.dto.PostAuthor;
import com.ssafy.bidalarm.board.dto.PostListBid;
import com.ssafy.bidalarm.board.dto.PostListItem;
import com.ssafy.bidalarm.board.dto.PostListRequest;
import com.ssafy.bidalarm.board.dto.PostListResponse;
import com.ssafy.bidalarm.board.mapper.PostMapper;
import com.ssafy.bidalarm.global.exception.BusinessException;
import com.ssafy.bidalarm.global.exception.ErrorCode;
import java.util.ArrayList;
import java.util.List;
import org.springframework.stereotype.Service;

/** 값 검사 후 글 목록 한 쪽. FR-BOARD-02.1·02.2, 정렬 FR-BOARD-02.11 */
@Service
public class PostListService {

  private static final int DEFAULT_PAGE = 1;
  private static final int DEFAULT_SIZE = 20;
  private static final int MAX_SIZE = 100;
  private static final int MAX_KEYWORD_LENGTH = 100;
  private static final String SORT_OLDEST = "oldest";

  private final PostMapper postMapper;

  public PostListService(PostMapper postMapper) {
    this.postMapper = postMapper;
  }

  public PostListResponse list(PostListRequest request) {
    int[] pageAndSize = checkPageAndSize(request.page(), request.size());
    int page = pageAndSize[0];
    int size = pageAndSize[1];
    String category = request.category();
    if (category != null && category.isEmpty()) {
      category = null;
    }
    if (category != null && !PostCategories.ALL.contains(category)) {
      throw new BusinessException(ErrorCode.INVALID_INPUT);
    }
    List<String> keywords = toKeywords(request.keyword());
    // 모르는 정렬 값은 400이 아니라 최신순이다 (BOARD-02 정한 것 4번)
    boolean oldestFirst = SORT_OLDEST.equals(request.sort());
    return toResponse(null, null, category, keywords, oldestFirst, page, size);
  }

  private PostListResponse toResponse(
      String bidNo,
      Long memberId,
      String category,
      List<String> keywords,
      boolean oldestFirst,
      int page,
      int size) {
    long offset = (long) (page - 1) * size;
    List<PostListItem> items =
        postMapper.findPage(bidNo, memberId, category, keywords, oldestFirst, size, offset).stream()
            .map(
                r ->
                    new PostListItem(
                        r.id(),
                        r.category(),
                        r.title(),
                        PostAuthor.of(r.memberStatus(), r.companyId(), r.companyName()),
                        r.bidNoticeNo() == null
                            ? null
                            : new PostListBid(r.bidNoticeNo(), r.bidTitle(), r.bidStatus()),
                        r.createdAt(),
                        r.commentCount()))
            .toList();
    return new PostListResponse(
        items, page, size, postMapper.count(bidNo, memberId, category, keywords));
  }

  /** page·size 기본값과 검사. 글 목록과 공고별 관련 글(FR-BID-04.1)이 같이 쓴다. {page, size}를 돌려준다. */
  public static int[] checkPageAndSize(Integer pageParam, Integer sizeParam) {
    int page = pageParam == null ? DEFAULT_PAGE : pageParam;
    int size = sizeParam == null ? DEFAULT_SIZE : sizeParam;
    if (page < 1 || size < 1 || size > MAX_SIZE) {
      throw new BusinessException(ErrorCode.INVALID_INPUT);
    }
    return new int[] {page, size};
  }

  /** 공고에 붙은 글 한 쪽. 공고 존재 확인은 부르는 쪽이 한다. FR-BID-04.1 */
  public PostListResponse listByBid(String bidNo, int page, int size) {
    return toResponse(bidNo, null, null, List.of(), false, page, size);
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

  /** 회원 한 명이 쓴 글 한 쪽. 값 검사·탈퇴 확인은 부르는 쪽이 한다. FR-MYPAGE-02.1 */
  public PostListResponse listByMember(long memberId, int page, int size) {
    return toResponse(null, memberId, null, List.of(), false, page, size);
  }
}
