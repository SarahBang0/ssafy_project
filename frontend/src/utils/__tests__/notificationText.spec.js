import { describe, expect, it } from 'vitest'

import {
  notificationChip,
  notificationGroup,
  notificationMessage,
  notificationTarget,
} from '@/utils/notificationText'

// BUG-920 맞춤 새 공고 알림(MATCH_NEW)을 누르면 갈 곳. linkId는 공고번호다 (07 「알림」, MatchNewBidNotifier).
describe('notificationTarget MATCH_NEW (BUG-920)', () => {
  it('linkId가 있으면 그 공고 상세로 간다', () => {
    expect(notificationTarget({ type: 'MATCH_NEW', linkId: 'R26BK01736987' })).toBe(
      '/bids/R26BK01736987',
    )
  })

  it.each([null, undefined, ''])('linkId가 없으면(%s) 맞춤 공고 목록으로 간다', (linkId) => {
    expect(notificationTarget({ type: 'MATCH_NEW', linkId })).toBe('/recommended')
  })
})

// FR-FOLLOW-03.11 관심 기관 새 공고 알림(AGENCY_NEW)
describe('AGENCY_NEW (FR-FOLLOW-03.11)', () => {
  it('칩은 「관심 기관」, 묶음은 공고(bid)다', () => {
    expect(notificationChip({ type: 'AGENCY_NEW' })).toBe('관심 기관')
    expect(notificationGroup({ type: 'AGENCY_NEW' })).toBe('bid')
  })

  it('title이 있으면 「제목」을 넣고, null·빈 값이면 따옴표 부분을 뺀다', () => {
    expect(notificationMessage({ type: 'AGENCY_NEW', title: '도로 보수' })).toBe(
      '팔로우한 기관에 「도로 보수」 공고가 올라왔습니다',
    )
    expect(notificationMessage({ type: 'AGENCY_NEW', title: null })).toBe(
      '팔로우한 기관에 공고가 올라왔습니다',
    )
    expect(notificationMessage({ type: 'AGENCY_NEW', title: '' })).toBe(
      '팔로우한 기관에 공고가 올라왔습니다',
    )
  })

  it('linkId(공고번호)가 있으면 인코딩해 공고 상세로 가고, 없으면 이동하지 않는다', () => {
    expect(notificationTarget({ type: 'AGENCY_NEW', linkId: 'R26BK 01' })).toBe('/bids/R26BK%2001')
    expect(notificationTarget({ type: 'AGENCY_NEW', linkId: null })).toBeNull()
  })
})
