// FR-USER-07.24 알림함 「구성원 합류」(MEMBER_JOINED) 한 줄 문구 · 묶음 · 이동
import { describe, expect, it } from 'vitest'

import {
  notificationChip,
  notificationGroup,
  notificationMessage,
  notificationTarget,
} from '@/utils/notificationText'

describe('MEMBER_JOINED 알림 (FR-USER-07.24)', () => {
  it.each([
    ['김예진', '김예진 님이 우리 회사에 합류했습니다'],
    [null, '새 구성원이 우리 회사에 합류했습니다'],
  ])('[1] title %s → 「%s」', (title, text) => {
    expect(notificationMessage({ type: 'MEMBER_JOINED', title, linkId: '42' })).toBe(text)
  })

  it('[1] 커뮤니티 묶음이고 칩은 「구성원」이다', () => {
    const item = { type: 'MEMBER_JOINED', title: '김예진', linkId: '42' }
    expect(notificationGroup(item)).toBe('community')
    expect(notificationChip(item)).toBe('구성원')
  })

  it('[2] 누르면 「회사 구성원」 화면으로 간다 (linkId가 회원 id여도 공고로 가지 않는다)', () => {
    expect(notificationTarget({ type: 'MEMBER_JOINED', title: '김예진', linkId: '42' })).toBe(
      '/company/members',
    )
    expect(notificationTarget({ type: 'MEMBER_JOINED', title: null, linkId: null })).toBe(
      '/company/members',
    )
  })
})
