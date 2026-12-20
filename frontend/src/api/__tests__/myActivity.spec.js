import { describe, expect, it } from 'vitest'

import { getMyComments, getMyPosts, getMyReviews } from '@/api/myActivity'

// FR-MYPAGE-02.4 서버(02.1~02.3)가 들어오기 전 가짜 응답이 07 모양을 따르는지 본다.
// 리뷰 예시의 createdAt이 「T9:00:00」처럼 시가 한 자리라 날짜로 읽히지 않아, 리뷰 줄 날짜가 비어 보였다.
const ISO_KST = /^\d{4}-\d{2}-\d{2}T\d{2}:\d{2}:\d{2}\+09:00$/
// 07 「전체 리뷰 목록」 items[] 한 줄의 키
const REVIEW_KEYS_07 = [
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
]

describe('api/myActivity 가짜 응답 (FR-MYPAGE-02.4)', () => {
  it('리뷰 한 줄은 07 「전체 리뷰 목록」과 같은 키이고, 세 목록의 시각은 모두 ISO 8601 +09:00이다', async () => {
    const page = { page: 1, size: 100 }
    const [posts, comments, reviews] = await Promise.all([
      getMyPosts(page),
      getMyComments(page),
      getMyReviews(page),
    ])

    for (const review of reviews.items) {
      expect(Object.keys(review).sort()).toEqual([...REVIEW_KEYS_07].sort())
    }
    const times = [...posts.items, ...comments.items, ...reviews.items].flatMap((row) =>
      [row.createdAt, row.updatedAt].filter((value) => value !== undefined),
    )
    expect(times.length).toBeGreaterThan(0)
    for (const value of times) {
      expect(value).toMatch(ISO_KST)
    }
  })
})
