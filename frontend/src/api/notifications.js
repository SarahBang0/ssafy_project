import http from './http'

// 알림 API (FR-NOTI-02). 모두 로그인이 필요하다.

// data: { items[{ id, type, linkId, title, read, createdAt }], page, size, totalCount }
export function getNotifications({ page, size } = {}) {
  return http.get('/notifications', { params: { page, size } })
}

// data: { unreadCount }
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
