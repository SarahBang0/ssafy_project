// BUG-1694: 홈 히어로를 연 뒤 창 폭을 바꾸면 3D 캔버스가 처음 폭에 머물렀다.
// 크기 조절 중에는 캔버스 크기 맞춤을 120ms 동안 묶어 마지막 한 번만 부르는 디바운스를 본다 (3D 그림 자체는 보지 않는다, D-98 4).
import { describe, it, expect, vi, beforeEach, afterEach } from 'vitest'
import { RESIZE_DEBOUNCE_MS, debounceResize } from '../heroScene.js'

describe('BUG-1694 크기 조절 중 3D 캔버스 크기 맞춤을 묶는다', () => {
  beforeEach(() => {
    vi.useFakeTimers()
  })

  afterEach(() => {
    vi.useRealTimers()
  })

  // T5: 현재 통과해도 되는 상수 확인 (Red 판정에서 제외)
  it('묶는 시간은 120ms이다', () => {
    expect(RESIZE_DEBOUNCE_MS).toBe(120)
  })

  it('120ms 안에 여러 번 불러도 마지막 호출 뒤 120ms에 한 번만 실행된다', () => {
    // Given
    const fn = vi.fn()
    const debounced = debounceResize(fn, RESIZE_DEBOUNCE_MS)

    // When: 0 · 50 · 100ms에 호출
    debounced.schedule()
    vi.advanceTimersByTime(50)
    debounced.schedule()
    vi.advanceTimersByTime(50)
    debounced.schedule()

    // Then: 호출 사이에는 실행되지 않고, 마지막 호출 뒤 119ms까지도 0번
    expect(fn).toHaveBeenCalledTimes(0)
    vi.advanceTimersByTime(RESIZE_DEBOUNCE_MS - 1)
    expect(fn).toHaveBeenCalledTimes(0)
    // 120ms에 정확히 1번
    vi.advanceTimersByTime(1)
    expect(fn).toHaveBeenCalledTimes(1)
  })

  it('호출 뒤 취소하면 시간이 지나도 실행되지 않는다', () => {
    // Given
    const fn = vi.fn()
    const debounced = debounceResize(fn, RESIZE_DEBOUNCE_MS)
    debounced.schedule()

    // When
    debounced.cancel()
    vi.advanceTimersByTime(RESIZE_DEBOUNCE_MS * 5)

    // Then
    expect(fn).not.toHaveBeenCalled()
  })
})
