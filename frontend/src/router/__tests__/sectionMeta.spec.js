import { describe, expect, it } from 'vitest'

import router from '@/router'

// FR-MYPAGE-01.7 수용 기준 3: 목록 화면은 묶음 틀 안, 상세 화면 · 커뮤니티 · 계정 화면은 틀 밖
describe('FR-MYPAGE-01.7 라우트 meta.section', () => {
  it.each([
    ['/bids', 'bids'],
    ['/recommended', 'bids'],
    ['/recommended/pre-specs', 'bids'],
    ['/me', 'manage'],
    ['/me/watches', 'manage'],
    ['/plans', 'manage'],
    ['/company', 'company'],
    ['/company/conditions', 'company'],
    ['/me/follows', 'company'],
    ['/bids/R25BK00000001', undefined],
    ['/pre-specs/R25BD00000001', undefined],
    ['/agencies/B552', undefined],
    ['/posts', undefined],
    // FR-USER-03.16 (디자인 시안 v2 E1 · E6, 12/08 예진): 내 정보 · 알림은 마이페이지 묶음 틀(띠 + LNB) 안으로 옮김
    ['/me/account', 'mypage'],
    ['/me/notifications', 'mypage'],
    ['/me/notifications/settings', 'mypage'],
    ['/', undefined],
  ])('%s → %s', (path, section) => {
    expect(router.resolve(path).meta.section).toBe(section)
  })
})
