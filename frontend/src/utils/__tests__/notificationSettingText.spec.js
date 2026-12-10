import { describe, expect, it } from 'vitest'

import { notificationSettingText } from '../notificationSettingText'

// FR-NOTI-04.5 정한 것 3번
describe('notificationSettingText', () => {
  it('알려진 종류는 이름과 설명이 있다', () => {
    expect(notificationSettingText('WATCH_DEADLINE')).toEqual({
      name: '찜한 공고 마감 임박',
      description: '찜한 공고 마감 3일 전에 알려 드립니다',
    })
  })

  it('모르는 종류는 「기타 알림」이고 설명이 없다', () => {
    expect(notificationSettingText('UNKNOWN_TYPE')).toEqual({ name: '기타 알림', description: '' })
  })
})
