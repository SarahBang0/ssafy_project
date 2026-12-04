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
export function toConditionBadgeGroups(conditions) {}
