// 단계 옮기기 실패 → 카드 안 문구 (FR-PLAN-01.10). 07: 404 WATCH_NOT_FOUND, 409 WATCH_GAVE_UP.
export const MOVE_FAILED = '단계를 옮기지 못했습니다'
export const MOVE_NOT_FOUND = '찾을 수 없는 카드입니다'
export const MOVE_GAVE_UP = '포기한 카드입니다'

// failure: ApiError 또는 네트워크 오류 등. 그 밖의 것은 모두 일반 문구다.
export function moveFailureMessage(failure) {
  if (failure?.status === 404) return MOVE_NOT_FOUND
  if (failure?.status === 409 && failure.code === 'WATCH_GAVE_UP') return MOVE_GAVE_UP
  return MOVE_FAILED
}

// 카드 대화상자 (FR-PLAN-02.8). 불러오기 404는 다시 시도 없이 CHECKLIST_CARD_NOT_FOUND만 보인다.
export const CHECKLIST_LOAD_FAILED = '체크리스트를 불러오지 못했습니다'
export const CHECKLIST_CARD_NOT_FOUND = '찾을 수 없는 카드입니다'
// 체크 실패 → 그 항목 옆 문구. 404면 ITEM_NOT_FOUND, 그 밖(500·네트워크·기타)은 ITEM_SAVE_FAILED.
export const ITEM_NOT_FOUND = '찾을 수 없는 항목입니다'
export const ITEM_SAVE_FAILED = '저장하지 못했습니다'

export function checkFailureMessage(failure) {
  return failure?.status === 404 ? ITEM_NOT_FOUND : ITEM_SAVE_FAILED
}

// 체크리스트 항목 추가·삭제 (FR-PLAN-02.9). 추가 실패 404는 카드가 없다는 뜻이라 CHECKLIST_CARD_NOT_FOUND를 쓴다.
export const TITLE_EMPTY = '항목 이름을 입력해 주십시오'
export const TITLE_TOO_LONG = '100자까지 쓸 수 있습니다'
export const ITEM_ADD_FAILED = '항목을 추가하지 못했습니다'
export const ITEM_DELETE_FAILED = '삭제하지 못했습니다'

export function addFailureMessage(failure) {
  return failure?.status === 404 ? CHECKLIST_CARD_NOT_FOUND : ITEM_ADD_FAILED
}

// 삭제 실패 → 그 항목 옆 문구. 404면 ITEM_NOT_FOUND, 그 밖은 ITEM_DELETE_FAILED.
export function deleteFailureMessage(failure) {
  return failure?.status === 404 ? ITEM_NOT_FOUND : ITEM_DELETE_FAILED
}

// 보드 쪽 포기 실패 (FR-PLAN-01.11). 404면 GIVE_UP_NOT_FOUND, 그 밖(500·네트워크·기타)은 GIVE_UP_FAILED. 이미 포기된 카드는 200이라 실패가 아니다.
export const GIVE_UP_FAILED = '포기하지 못했습니다'
export const GIVE_UP_NOT_FOUND = '찾을 수 없는 카드입니다'

export function giveUpFailureMessage(failure) {
  return failure?.status === 404 ? GIVE_UP_NOT_FOUND : GIVE_UP_FAILED
}
