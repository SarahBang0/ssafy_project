import { describe, expect, it } from 'vitest'

import { notificationTarget } from '@/utils/notificationText'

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
