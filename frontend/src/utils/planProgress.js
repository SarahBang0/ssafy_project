// FR-PLAN-02.7 진행률·표시 글자 (순수 함수)
/* oxlint-disable no-unused-vars -- Red 단계 껍데기. 구현하면 이 줄을 지운다 */

/**
 * 체크리스트 칸에 보일 글자를 만든다.
 * @param {number} done 완료한 항목 수
 * @param {number} total 전체 항목 수
 * @returns {string} 예: '체크리스트 2/4', 항목이 없으면 '체크리스트 없음'
 */
export function checklistText(done, total) {
  throw new Error('미구현')
}

/**
 * 진행률 칸에 보일 글자를 만든다.
 * @param {number} done 완료한 항목 수
 * @param {number} total 전체 항목 수
 * @returns {string} 예: '진행률 2/4', 항목이 없으면 '진행률 없음'
 */
export function progressText(done, total) {
  throw new Error('미구현')
}

/**
 * 진행 막대에 쓸 비율을 구한다 (반올림하지 않는다).
 * @param {number} done 완료한 항목 수
 * @param {number} total 전체 항목 수
 * @returns {number|null} 0~1 사이 값, 항목이 없으면 null
 */
export function progressRatio(done, total) {
  throw new Error('미구현')
}
