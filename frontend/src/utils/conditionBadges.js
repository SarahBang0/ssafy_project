import { formatWon } from '@/utils/moneyText'

// 요약 줄 SummaryConditionsLine의 budgetText와 같은 규칙 (0은 값, null·undefined는 값 없음)
function budgetText({ budgetMin, budgetMax }) {
  const hasMin = budgetMin !== null && budgetMin !== undefined
  const hasMax = budgetMax !== null && budgetMax !== undefined
  if (hasMin && hasMax) return `${formatWon(budgetMin)} ~ ${formatWon(budgetMax)}`
  if (hasMin) return `${formatWon(budgetMin)} 이상`
  if (hasMax) return `${formatWon(budgetMax)} 이하`
  return null
}

/**
 * 맞춤 조건 6키를 배지 종류 묶음 목록으로 바꾼다 (FR-MATCH-01.21, 정한 것 36번).
 * 순서: 관심 → 제외 → 예산 → 분류 → 협상. 값이 없는 종류는 묶음이 없다. 순수 함수다.
 *
 * @param {{
 *   includeKeywords: string[],
 *   excludeKeywords: string[],
 *   budgetMin: number | null,
 *   budgetMax: number | null,
 *   categories: string[],
 *   negotiationOnly: boolean,
 * } | null} conditions
 * @returns {{ kind: 'include' | 'exclude' | 'budget' | 'category' | 'negotiation', title: string | null, values: string[] }[]}
 */
export function toConditionBadgeGroups(conditions) {
  if (!conditions) return []
  const groups = []
  if (conditions.includeKeywords.length > 0) {
    groups.push({ kind: 'include', title: '관심', values: conditions.includeKeywords })
  }
  if (conditions.excludeKeywords.length > 0) {
    groups.push({ kind: 'exclude', title: '제외', values: conditions.excludeKeywords })
  }
  const budget = budgetText(conditions)
  if (budget) groups.push({ kind: 'budget', title: '예산', values: [budget] })
  if (conditions.categories.length > 0) {
    groups.push({ kind: 'category', title: '분류', values: conditions.categories })
  }
  if (conditions.negotiationOnly === true) {
    groups.push({ kind: 'negotiation', title: null, values: ['협상 계약만'] })
  }
  return groups
}
