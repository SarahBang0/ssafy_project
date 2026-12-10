import { beforeEach, describe, expect, it, vi } from 'vitest'

import { getUnreadCount, markAllNotificationsRead, markNotificationRead } from '@/api/notifications'
import { useNotificationStore } from '@/stores/notifications'

vi.mock('@/api/notifications', () => ({
  getUnreadCount: vi.fn(),
  markNotificationRead: vi.fn(() => Promise.resolve(null)),
  markAllNotificationsRead: vi.fn(() => Promise.resolve(null)),
}))

// FR-BID-01.24: 안 읽은 수 응답(FR-BID-01.22)의 commentUnreadCount를 같은 요청으로 받아 둔다

beforeEach(() => {
  vi.mocked(getUnreadCount).mockReset()
  vi.mocked(markNotificationRead).mockClear()
  vi.mocked(markAllNotificationsRead).mockClear()
})

describe('알림 저장소 새 댓글 수 (FR-BID-01.24)', () => {
  it('받기 전에는 null이고, 한 번 부르면 두 수를 같이 받는다', async () => {
    vi.mocked(getUnreadCount).mockResolvedValue({ unreadCount: 5, commentUnreadCount: 2 })
    const store = useNotificationStore()
    expect(store.commentUnreadCount).toBeNull()

    await store.refresh()

    expect(getUnreadCount).toHaveBeenCalledTimes(1)
    expect(store.unreadCount).toBe(5)
    expect(store.commentUnreadCount).toBe(2)
  })

  it('칸이 없거나 수가 아니면 null이다 (unreadCount는 그대로 받는다)', async () => {
    vi.mocked(getUnreadCount).mockResolvedValue({ unreadCount: 3 })
    const store = useNotificationStore()
    await store.refresh()
    expect(store.unreadCount).toBe(3)
    expect(store.commentUnreadCount).toBeNull()

    vi.mocked(getUnreadCount).mockResolvedValue({ unreadCount: 3, commentUnreadCount: '1' })
    await store.refresh()
    expect(store.commentUnreadCount).toBeNull()
  })

  it('실패하면 받아 둔 값을 그대로 둔다', async () => {
    vi.mocked(getUnreadCount).mockResolvedValueOnce({ unreadCount: 4, commentUnreadCount: 1 })
    const store = useNotificationStore()
    await store.refresh()
    vi.mocked(getUnreadCount).mockRejectedValueOnce(new Error('network'))
    await store.refresh()

    expect(store.commentUnreadCount).toBe(1)
  })

  it('새 댓글 알림 한 건을 읽으면 둘 다 하나 줄고, 다른 종류면 새 댓글 수는 그대로다', async () => {
    vi.mocked(getUnreadCount).mockResolvedValue({ unreadCount: 5, commentUnreadCount: 2 })
    const store = useNotificationStore()
    await store.refresh()

    await store.markRead(10, 'COMMENT_NEW')
    expect(markNotificationRead).toHaveBeenCalledWith(10)
    expect(store.unreadCount).toBe(4)
    expect(store.commentUnreadCount).toBe(1)

    await store.markRead(11, 'WATCH_DEADLINE')
    expect(store.unreadCount).toBe(3)
    expect(store.commentUnreadCount).toBe(1)
  })

  it('모두 읽음이면 0, 로그아웃(clear)이면 다시 null이다', async () => {
    vi.mocked(getUnreadCount).mockResolvedValue({ unreadCount: 5, commentUnreadCount: 2 })
    const store = useNotificationStore()
    await store.refresh()

    await store.markAllRead()
    expect(store.commentUnreadCount).toBe(0)

    store.clear()
    expect(store.commentUnreadCount).toBeNull()
  })
})
