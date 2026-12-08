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
    ['/me/account', undefined],
    ['/me/notifications', undefined],
    ['/', undefined],
  ])('%s → %s', (path, section) => {
    expect(router.resolve(path).meta.section).toBe(section)
  })
})
