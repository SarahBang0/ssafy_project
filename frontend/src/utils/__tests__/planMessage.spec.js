// FR-MYPAGE-01.10 (디자인 시안 v2): 입찰 관리(찜 · 보드 · 요약) 문구를 하십시오체로 바꿔(…어요 → …습니다) 기대 글자를 고침. 확인하는 동작은 그대로다.
import { describe, expect, it } from 'vitest'

import ApiError from '@/api/ApiError'
import {
  GIVE_UP_FAILED,
  GIVE_UP_NOT_FOUND,
  giveUpFailureMessage,
  moveFailureMessage,
} from '../planMessage.js'

// FR-PLAN-01.10 단계 옮기기 실패 → 카드 안 문구 (체크리스트 4번)
const apiError = (status, code) => new ApiError({ code, message: '서버 메시지', status })

describe('moveFailureMessage (FR-PLAN-01.10)', () => {
  it('[4] 404는 「찾을 수 없는 카드입니다」다', () => {
    expect(moveFailureMessage(apiError(404, 'WATCH_NOT_FOUND'))).toBe('찾을 수 없는 카드입니다')
  })

  it('[4] 409 + WATCH_GAVE_UP은 「포기한 카드입니다」다', () => {
    expect(moveFailureMessage(apiError(409, 'WATCH_GAVE_UP'))).toBe('포기한 카드입니다')
  })

  it.each([
    ['500', apiError(500, 'INTERNAL_ERROR')],
    ['다른 코드의 409', apiError(409, 'SOMETHING_ELSE')],
    ['400', apiError(400, 'INVALID_INPUT')],
    ['네트워크 오류(status 없음)', new Error('Network Error')],
    ['undefined', undefined],
  ])('[4] %s는 「단계를 옮기지 못했습니다」다', (_name, failure) => {
    expect(moveFailureMessage(failure)).toBe('단계를 옮기지 못했습니다')
  })
})

// FR-PLAN-01.11 보드 쪽 포기 실패 → 문구 (체크리스트 5번)
describe('giveUpFailureMessage (FR-PLAN-01.11)', () => {
  it('[5] 404는 「찾을 수 없는 카드입니다」다', () => {
    expect(giveUpFailureMessage(apiError(404, 'WATCH_NOT_FOUND'))).toBe(GIVE_UP_NOT_FOUND)
    expect(GIVE_UP_NOT_FOUND).toBe('찾을 수 없는 카드입니다')
  })

  it.each([
    ['500', apiError(500, 'INTERNAL_ERROR')],
    ['409', apiError(409, 'WATCH_GAVE_UP')],
    ['네트워크 오류(status 없음)', new Error('Network Error')],
    ['undefined', undefined],
  ])('[5] %s는 「포기하지 못했습니다」다', (_name, failure) => {
    expect(giveUpFailureMessage(failure)).toBe(GIVE_UP_FAILED)
    expect(GIVE_UP_FAILED).toBe('포기하지 못했습니다')
  })
})
