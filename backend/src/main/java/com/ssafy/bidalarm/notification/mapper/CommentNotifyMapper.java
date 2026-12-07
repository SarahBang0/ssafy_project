package com.ssafy.bidalarm.notification.mapper;

import com.ssafy.bidalarm.notification.dto.NewNotification;
import java.util.List;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

/** 새 댓글 알림 대상 조회. FR-NOTI-01.5 */
@Mapper
public interface CommentNotifyMapper {

  /** 글쓴이(답글이면 부모 댓글 쓴 사람도)가 ACTIVE이고 댓글 쓴 사람이 아니면 알림 후보. */
  List<NewNotification> findTargets(
      @Param("postId") long postId,
      @Param("commentId") long commentId,
      @Param("writerId") long writerId);
}
