package com.ssafy.bidalarm.board.mapper;

import com.ssafy.bidalarm.board.dto.PostRow;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

/** 글 조회. FR-BOARD-01.1 */
@Mapper
public interface PostMapper {

  PostRow findById(@Param("postId") long postId);
}
