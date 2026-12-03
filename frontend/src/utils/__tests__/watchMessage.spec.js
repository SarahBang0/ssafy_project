import { describe, expect, it } from 'vitest'

import { undoGiveUpFailureMessage, watchFailureMessage } from '../watchMessage.js'

// FR-WATCH-01.7 실패 종류 → 하트 옆 문구 (docs/tdd/FR-WATCH-01/FR-WATCH-01.7.md 케이스 4)
describe('watchFailureMessage (FR-WATCH-01.7)', () => {
  it.each([
    ['watch-failed', '찜하지 못했어요'],
    ['unwatch-failed', '찜을 해제하지 못했어요'],
    ['not-found', '찾을 수 없는 공고예요'],
  ])('[4] 실패 종류 %s는 「%s」 문구가 된다', (kind, message) => {
    expect(watchFailureMessage(kind)).toBe(message)
  })

  it.each([
    ['null (성공·안내 없음)', null],
    ['undefined', undefined],
    ['login-required (문구가 아니라 로그인 창으로 처리)', 'login-required'],
    ['모르는 종류', 'something-else'],
  ])('[4] %s는 문구가 없다 (null)', (_name, kind) => {
    expect(watchFailureMessage(kind)).toBeNull()
  })
})

// FR-PLAN-01.12 「포기 되돌리기」 실패 → 카드 안 문구
describe('undoGiveUpFailureMessage (FR-PLAN-01.12)', () => {
  it.each([
    { name: '404', error: { status: 404 }, message: '찾을 수 없는 찜이에요' },
    { name: '500', error: { status: 500 }, message: '되돌리지 못했어요' },
    {
      name: '네트워크 오류(상태 없음)',
      error: new Error('Network Error'),
      message: '되돌리지 못했어요',
    },
    { name: '오류 값 없음', error: undefined, message: '되돌리지 못했어요' },
  ])('[3] $name는 문구가 정해진다', ({ error, message }) => {
    expect(undoGiveUpFailureMessage(error)).toBe(message)
  })
})
