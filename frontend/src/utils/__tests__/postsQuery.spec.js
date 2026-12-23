import { describe, expect, it } from 'vitest'

import { parsePostsQuery, toPostsQuery } from '@/utils/postsQuery'

// FR-BOARD-02.5 게시판 목록 주소 쿼리 ↔ 조건 (순수 함수)
describe('FR-BOARD-02.5 postsQuery', () => {
  it('[2] 분류는 정확히 같은 값만 쓰고, 소문자·뒤 공백·빈 값·반복 값은 없는 것(전체)으로 본다', () => {
    expect(parsePostsQuery({ category: 'QUESTION' }).category).toBe('QUESTION')
    expect(parsePostsQuery({ category: 'free' }).category).toBeUndefined()
    expect(parsePostsQuery({ category: 'FREE ' }).category).toBeUndefined()
    expect(parsePostsQuery({ category: '' }).category).toBeUndefined()
    expect(parsePostsQuery({ category: ['FREE', 'QUESTION'] }).category).toBeUndefined()
    expect(parsePostsQuery({}).category).toBeUndefined()
  })

  it('[01.13] 새 값 INFO·BID_REVIEW는 그대로 쓰고, 옛 값 BID_TALK은 없는 것(전체)이다', () => {
    expect(parsePostsQuery({ category: 'INFO' }).category).toBe('INFO')
    expect(parsePostsQuery({ category: 'BID_REVIEW' }).category).toBe('BID_REVIEW')
    expect(parsePostsQuery({ category: 'FREE' }).category).toBe('FREE')
    expect(parsePostsQuery({ category: 'BID_TALK' }).category).toBeUndefined()
  })

  it('[3][4] 검색어는 trim하고, 비거나 100자를 넘으면 없는 것이다 (100자는 그대로)', () => {
    expect(parsePostsQuery({ keyword: '  시스템 구축 ' }).keyword).toBe('시스템 구축')
    expect(parsePostsQuery({ keyword: '   ' }).keyword).toBeUndefined()
    expect(parsePostsQuery({ keyword: null }).keyword).toBeUndefined()
    expect(parsePostsQuery({ keyword: 'a'.repeat(100) }).keyword).toBe('a'.repeat(100))
    expect(parsePostsQuery({ keyword: 'a'.repeat(101) }).keyword).toBeUndefined()
    expect(parsePostsQuery({ keyword: ` ${'가'.repeat(100)} ` }).keyword).toBe('가'.repeat(100))
    expect(parsePostsQuery({ page: '3', keyword: 'x' }).page).toBe(3)
  })

  it('[1][3] 조건 → 주소 쿼리: 없는 값과 1쪽은 빼고, 쪽은 글자로 둔다', () => {
    expect(toPostsQuery({ page: 1 })).toEqual({})
    expect(toPostsQuery({ page: 1, category: undefined, keyword: undefined })).toEqual({})
    expect(toPostsQuery({ page: 1, category: 'QUESTION', keyword: '공고' })).toEqual({
      category: 'QUESTION',
      keyword: '공고',
    })
    expect(toPostsQuery({ page: 3, category: 'FREE' })).toEqual({ category: 'FREE', page: '3' })
  })

  it('[02.11] 정렬은 oldest만 쓰고, 그 밖의 값은 없는 것(최신순)이며 주소에서 빠진다', () => {
    expect(parsePostsQuery({ sort: 'oldest' }).sort).toBe('oldest')
    for (const sort of [undefined, null, '', 'latest', 'OLDEST', ['oldest', 'latest']]) {
      expect(parsePostsQuery({ sort }).sort).toBeUndefined()
    }
    expect(toPostsQuery({ category: 'FREE', sort: 'oldest', page: 2 })).toEqual({
      category: 'FREE',
      sort: 'oldest',
      page: '2',
    })
    expect(toPostsQuery({ sort: undefined })).toEqual({})
  })
})
