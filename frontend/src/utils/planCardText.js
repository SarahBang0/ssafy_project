// 보드 카드·카드 대화상자가 같이 쓰는 글자 규칙 (FR-PLAN-01.8 · FR-PLAN-02.8). 순수 함수.
import { formatDeadline, formatOpinionDeadline } from '@/utils/dateText'
import { PLAN_STAGES } from '@/utils/planStages'
import { progressText } from '@/utils/planProgress'

/**
 * 카드의 상태 칩 글자 (빨간 테두리). 일반 카드는 빈 배열이다.
 * @param {{canceled: boolean, closed: boolean}} card 07 PlanCard
 * @returns {string[]} 예: ['취소됨', '마감 지남']
 */
export function stateChips(card) {
  const list = []
  if (card.canceled) list.push('취소됨')
  if (card.closed) list.push('마감 지남')
  return list
}

/**
 * 대화상자 머리 줄 글자.
 * @param {object} card 07 PlanCard
 * @param {Date} now 현재 시각 (연도 표시 여부 판단용)
 * @returns {string} 「준비 단계 · 마감 12/03 (목) 17:00 · 진행률 2/4」, 사전규격 찜은 「의견 마감 12/03 (목)」
 */
export function cardMetaLine(card, now) {
  const stageTitle = PLAN_STAGES.find((stage) => stage.value === card.stage)?.title ?? card.stage
  const deadline =
    card.targetType === 'BID'
      ? formatDeadline(card.closeAt, now)
      : formatOpinionDeadline(card.closeAt, now)
  return [
    `${stageTitle} 단계`,
    deadline,
    progressText(card.checklistDone, card.checklistTotal),
  ].join(' · ')
}
