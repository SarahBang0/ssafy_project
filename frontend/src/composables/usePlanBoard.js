import { reactive, ref } from 'vue'
import { getBoard, giveUp as giveUpRequest, moveStage } from '@/api/plans'
import { giveUpFailureMessage, moveFailureMessage } from '@/utils/planMessage'

// FR-PLAN-01.9 보드 상태 (컴포저블). useWatchList와 같은 모양이다.
// load()로 보드(FR-PLAN-01.1)를 한 번 부르고 결과·로딩·에러 상태를 내준다. 라우터·화면에 기대지 않는다.
// - now는 부르기 시작할 때 한 번 만든다. 화면이 모든 카드에 이 값을 같이 내려준다.
// - 새로 부르기 시작하면 error만 비운다. 결과는 새 응답이 올 때까지 그대로 둔다.
// - move(card, stage) (FR-PLAN-01.10): 카드를 도착 칸 맨 위로 바로 옮기고 moveStage를 부른다. 실패하면 원래 칸의 원래 자리로 되돌리고
//   카드 안 문구(messages[watchId])를 남긴다. 성공해도 보드를 다시 부르지 않는다. 같은 카드가 요청 중이면 무시한다.
// - giveUp(card) (FR-PLAN-01.11): giveUp을 부르고 성공하면 카드를 items에서 뺀다 (낙관적 갱신 없음). 실패하면 카드는 그대로 두고 문구를 돌려준다.
//   돌려주는 값은 { ok: true } · { ok: false, message } · 무시했으면 null. 문구를 어디에 놓을지(카드 안·대화상자)는 부른 쪽이 정한다. 같은 카드가 요청 중이면 무시한다.
// - setChecklistCount·addChecklistDone (FR-PLAN-02.8): 카드 대화상자가 불러온 값·체크 증감을 그 카드의 n/m에 바로 반영한다 (정한 것 17번). 보드를 다시 부르지 않는다.
// - 요청이 겹치면 마지막으로 시작한 요청의 응답만 반영한다. 앞 요청의 성공·실패는 버린다.
export function usePlanBoard() {
  const loading = ref(false)
  const error = ref(null) // { code, message } 또는 null
  const items = ref([])
  const collectedAt = ref(null)
  const now = ref(new Date())
  const messages = ref({}) // watchId → 카드 안 실패 문구. 그 카드를 다시 옮기기 시작하면 지운다
  const moving = new Set() // 옮기는 요청이 진행 중인 watchId
  const givingUp = reactive(new Set()) // 포기 요청이 진행 중인 watchId (대화상자 버튼 loading이 읽는다)

  let started = false // retry용. load를 부른 적이 없으면 false
  let latestRequest = 0 // 요청마다 올리는 번호. 마지막 번호의 응답만 상태에 반영한다

  function load() {
    started = true
    const requestId = ++latestRequest
    now.value = new Date()
    loading.value = true
    error.value = null

    getBoard().then(
      (body) => {
        if (requestId !== latestRequest) return
        items.value = body.items
        collectedAt.value = body.collectedAt
        loading.value = false
      },
      (failure) => {
        if (requestId !== latestRequest) return
        error.value = { code: failure.code, message: failure.message }
        loading.value = false
      },
    )
  }

  // 한 번 더. 불러오는 중이거나 load를 부른 적이 없으면 아무것도 안 한다.
  function retry() {
    if (loading.value || !started) return
    load()
  }

  // 카드를 stage 칸으로 옮긴다. 같은 칸이거나 그 카드가 요청 중이면 아무것도 안 하고 null을 돌려준다.
  // FR-PLAN-01.13: 요청이 끝나면 { ok, from }을 돌려준다 (화면이 「되돌리기」 안내를 띄우고, 되돌리기 성공 뒤 닫는 데 쓴다). from은 옮기기 전 단계.
  function move(card, stage) {
    const watchId = card.watchId
    if (moving.has(watchId)) return null
    const current = items.value.find((item) => item.watchId === watchId)
    if (!current || current.stage === stage) return null

    const from = current.stage
    // 되돌릴 자리: 원래 칸에서 바로 뒤에 있던 카드 (없으면 칸 맨 뒤)
    const sameColumn = items.value.filter((item) => item.stage === from)
    const nextId = sameColumn[sameColumn.indexOf(current) + 1]?.watchId ?? null

    const rest = items.value.filter((item) => item.watchId !== watchId)
    const top = rest.findIndex((item) => item.stage === stage)
    rest.splice(top === -1 ? rest.length : top, 0, { ...current, stage })
    items.value = rest

    delete messages.value[watchId]
    moving.add(watchId)
    return moveStage(watchId, stage).then(
      () => {
        moving.delete(watchId)
        return { ok: true, from }
      },
      (failure) => {
        moving.delete(watchId)
        revert(watchId, from, nextId)
        messages.value[watchId] = moveFailureMessage(failure)
        return { ok: false, from }
      },
    )
  }

  // 카드를 포기한다. 성공하면 보드에서 빼고 카드 안 문구도 지운다. 시작할 때 그 카드의 옛 문구를 지운다.
  async function giveUp(card) {
    const watchId = card.watchId
    if (givingUp.has(watchId)) return null

    delete messages.value[watchId]
    givingUp.add(watchId)
    try {
      await giveUpRequest(watchId)
    } catch (failure) {
      return { ok: false, message: giveUpFailureMessage(failure) }
    } finally {
      givingUp.delete(watchId)
    }
    items.value = items.value.filter((item) => item.watchId !== watchId)
    delete messages.value[watchId]
    return { ok: true }
  }

  function revert(watchId, from, nextId) {
    const moved = items.value.find((item) => item.watchId === watchId)
    if (!moved) return
    const rest = items.value.filter((item) => item.watchId !== watchId)
    const next = rest.findIndex((item) => item.watchId === nextId && item.stage === from)
    rest.splice(next === -1 ? rest.length : next, 0, { ...moved, stage: from })
    items.value = rest
  }

  // 그 카드의 체크리스트 n/m을 값으로 맞춘다. 보드에 없는 카드면 아무것도 안 한다.
  function setChecklistCount(watchId, done, total) {
    const card = items.value.find((item) => item.watchId === watchId)
    if (!card) return
    card.checklistDone = done
    card.checklistTotal = total
  }

  // 그 카드의 완료 수를 delta(+1·-1)만큼 바꾼다. 결과는 0 이상 전체 수 이하로 자른다 (안전망).
  function addChecklistDone(watchId, delta) {
    const card = items.value.find((item) => item.watchId === watchId)
    if (card)
      card.checklistDone = Math.min(Math.max(card.checklistDone + delta, 0), card.checklistTotal)
  }

  // 그 카드의 전체 수를 deltaTotal, 완료 수를 deltaDone만큼 바꾼다 (FR-PLAN-02.9 항목 추가·삭제). 전체는 0 이상, 완료는 0 이상 전체 이하로 자른다 (안전망).
  function addChecklistTotal(watchId, deltaTotal, deltaDone) {
    const card = items.value.find((item) => item.watchId === watchId)
    if (!card) return
    card.checklistTotal = Math.max(card.checklistTotal + deltaTotal, 0)
    card.checklistDone = Math.min(Math.max(card.checklistDone + deltaDone, 0), card.checklistTotal)
  }

  return {
    loading,
    error,
    items,
    collectedAt,
    now,
    messages,
    givingUp,
    load,
    retry,
    move,
    giveUp,
    setChecklistCount,
    addChecklistDone,
    addChecklistTotal,
  }
}
