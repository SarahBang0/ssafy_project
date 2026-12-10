package com.ssafy.bidalarm.notification.controller;

import com.ssafy.bidalarm.global.auth.AuthMember;
import com.ssafy.bidalarm.global.response.ApiResponse;
import com.ssafy.bidalarm.notification.dto.NotificationListResponse;
import com.ssafy.bidalarm.notification.dto.NotificationSettingItem;
import com.ssafy.bidalarm.notification.dto.NotificationSettingsResponse;
import com.ssafy.bidalarm.notification.dto.ReadAllResponse;
import com.ssafy.bidalarm.notification.dto.UnreadCountResponse;
import com.ssafy.bidalarm.notification.service.NotificationQueryService;
import com.ssafy.bidalarm.notification.service.NotificationReadService;
import com.ssafy.bidalarm.notification.service.NotificationSettingService;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** 알림함 API. FR-NOTI-02.1 목록 */
@RestController
@RequestMapping("/api/notifications")
public class NotificationController {

  private final NotificationQueryService queryService;

  private final NotificationReadService readService;

  private final NotificationSettingService settingService;

  public NotificationController(
      NotificationQueryService queryService,
      NotificationReadService readService,
      NotificationSettingService settingService) {
    this.queryService = queryService;
    this.readService = readService;
    this.settingService = settingService;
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

  /** FR-NOTI-04.3 내 알림 설정 보기 */
  @GetMapping("/settings")
  public ApiResponse<NotificationSettingsResponse> settings(
      @AuthenticationPrincipal AuthMember member) {
    return ApiResponse.ok(settingService.settings(member));
  }

  /** FR-NOTI-04.4 알림 종류 켜기·끄기. 본문 검증 순서(탈퇴 401 먼저) 때문에 원문 그대로 서비스에 넘긴다. */
  @PutMapping("/settings/{type}")
  public ApiResponse<NotificationSettingItem> updateSetting(
      @PathVariable String type,
      @RequestBody(required = false) String body,
      @AuthenticationPrincipal AuthMember member) {
    return ApiResponse.ok(settingService.update(member, type, body));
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
