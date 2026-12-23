package com.ssafy.bidalarm.board.mapper;

import com.ssafy.bidalarm.board.dto.PostInsert;
import com.ssafy.bidalarm.board.dto.PostListRow;
import com.ssafy.bidalarm.board.dto.PostRow;
import com.ssafy.bidalarm.board.dto.PostUpdate;
import java.util.List;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

/**
 * 글 조회. FR-BOARD-01.1, 목록 FR-BOARD-02.1·02.2 (bidNo·category가 null이면 전체, FR-BID-04.1 bidNo는 공고 관련
 * 글, keywords가 비면 검색어 조건 없음, FR-MYPAGE-02.1 memberId가 있으면 그 회원의 글만, FR-BOARD-02.11 oldestFirst가
 * true면 오래된순, 아니면 최신순)
 */
@Mapper
public interface PostMapper {

  PostRow findById(@Param("postId") long postId);

  List<PostListRow> findPage(
      @Param("bidNo") String bidNo,
      @Param("memberId") Long memberId,
      @Param("category") String category,
      @Param("keywords") List<String> keywords,
      @Param("oldestFirst") boolean oldestFirst,
      @Param("limit") int limit,
      @Param("offset") long offset);

  long count(
      @Param("bidNo") String bidNo,
      @Param("memberId") Long memberId,
      @Param("category") String category,
      @Param("keywords") List<String> keywords);

  /** FR-BOARD-01.2 글 저장. 만든 번호는 post.id에 채운다. */
  int insert(PostInsert post);

  /** FR-BOARD-01.3 글 고치기. 글쓴이 번호가 맞는 글만 바꾸고 바뀐 행 수를 돌려준다. */
  int update(PostUpdate post);

  /** FR-BOARD-01.4 글 지우기. 글쓴이 번호가 맞는 글만 지우고 지운 행 수를 돌려준다. */
  int delete(@Param("postId") long postId, @Param("memberId") long memberId);
}
