package com.ssafy.bidalarm.board.mapper;

import com.ssafy.bidalarm.board.dto.CommentRow;
import java.util.List;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

/** 댓글 조회. FR-BOARD-04.1 */
@Mapper
public interface CommentMapper {

  /** 글의 최상위 댓글. 오래된 것부터. */
  List<CommentRow> findTopLevel(@Param("postId") long postId);

  /** 주어진 댓글들의 답글. 오래된 것부터. */
  List<CommentRow> findReplies(@Param("parentIds") List<Long> parentIds);
}
