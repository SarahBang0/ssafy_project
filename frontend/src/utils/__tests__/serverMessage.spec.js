import { describe, expect, it } from 'vitest'

import ApiError from '@/api/ApiError'
import { serverMessageOr } from '@/utils/serverMessage'

// FR-USER-08.7 · USER-08 정한 것 24번
describe('serverMessageOr', () => {
  it('서버 message가 있으면 그대로 돌려준다', () => {
    const error = new ApiError({
      code: 'TOO_MANY_REQUESTS',
      message: '잠시 후 다시 요청해 주세요',
      status: 429,
    })
    expect(serverMessageOr(error, '대신')).toBe('잠시 후 다시 요청해 주세요')
  })

  it.each([
    ['message가 빈 글자', { code: 'MAIL_SEND_FAILED', message: '', status: 503 }],
    ['message가 공백뿐', { code: 'MAIL_SEND_FAILED', message: '  ', status: 503 }],
    [
      'code가 UNKNOWN_ERROR (프록시 429)',
      { code: 'UNKNOWN_ERROR', message: '알 수 없는 오류가 발생했어요.', status: 429 },
    ],
  ])('%s이면 fallback', (_, init) => {
    expect(serverMessageOr(new ApiError(init), '대신')).toBe('대신')
  })

  it('오류가 없거나 message가 글자가 아니면 fallback', () => {
    expect(serverMessageOr(undefined, '대신')).toBe('대신')
    expect(serverMessageOr({ code: 'X', message: null }, '대신')).toBe('대신')
  })
})
