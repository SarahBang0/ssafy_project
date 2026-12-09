// FR-MYPAGE-01.10 (디자인 시안 v2): 입찰 관리(찜 · 보드 · 요약) 문구를 하십시오체로 바꿔(…어요 → …습니다) 기대 글자를 고침. 확인하는 동작은 그대로다.
import { describe, expect, it } from 'vitest'

import ApiError from '@/api/ApiError'
import {
  CHECKLIST_CARD_NOT_FOUND,
  CHECKLIST_LOAD_FAILED,
  checkFailureMessage,
  ITEM_NOT_FOUND,
  ITEM_SAVE_FAILED,
} from '@/utils/planMessage'

// FR-PLAN-02.8 체크 실패 → 그 항목 옆 문구 (체크리스트 6번)
const apiError = (status, code) => new ApiError({ code, message: '서버 메시지', status })

describe('checkFailureMessage (FR-PLAN-02.8)', () => {
  it('[6] 상수 글자가 정해진 문구다', () => {
    expect(ITEM_NOT_FOUND).toBe('찾을 수 없는 항목입니다')
    expect(ITEM_SAVE_FAILED).toBe('저장하지 못했습니다')
    expect(CHECKLIST_CARD_NOT_FOUND).toBe('찾을 수 없는 카드입니다')
    expect(CHECKLIST_LOAD_FAILED).toBe('체크리스트를 불러오지 못했습니다')
  })

  it('[6] 404는 「찾을 수 없는 항목입니다」다', () => {
    expect(checkFailureMessage(apiError(404, 'WATCH_NOT_FOUND'))).toBe('찾을 수 없는 항목입니다')
  })

  it.each([
    ['500', apiError(500, 'INTERNAL_ERROR')],
    ['400', apiError(400, 'INVALID_INPUT')],
    ['네트워크 오류(status 없음)', new Error('Network Error')],
    ['undefined', undefined],
  ])('[6] %s는 「저장하지 못했습니다」다', (_name, failure) => {
    expect(checkFailureMessage(failure)).toBe('저장하지 못했습니다')
  })
})
