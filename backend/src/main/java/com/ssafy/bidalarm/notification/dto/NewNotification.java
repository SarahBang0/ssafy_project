package com.ssafy.bidalarm.notification.dto;

/** 저장할 알림 한 건. 종류는 문자열(DB CHECK가 막는다). FR-NOTI-01.1 */
public record NewNotification(long memberId, String type, String targetKey, String linkId) {}
