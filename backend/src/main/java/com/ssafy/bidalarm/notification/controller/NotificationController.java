package com.ssafy.bidalarm.notification.controller;

import com.ssafy.bidalarm.global.auth.AuthMember;
import com.ssafy.bidalarm.global.response.ApiResponse;
import com.ssafy.bidalarm.notification.dto.NotificationListResponse;
import com.ssafy.bidalarm.notification.dto.ReadAllResponse;
import com.ssafy.bidalarm.notification.dto.UnreadCountResponse;
import com.ssafy.bidalarm.notification.service.NotificationQueryService;
import com.ssafy.bidalarm.notification.service.NotificationReadService;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** 알림함 API. FR-NOTI-02.1 목록 */
@RestController
@RequestMapping("/api/notifications")
public class NotificationController {

  private final NotificationQueryService queryService;

  private final NotificationReadService readService;

  public NotificationController(
      NotificationQueryService queryService, NotificationReadService readService) {
    this.queryService = queryService;
    this.readService = readService;
  }

  @GetMapping
  public ApiResponse<NotificationListResponse> list(
      @RequestParam(required = false) Integer page,
      @RequestParam(required = false) Integer size,
      @RequestParam(required = false) String group,
      @AuthenticationPrincipal AuthMember member) {
    return ApiResponse.ok(queryService.list(member, page, size, group));
  }

  @GetMapping("/unread-count")
  public ApiResponse<UnreadCountResponse> unreadCount(@AuthenticationPrincipal AuthMember member) {
    return ApiResponse.ok(queryService.unreadCount(member));
  }

  @PatchMapping("/{id}/read")
  public ApiResponse<Void> read(@PathVariable long id, @AuthenticationPrincipal AuthMember member) {
    readService.markRead(member, id);
    return ApiResponse.ok(null);
  }

  @PatchMapping("/read-all")
  public ApiResponse<ReadAllResponse> readAll(@AuthenticationPrincipal AuthMember member) {
    return ApiResponse.ok(readService.markAllRead(member));
  }
}
