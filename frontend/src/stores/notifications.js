import { ref } from 'vue'
import { defineStore } from 'pinia'

import { getUnreadCount, markAllNotificationsRead, markNotificationRead } from '@/api/notifications'

// 안 읽은 알림 수 (FR-NOTI-02). 헤더의 종 배지와 알림 화면이 같이 쓴다.
// FR-BID-01.24: 같은 응답의 commentUnreadCount(안 읽은 「새 댓글」, FR-BID-01.22)를 로그인 메인 할 일 칸이 쓴다.
// 따로 한 번 더 부르지 않는다. 받기 전 · 값이 수가 아니면 null(화면은 숫자 없는 바로가기).
export const useNotificationStore = defineStore('notifications', () => {
  const unreadCount = ref(0)
  const commentUnreadCount = ref(null)
  let generation = 0 // clear() 뒤에 늦게 온 응답은 버린다

  async function refresh() {
    const current = generation
    try {
      const body = await getUnreadCount()
      if (current === generation) {
        unreadCount.value = body?.unreadCount ?? 0
        commentUnreadCount.value = Number.isFinite(body?.commentUnreadCount)
          ? body.commentUnreadCount
          : null
      }
    } catch {
      // 배지는 보조 정보라 실패하면 그대로 둔다
    }
  }

  // 읽음 표시. 실패해도 화면 이동은 막지 않는다. type이 COMMENT_NEW면 새 댓글 수도 하나 줄인다.
  async function markRead(id, type) {
    try {
      await markNotificationRead(id)
      unreadCount.value = Math.max(0, unreadCount.value - 1)
      if (type === 'COMMENT_NEW' && commentUnreadCount.value != null) {
        commentUnreadCount.value = Math.max(0, commentUnreadCount.value - 1)
      }
    } catch {
      // 다음 refresh에서 서버 값으로 맞춘다
    }
  }

  // 실패하면 던진다 (부른 화면이 문구를 보인다)
  async function markAllRead() {
    await markAllNotificationsRead()
    unreadCount.value = 0
    if (commentUnreadCount.value != null) commentUnreadCount.value = 0
  }

  function clear() {
    generation += 1
    unreadCount.value = 0
    commentUnreadCount.value = null
  }

  return { unreadCount, commentUnreadCount, refresh, markRead, markAllRead, clear }
})
