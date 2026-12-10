import http from './http'

// 알림 API (FR-NOTI-02). 모두 로그인이 필요하다.

// data: { items[{ id, type, linkId, title, read, createdAt }], page, size, totalCount }
// group(FR-NOTI-02.7 · 02.6): 'BID'(공고 알림) · 'COMMUNITY'(댓글 알림). 없으면 전체이고 요청에 넣지 않는다. totalCount는 거른 결과 기준이다.
export function getNotifications({ page, size, group } = {}) {
  const params = { page, size }
  if (group) params.group = group
  return http.get('/notifications', { params })
}

// data: { unreadCount, commentUnreadCount } (commentUnreadCount는 안 읽은 COMMENT_NEW 수, FR-BID-01.22)
export function getUnreadCount() {
  return http.get('/notifications/unread-count')
}

export function markNotificationRead(id) {
  return http.patch(`/notifications/${id}/read`)
}

// data: { updatedCount }
export function markAllNotificationsRead() {
  return http.patch('/notifications/read-all')
}

// data: { items[{ type, enabled }] } (알림 종류별 켜짐 여부, FR-NOTI-04.5)
export function getNotificationSettings() {
  return http.get('/notifications/settings')
}

// data: { type, enabled } (FR-NOTI-04.4 서버, 화면은 FR-NOTI-04.6)
export function updateNotificationSetting(type, enabled) {
  return http.put(`/notifications/settings/${type}`, { enabled })
}
