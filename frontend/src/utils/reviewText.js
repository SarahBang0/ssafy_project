// 기관 리뷰의 별점 항목과 계산 (FR-REVIEW-02·03)
export const RATING_FIELDS = [
  { key: 'ratingChange', summaryKey: 'change', label: '과업 변경 빈도', short: '과업 변경' },
  { key: 'ratingPayment', summaryKey: 'payment', label: '대금 지급', short: '대금' },
  { key: 'ratingCommunication', summaryKey: 'communication', label: '소통', short: '소통' },
]

export const REVIEW_MAX_LENGTH = 1000

/** 리뷰 하나의 총점: 세 별점의 평균 (소수 한 자리 반올림). */
export function reviewScore(review) {
  const sum = RATING_FIELDS.reduce((total, field) => total + review[field.key], 0)
  return Math.round((sum / RATING_FIELDS.length) * 10) / 10
}

/**
 * 기관의 전체 평균: 세 항목 평균(서버가 소수 한 자리로 준다)의 평균. 평균이 없으면 null.
 */
export function overallAverage(averages) {
  const values = RATING_FIELDS.map((field) => averages?.[field.summaryKey])
  if (values.some((value) => value === null || value === undefined)) return null
  return Math.round((values.reduce((sum, value) => sum + value, 0) / values.length) * 10) / 10
}

/** 글쓴 회사 이름. 탈퇴한 회원이면 「탈퇴한 회원」. */
export function reviewAuthorName(author) {
  return author?.withdrawn ? '탈퇴한 회원' : (author?.companyName ?? '')
}
