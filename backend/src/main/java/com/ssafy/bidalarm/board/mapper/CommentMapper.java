package com.ssafy.bidalarm.board.mapper;

import com.ssafy.bidalarm.board.dto.CommentRow;
import java.util.List;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

/** 댓글 조회. FR-BOARD-04.1·04.2 */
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
}
