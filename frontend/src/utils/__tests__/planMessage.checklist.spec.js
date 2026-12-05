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
    expect(ITEM_NOT_FOUND).toBe('찾을 수 없는 항목이에요')
    expect(ITEM_SAVE_FAILED).toBe('저장하지 못했어요')
    expect(CHECKLIST_CARD_NOT_FOUND).toBe('찾을 수 없는 카드예요')
    expect(CHECKLIST_LOAD_FAILED).toBe('체크리스트를 불러오지 못했어요')
  })

  it('[6] 404는 「찾을 수 없는 항목이에요」다', () => {
    expect(checkFailureMessage(apiError(404, 'WATCH_NOT_FOUND'))).toBe('찾을 수 없는 항목이에요')
  })

  it.each([
    ['500', apiError(500, 'INTERNAL_ERROR')],
    ['400', apiError(400, 'INVALID_INPUT')],
    ['네트워크 오류(status 없음)', new Error('Network Error')],
    ['undefined', undefined],
  ])('[6] %s는 「저장하지 못했어요」다', (_name, failure) => {
    expect(checkFailureMessage(failure)).toBe('저장하지 못했어요')
  })
})
