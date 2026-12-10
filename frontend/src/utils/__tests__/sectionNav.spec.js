import { describe, expect, it } from 'vitest'

import { SECTIONS, sectionItems } from '@/utils/sectionNav'

// FR-MYPAGE-01.7 수용 기준 2: 묶음과 항목 이름 · 주소, 지금 항목은 하나만
describe('FR-MYPAGE-01.7 sectionNav', () => {
  it('네 묶음의 제목과 항목 이름 · 주소가 시안 순서다', () => {
    const outline = Object.fromEntries(
      Object.entries(SECTIONS).map(([key, s]) => [
        key,
        [s.title, ...s.items.map((i) => `${i.label} ${i.to}`)],
      ]),
    )
    expect(outline).toEqual({
      bids: ['공고', '전체 공고 /bids', '맞춤 공고 /recommended'],
      manage: ['입찰 관리', '입찰 현황 /me', '찜한 공고 /me/watches', '입찰 진행 보드 /plans'],
      company: [
        '우리 회사',
        '회사 프로필 /company',
        '맞춤 조건 /company/conditions',
        '관심 기업 /me/follows',
      ],
      // FR-USER-03.16 (디자인 시안 v2 E1, 12/08 예진): 내 정보 · 알림이 마이페이지 묶음 틀에 들어가 네 번째 묶음이 생김. 「내 활동」은 서버가 없어 없다
      // FR-NOTI-04.7: 「알림」 아래에 「알림 설정」 탭이 더해짐 (요구사항이 항목을 더해서 기대값을 바꿈)
      mypage: [
        '마이페이지',
        '알림 /me/notifications',
        '알림 설정 /me/notifications/settings',
        '내 정보 /me/account',
      ],
    })
  })

  it.each([
    ['bids', '/bids', '전체 공고'],
    ['bids', '/recommended/pre-specs', '맞춤 공고'],
    ['manage', '/me', '입찰 현황'],
    ['manage', '/me/watches', '찜한 공고'],
    ['manage', '/plans', '입찰 진행 보드'],
    ['company', '/company/conditions', '맞춤 조건'],
    ['company', '/me/follows', '관심 기업'],
    ['mypage', '/me/notifications/settings', '알림 설정'],
    ['mypage', '/me/notifications', '알림'],
  ])('%s %s → 지금 항목은 「%s」 하나', (section, path, label) => {
    const active = sectionItems(section, path).filter((i) => i.active)
    expect(active.map((i) => i.label)).toEqual([label])
  })

  it('맞는 주소가 없거나 모르는 묶음이면 켜진 항목이 없다', () => {
    expect(sectionItems('manage', '/company').some((i) => i.active)).toBe(false)
    expect(sectionItems('nope', '/bids')).toEqual([])
  })
})
