import { describe, expect, it } from 'vitest'

import {
  formatDuration,
  formatLogError,
  formatLogRange,
  formatLogTime,
  parseCollectLogQuery,
  toCollectLogQuery,
} from '../collectLogText'

describe('collectLogText 주소 쿼리 (FR-ADMIN-01.4 4번)', () => {
  it('정한 값이면 그대로 읽는다', () => {
    expect(parseCollectLogQuery({ jobType: 'BID_LIMIT', status: 'RUNNING', page: '3' })).toEqual({
      page: 3,
      jobType: 'BID_LIMIT',
      status: 'RUNNING',
    })
  })

  it.each([['bid'], [' BID'], ['ALL'], ['']])(
    '정한 값과 정확히 같지 않은 종류 %j는 전체(없음)로 본다',
    (value) => {
      expect(parseCollectLogQuery({ jobType: value, status: 'failed' })).toEqual({
        page: 1,
        jobType: undefined,
        status: undefined,
      })
    },
  )

  it('주소로 돌릴 때 전체 · 1쪽은 뺀다', () => {
    expect(toCollectLogQuery({ page: 1 })).toEqual({})
    expect(toCollectLogQuery({ page: 2, jobType: 'BID', status: 'FAILED' })).toEqual({
      jobType: 'BID',
      status: 'FAILED',
      page: '2',
    })
  })
})

describe('collectLogText 글자 (FR-ADMIN-01.4 5번)', () => {
  it('시각은 KST 「YYYY.MM.DD HH:mm」, 없으면 「-」', () => {
    expect(formatLogTime('2026-12-03T12:00:03+09:00')).toBe('2026.12.03 12:00')
    expect(formatLogTime('2026-12-03T15:00:00Z')).toBe('2026.12.04 00:00')
    expect(formatLogTime(null)).toBe('-')
  })

  it('수집 구간: 같은 날이면 끝은 HH:mm만, 다른 날이면 둘 다 날짜, 없는 쪽은 「-」', () => {
    expect(formatLogRange('2026-12-03T10:00:00+09:00', '2026-12-03T12:00:00+09:00')).toBe(
      '2026.12.03 10:00 ~ 12:00',
    )
    expect(formatLogRange('2026-12-03T23:00:00+09:00', '2026-12-04T01:00:00+09:00')).toBe(
      '2026.12.03 23:00 ~ 2026.12.04 01:00',
    )
    expect(formatLogRange('2026-12-03T10:00:00+09:00', null)).toBe('2026.12.03 10:00 ~ -')
    expect(formatLogRange(null, null)).toBe('-')
  })

  it.each([
    [0, '0초'],
    [59, '59초'],
    [60, '1분'],
    [130, '2분 10초'],
    [null, '-'],
    [-1, '-'],
  ])('소요 시간 %j → %s', (seconds, text) => {
    expect(formatDuration(seconds)).toBe(text)
  })

  it('오류는 「(코드) 내용」, 한쪽만 있으면 그것만, 없으면 「-」', () => {
    expect(formatLogError('22', '한도 초과')).toBe('(22) 한도 초과')
    expect(formatLogError(null, '연결 실패')).toBe('연결 실패')
    expect(formatLogError('99', null)).toBe('(99)')
    expect(formatLogError(null, '  ')).toBe('-')
  })
})
