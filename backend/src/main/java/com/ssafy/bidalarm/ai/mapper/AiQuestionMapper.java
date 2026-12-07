package com.ssafy.bidalarm.ai.mapper;

import com.ssafy.bidalarm.ai.dto.AiQuestionInsert;
import java.util.Optional;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

/** ai_question 매퍼. FR-AI-01.7 */
@Mapper
public interface AiQuestionMapper {

  Optional<Long> lockActiveMember(@Param("memberId") long memberId);

  boolean existsBid(@Param("no") String no);

  boolean existsPreSpec(@Param("no") String no);

  Optional<Long> findInProgressId(@Param("memberId") long memberId);

  void insert(AiQuestionInsert insert);
}
