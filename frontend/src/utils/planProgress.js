// FR-PLAN-02.7 진행률·표시 글자 (순수 함수)

// 항목 수를 정리한다: 정수가 아니거나 음수면 0으로 본다 (예외를 던지지 않는다).
function cleanCount(value) {
  return Number.isInteger(value) && value > 0 ? value : 0
}

// 완료·전체를 정리한 쌍을 돌려준다: 완료가 전체를 넘으면 전체로 맞춘다.
function normalize(done, total) {
  const cleanTotal = cleanCount(total)
  return { done: Math.min(cleanCount(done), cleanTotal), total: cleanTotal }
}

/**
 * 체크리스트 칸에 보일 글자를 만든다.
 * @param {number} done 완료한 항목 수
 * @param {number} total 전체 항목 수
 * @returns {string} 예: '체크리스트 2/4', 항목이 없으면 '체크리스트 없음'
 */
export function checklistText(done, total) {
  const counts = normalize(done, total)
  return counts.total === 0 ? '체크리스트 없음' : `체크리스트 ${counts.done}/${counts.total}`
}

/**
 * 진행률 칸에 보일 글자를 만든다.
 * @param {number} done 완료한 항목 수
 * @param {number} total 전체 항목 수
 * @returns {string} 예: '진행률 2/4', 항목이 없으면 '진행률 없음'
 */
export function progressText(done, total) {
  const counts = normalize(done, total)
  return counts.total === 0 ? '진행률 없음' : `진행률 ${counts.done}/${counts.total}`
}

/**
 * 진행 막대에 쓸 비율을 구한다 (반올림하지 않는다).
 * @param {number} done 완료한 항목 수
 * @param {number} total 전체 항목 수
 * @returns {number|null} 0~1 사이 값, 항목이 없으면 null
 */
export function progressRatio(done, total) {
  const counts = normalize(done, total)
  return counts.total === 0 ? null : counts.done / counts.total
}
