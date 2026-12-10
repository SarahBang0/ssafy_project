package com.ssafy.bidalarm.ai.mapper;

import com.ssafy.bidalarm.ai.dto.AiQuestionInsert;
import com.ssafy.bidalarm.ai.dto.AiQuestionRow;
import com.ssafy.bidalarm.ai.dto.AiQuestionTask;
import com.ssafy.bidalarm.ai.dto.AiTargetSnapshot;
import java.time.LocalDateTime;
import java.util.List;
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

  /** FR-AI-01.8: PENDING을 created_at, id 오름차순으로 limit개. */
  List<AiQuestionTask> findPending(@Param("limit") int limit);

  /** FR-AI-01.8: PENDING → RUNNING. 바뀐 행 수(1 또는 0). */
  int claim(@Param("id") long id, @Param("startedAt") LocalDateTime startedAt);

  /** FR-AI-01.8: 대상의 기준 시각·취소 여부. 대상이 없으면 비어 있다. */
  Optional<AiTargetSnapshot> findTargetSnapshot(
      @Param("targetType") String targetType, @Param("targetNo") String targetNo);

  /** FR-AI-01.8: RUNNING → DONE. */
  void markDone(
      @Param("id") long id,
      @Param("answerJson") String answerJson,
      @Param("collectedAt") LocalDateTime collectedAt,
      @Param("canceled") Boolean canceled,
      @Param("finishedAt") LocalDateTime finishedAt);

  /** FR-AI-01.8: RUNNING → FAILED. */
  void markFailed(
      @Param("id") long id,
      @Param("errorCode") String errorCode,
      @Param("finishedAt") LocalDateTime finishedAt);

  /** FR-AI-01.12: startedAt 이전에 만든 PENDING·RUNNING → FAILED SERVER_RESTARTED. 바뀐 행 수. */
  int failStaleOnStartup(
      @Param("startedAt") LocalDateTime startedAt, @Param("finishedAt") LocalDateTime finishedAt);

  /** FR-AI-01.20: cutoff 이하로 만든 PENDING·RUNNING → FAILED AI_TIMEOUT. 바뀐 행 수. */
  int failStaleCreatedAtOrBefore(
      @Param("cutoff") LocalDateTime cutoff, @Param("finishedAt") LocalDateTime finishedAt);

  /** FR-AI-01.10: cutoff 이하로 만든 질문을 상태와 상관없이 지운다. 지운 행 수. */
  int deleteCreatedAtOrBefore(@Param("cutoff") LocalDateTime cutoff);

  /** FR-AI-01.9: 탈퇴하지 않은 회원이면 번호, 아니면 비어 있다. */
  Optional<Long> findActiveMemberId(@Param("memberId") long memberId);

  /** FR-AI-01.9: 번호로 한 행. 없으면 비어 있다. */
  Optional<AiQuestionRow> findById(@Param("id") long id);
}
