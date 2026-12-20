package com.ssafy.bidalarm.board.mapper;

import com.ssafy.bidalarm.board.dto.CommentInsert;
import com.ssafy.bidalarm.board.dto.CommentRow;
import com.ssafy.bidalarm.board.dto.CommentUpdate;
import com.ssafy.bidalarm.board.dto.MyCommentRow;
import java.time.LocalDateTime;
import java.util.List;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

/** 댓글 조회·저장. FR-BOARD-04.1·04.2·04.3 */
@Mapper
public interface CommentMapper {

  /** 글의 보이는 최상위 댓글 한 쪽. 오래된 것부터, 같은 초면 번호가 작은 것부터. */
  List<CommentRow> findTopLevel(
      @Param("postId") long postId, @Param("limit") int limit, @Param("offset") long offset);

  /** 글의 보이는 최상위 댓글 수 (지운 자리 포함). */
  long countTopLevel(@Param("postId") long postId);

  /** 글의 지우지 않은 댓글과 답글 수. */
  long countAlive(@Param("postId") long postId);

  /** 주어진 댓글들의 답글. 오래된 것부터. */
  List<CommentRow> findReplies(@Param("parentIds") List<Long> parentIds);

  /** 댓글 저장. 만든 번호를 insert.id에 채운다. */
  void insert(CommentInsert insert);

  /** 댓글 하나. 없으면 null. */
  CommentRow findById(@Param("id") long id);

  /** 내용 고치기. 지우지 않은 내 댓글만. 바뀐 행 수를 준다. */
  int update(CommentUpdate update);

  /** FR-BOARD-04.6 댓글 지우기. 지우지 않은 내 댓글만 지운 시각을 적고 본문을 비운다. 바뀐 행 수를 준다. */
  int softDelete(
      @Param("commentId") long commentId,
      @Param("memberId") long memberId,
      @Param("now") LocalDateTime now);

  /** FR-MYPAGE-02.2 내가 쓴 지우지 않은 댓글·답글 한 쪽. 최신순, 같은 초면 번호가 큰 것부터. */
  List<MyCommentRow> findMine(
      @Param("memberId") long memberId, @Param("limit") int limit, @Param("offset") long offset);

  /** FR-MYPAGE-02.2 내가 쓴 지우지 않은 댓글·답글 수. */
  long countMine(@Param("memberId") long memberId);
}
