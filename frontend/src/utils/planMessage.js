// 단계 옮기기 실패 → 카드 안 문구 (FR-PLAN-01.10). 07: 404 WATCH_NOT_FOUND, 409 WATCH_GAVE_UP.
export const MOVE_FAILED = '단계를 옮기지 못했어요'
export const MOVE_NOT_FOUND = '찾을 수 없는 카드예요'
export const MOVE_GAVE_UP = '포기한 카드예요'

// failure: ApiError 또는 네트워크 오류 등. 그 밖의 것은 모두 일반 문구다.
export function moveFailureMessage(failure) {
  if (failure?.status === 404) return MOVE_NOT_FOUND
  if (failure?.status === 409 && failure.code === 'WATCH_GAVE_UP') return MOVE_GAVE_UP
  return MOVE_FAILED
}

// 카드 대화상자 (FR-PLAN-02.8). 불러오기 404는 다시 시도 없이 CHECKLIST_CARD_NOT_FOUND만 보인다.
export const CHECKLIST_LOAD_FAILED = '체크리스트를 불러오지 못했어요'
export const CHECKLIST_CARD_NOT_FOUND = '찾을 수 없는 카드예요'
// 체크 실패 → 그 항목 옆 문구. 404면 ITEM_NOT_FOUND, 그 밖(500·네트워크·기타)은 ITEM_SAVE_FAILED.
export const ITEM_NOT_FOUND = '찾을 수 없는 항목이에요'
export const ITEM_SAVE_FAILED = '저장하지 못했어요'

export function checkFailureMessage(failure) {
  return failure?.status === 404 ? ITEM_NOT_FOUND : ITEM_SAVE_FAILED
}
