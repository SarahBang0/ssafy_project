import { afterEach, beforeEach, describe, expect, it } from 'vitest'

import { NAVER_AUTH_STORAGE_KEY, takeNaverAuth } from '@/utils/naverAuth'

// FR-USER-10.18 체크리스트 9: 돌아오는 화면이 저장 값을 한 번만 꺼낸다
describe('FR-USER-10.18 takeNaverAuth', () => {
  beforeEach(() => sessionStorage.clear())
  afterEach(() => sessionStorage.clear())

  it('[9] 꺼내면 { state, redirect }이고 저장 값은 지워진다', () => {
    sessionStorage.setItem(
      NAVER_AUTH_STORAGE_KEY,
      JSON.stringify({ state: 'S-1_x', redirect: '/bids/R26BK01736987' }),
    )
    expect(takeNaverAuth()).toEqual({ state: 'S-1_x', redirect: '/bids/R26BK01736987' })
    expect(sessionStorage.getItem(NAVER_AUTH_STORAGE_KEY)).toBeNull()
    expect(takeNaverAuth()).toBeNull()
  })

  it('[9] 내부 경로가 아닌 redirect는 null이 된다', () => {
    sessionStorage.setItem(
      NAVER_AUTH_STORAGE_KEY,
      JSON.stringify({ state: 'S1', redirect: 'https://evil.example/' }),
    )
    expect(takeNaverAuth()).toEqual({ state: 'S1', redirect: null })
  })

  it.each([
    ['없음', null],
    ['깨진 JSON', '{깨짐'],
    ['state가 문자열이 아님', JSON.stringify({ state: 1, redirect: null })],
    ['state 없음', JSON.stringify({ redirect: null })],
  ])('[9] %s → null이고 저장 값은 지워진다', (_label, raw) => {
    if (raw !== null) sessionStorage.setItem(NAVER_AUTH_STORAGE_KEY, raw)
    expect(takeNaverAuth()).toBeNull()
    expect(sessionStorage.getItem(NAVER_AUTH_STORAGE_KEY)).toBeNull()
  })
})
