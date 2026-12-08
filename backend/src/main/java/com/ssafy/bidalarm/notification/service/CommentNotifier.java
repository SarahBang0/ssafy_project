package com.ssafy.bidalarm.notification.service;

import com.ssafy.bidalarm.notification.mapper.CommentNotifyMapper;
import org.springframework.stereotype.Component;

/** 새 댓글 알림 만들기. FR-NOTI-01.5 (정한 것 9·14). */
@Component
public class CommentNotifier {

  private final CommentNotifyMapper mapper;
  private final NotificationWriter writer;

  public CommentNotifier(CommentNotifyMapper mapper, NotificationWriter writer) {
    this.mapper = mapper;
    this.writer = writer;
  }

  public void notifyNewComment(long postId, long commentId, long writerId) {
    writer.saveAll(mapper.findTargets(postId, commentId, writerId));
  }
}
