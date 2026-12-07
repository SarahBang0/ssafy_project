package com.ssafy.bidalarm.notification.mapper;

import com.ssafy.bidalarm.notification.dto.NewNotification;
import java.util.List;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

/** 새 댓글 알림 대상 조회. FR-NOTI-01.5 */
@Mapper
public interface CommentNotifyMapper {

  /** 글쓴이가 ACTIVE이고 댓글 쓴 사람이 아니면 글쓴이 한 명이 알림 대상 (답글이어도 부모 댓글 쓴 사람은 받지 않음, FR-NOTI-01.5 수용 기준 2). */
  List<NewNotification> findTargets(
      @Param("postId") long postId,
      @Param("commentId") long commentId,
      @Param("writerId") long writerId);
}
