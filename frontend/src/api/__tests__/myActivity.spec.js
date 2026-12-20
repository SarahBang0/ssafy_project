import { afterEach, describe, expect, it } from 'vitest'

import http from '../http'
import { getMyComments, getMyPosts, getMyReviews } from '../myActivity'

// FR-MYPAGE-02.5 「내 활동」 API 모듈: 세 함수가 GET /api/members/me/posts · comments · reviews를 page · size로 부르고 data를 돌려준다.
// 서버는 부르지 않고 axios 어댑터만 가짜로 바꾼다. 가짜 응답은 07 응답 예시 그대로다
// (/comments는 「내가 쓴 글·댓글·리뷰 목록」, /posts 한 줄은 「글 목록」, /reviews 한 줄은 「전체 리뷰 목록」, mine만 true).
// 02.4 때 리뷰 createdAt이 「T9:00:00」처럼 시가 한 자리라 날짜로 읽히지 않아 줄 날짜가 비어 보였다 → 칸 이름 · 시각 형식을 07 기준으로 본다.
const ISO_KST = /^\d{4}-\d{2}-\d{2}T\d{2}:\d{2}:\d{2}\+09:00$/
const AUTHOR = { companyId: 3, companyName: '우리정보', withdrawn: false }
const EXAMPLE_07 = {
  '/members/me/posts': {
    postId: 18,
    category: 'QUESTION',
    title: '협상 계약 제안서 분량 질문',
    author: AUTHOR,
    bid: { bidNoticeNo: 'R26BK01736987', title: '공고 제목', status: 'ACTIVE' },
    createdAt: '2026-12-18T10:00:00+09:00',
    commentCount: 3,
  },
  '/members/me/comments': {
    commentId: 31,
    postId: 12,
    postTitle: '협상 계약 제안서 분량 질문',
    summaryLine: '저희는 50쪽 안쪽으로 냈습니다',
    createdAt: '2026-12-18T10:00:00+09:00',
    updatedAt: '2026-12-18T10:00:00+09:00',
  },
  '/members/me/reviews': {
    reviewId: 7,
    agencyCode: '1234567',
    agencyName: '조달청',
    ratingChange: 4,
    ratingPayment: 5,
    ratingCommunication: 3,
    summaryLine: '대금은 빨리 줬어요. 과업 변경은 미리 알려 줬어요',
    author: AUTHOR,
    mine: true,
    participation: { bidNo: 'R26BK01743600', bidTitle: '청사 청소 용역', otherCount: 0 },
    createdAt: '2026-12-05T10:00:00+09:00',
    updatedAt: '2026-12-05T10:00:00+09:00',
  },
}
// 07이 정한 한 줄의 칸 이름
const KEYS_07 = {
  '/members/me/posts': [
    'postId',
    'category',
    'title',
    'author',
    'bid',
    'createdAt',
    'commentCount',
  ],
  '/members/me/comments': [
    'commentId',
    'postId',
    'postTitle',
    'summaryLine',
    'createdAt',
    'updatedAt',
  ],
  '/members/me/reviews': [
    'reviewId',
    'agencyCode',
    'agencyName',
    'ratingChange',
    'ratingPayment',
    'ratingCommunication',
    'summaryLine',
    'author',
    'mine',
    'participation',
    'createdAt',
    'updatedAt',
  ],
}

const originalAdapter = http.defaults.adapter
let captured
function answerWith07() {
  captured = []
  http.defaults.adapter = (config) => {
    captured.push(config)
    const data = { items: [EXAMPLE_07[config.url]], page: 2, size: 8, totalCount: 9 }
    return Promise.resolve({
      data: { success: true, data, error: null },
      status: 200,
      statusText: '',
      headers: {},
      config,
      request: {},
    })
  }
}

describe('api/myActivity (FR-MYPAGE-02.5)', () => {
  afterEach(() => {
    http.defaults.adapter = originalAdapter
  })

  it.each([
    ['getMyPosts', getMyPosts, '/members/me/posts'],
    ['getMyComments', getMyComments, '/members/me/comments'],
    ['getMyReviews', getMyReviews, '/members/me/reviews'],
  ])(
    '%s는 GET /api%s를 { page, size }로 부르고 응답 data를 그대로 돌려준다',
    async (_, fn, path) => {
      answerWith07()

      const result = await fn({ page: 2, size: 8 })

      expect(captured).toHaveLength(1)
      expect(captured[0].method).toBe('get')
      expect(captured[0].baseURL + captured[0].url).toBe(`/api${path}`)
      expect(captured[0].params).toEqual({ page: 2, size: 8 })
      expect(result).toEqual({ items: [EXAMPLE_07[path]], page: 2, size: 8, totalCount: 9 })
    },
  )

  it('세 목록 한 줄은 07의 칸 이름 그대로이고, 시각은 모두 ISO 8601 +09:00이다', async () => {
    answerWith07()
    const page = { page: 1, size: 8 }
    const [posts, comments, reviews] = await Promise.all([
      getMyPosts(page),
      getMyComments(page),
      getMyReviews(page),
    ])

    const rows = [
      ['/members/me/posts', posts.items[0]],
      ['/members/me/comments', comments.items[0]],
      ['/members/me/reviews', reviews.items[0]],
    ]
    for (const [path, row] of rows) {
      expect(Object.keys(row).sort()).toEqual([...KEYS_07[path]].sort())
      for (const value of [row.createdAt, row.updatedAt].filter((v) => v !== undefined)) {
        expect(value).toMatch(ISO_KST)
      }
    }
    expect(reviews.items[0].mine).toBe(true)
  })
})
