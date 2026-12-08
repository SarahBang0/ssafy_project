import { describe, expect, it } from 'vitest'

import { isMockEnabled } from '@/utils/mockMode'

// 가짜 데이터 구역 스위치 (VITE_USE_MOCK)
describe('isMockEnabled', () => {
  it('값이 없으면 개발 서버에서만 켜진다', () => {
    expect(isMockEnabled({ DEV: true })).toBe(true)
    expect(isMockEnabled({ DEV: false })).toBe(false)
  })

  it('VITE_USE_MOCK이 있으면 그 값을 따른다', () => {
    expect(isMockEnabled({ DEV: false, VITE_USE_MOCK: 'true' })).toBe(true)
    expect(isMockEnabled({ DEV: true, VITE_USE_MOCK: 'false' })).toBe(false)
  })
})
