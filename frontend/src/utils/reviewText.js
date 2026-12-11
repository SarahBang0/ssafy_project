// 기관 리뷰의 별점 항목과 계산 (FR-REVIEW-02·03)
// 세부 점수 이름은 이 label 하나다. 리뷰 쓰기 · 기관 리뷰 탭 · 기관 상세(요약 · 리뷰 줄 펼침)가 함께 쓴다
// (짧은 이름은 FR-REVIEW-01.11에서 없앰, 12/11 예진).
export const RATING_FIELDS = [
  { key: 'ratingChange', summaryKey: 'change', label: '과업 변경 빈도' },
  { key: 'ratingPayment', summaryKey: 'payment', label: '대금 지급' },
  { key: 'ratingCommunication', summaryKey: 'communication', label: '소통' },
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
