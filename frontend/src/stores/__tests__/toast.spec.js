import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest'

import { useToastStore } from '@/stores/toast'

// FR-BID-01.64 4번: 토스트는 3초 뒤 저절로 비고, 떠 있는 동안 새 문구가 오면 문구를 바꾸고 3초를 다시 센다
beforeEach(() => vi.useFakeTimers())
afterEach(() => vi.useRealTimers())

describe('토스트 저장소 (FR-BID-01.64)', () => {
  it('show하면 문구가 생기고 3초 뒤 비워진다', () => {
    const toast = useToastStore()

    toast.show('맞춤 조건이 저장되었습니다')
    expect(toast.message).toBe('맞춤 조건이 저장되었습니다')

    vi.advanceTimersByTime(2999)
    expect(toast.message).toBe('맞춤 조건이 저장되었습니다')
    vi.advanceTimersByTime(1)
    expect(toast.message).toBe('')
  })

  it('떠 있는 동안 새 문구가 오면 문구를 바꾸고 3초를 다시 센다', () => {
    const toast = useToastStore()

    toast.show('첫 문구')
    vi.advanceTimersByTime(2000)
    toast.show('새 문구')
    expect(toast.message).toBe('새 문구')

    // 첫 문구 기준 3초가 지나도 새 문구는 남는다
    vi.advanceTimersByTime(2000)
    expect(toast.message).toBe('새 문구')
    // 새 문구 기준 3초가 되면 비워진다
    vi.advanceTimersByTime(1000)
    expect(toast.message).toBe('')
  })
})
