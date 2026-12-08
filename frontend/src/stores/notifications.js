import { ref } from 'vue'
import { defineStore } from 'pinia'

import { getUnreadCount, markAllNotificationsRead, markNotificationRead } from '@/api/notifications'

// 안 읽은 알림 수 (FR-NOTI-02). 헤더의 종 배지와 알림 화면이 같이 쓴다.
export const useNotificationStore = defineStore('notifications', () => {
  const unreadCount = ref(0)
  let generation = 0 // clear() 뒤에 늦게 온 응답은 버린다

  async function refresh() {
    const current = generation
    try {
      const body = await getUnreadCount()
      if (current === generation) unreadCount.value = body?.unreadCount ?? 0
    } catch {
      // 배지는 보조 정보라 실패하면 그대로 둔다
    }
  }

  // 읽음 표시. 실패해도 화면 이동은 막지 않는다.
  async function markRead(id) {
    try {
      await markNotificationRead(id)
      unreadCount.value = Math.max(0, unreadCount.value - 1)
    } catch {
      // 다음 refresh에서 서버 값으로 맞춘다
    }
  }

  // 실패하면 던진다 (부른 화면이 문구를 보인다)
  async function markAllRead() {
    await markAllNotificationsRead()
    unreadCount.value = 0
  }

  function clear() {
    generation += 1
    unreadCount.value = 0
  }

  return { unreadCount, refresh, markRead, markAllRead, clear }
})
