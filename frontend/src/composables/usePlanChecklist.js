import { ref } from 'vue'
import { getChecklist, updateChecklistItem } from '@/api/plans'
import { checkFailureMessage } from '@/utils/planMessage'

// FR-PLAN-02.8 카드 대화상자의 체크리스트 상태 (컴포저블). 라우터·화면에 기대지 않는다.
// - open(watchId): 열 때마다 getChecklist를 부른다. 불러오면 onCounts(watchId, done, total)로 보드 카드의 n/m을 맞춘다 (정한 것 17번).
//   요청이 겹치면 마지막으로 시작한 요청의 응답만 반영한다. 새로 열면 항목·오류·항목별 문구를 비운다.
// - retry(): 불러오기를 다시 부른다. 불러오는 중이거나 연 적이 없으면 아무것도 안 한다.
// - toggle(itemId, done): 바로 바꾸고 onDoneChange(watchId, ±1)로 카드 n/m도 같이 바꾼 뒤 updateChecklistItem을 부른다.
//   실패하면 항목과 카드 값을 되돌리고 그 항목 문구를 남긴다. 성공해도 다시 부르지 않는다. 같은 항목이 요청 중이면 무시한다.
//   대화상자가 닫힌 뒤 끝난 실패도 카드 값은 되돌린다 (항목은 같은 번에 불러온 것일 때만 되돌린다).
//   단, 체크를 시작한 뒤 같은 카드의 불러오기가 성공해 n/m을 서버값으로 다시 맞췄다면 되돌리지 않는다 (서버값이 이미 맞다. 또 빼면 0/4가 -1/4가 된다).
export function usePlanChecklist({ onCounts = () => {}, onDoneChange = () => {} } = {}) {
  const items = ref([]) // { itemId, title, done, sortOrder }. 서버 순서 그대로
  const loading = ref(false)
  const error = ref(null) // { code, message, status } 또는 null
  const messages = ref({}) // itemId → 그 항목 옆 실패 문구. 그 항목을 다시 누르면 지운다
  const pending = new Set() // 체크 요청이 진행 중인 itemId

  let currentWatchId = null // retry용. open을 부른 적이 없으면 null
  let latestLoad = 0 // 불러올 때마다 올리는 번호. 마지막 번호의 응답만 반영한다
  const countedLoad = new Map() // watchId → 그 카드의 n/m을 마지막으로 맞춘(onCounts를 부른) 불러오기 번호

  function open(watchId) {
    currentWatchId = watchId
    const loadId = ++latestLoad
    items.value = []
    messages.value = {}
    error.value = null
    loading.value = true

    getChecklist(watchId).then(
      (body) => {
        if (loadId !== latestLoad) return
        items.value = body.items
        loading.value = false
        countedLoad.set(watchId, loadId)
        onCounts(watchId, body.items.filter((item) => item.done).length, body.items.length)
      },
      (failure) => {
        if (loadId !== latestLoad) return
        error.value = { code: failure?.code, message: failure?.message, status: failure?.status }
        loading.value = false
      },
    )
  }

  function retry() {
    if (loading.value || currentWatchId === null) return
    open(currentWatchId)
  }

  function setDone(itemId, done) {
    items.value = items.value.map((item) => (item.itemId === itemId ? { ...item, done } : item))
  }

  function toggle(itemId, done) {
    if (pending.has(itemId)) return
    const item = items.value.find((entry) => entry.itemId === itemId)
    if (!item || item.done === done) return

    const watchId = currentWatchId
    const loadId = latestLoad
    const delta = done ? 1 : -1

    delete messages.value[itemId]
    setDone(itemId, done)
    onDoneChange(watchId, delta)
    pending.add(itemId)
    updateChecklistItem(itemId, { done }).then(
      () => {
        pending.delete(itemId)
      },
      (failure) => {
        pending.delete(itemId)
        if ((countedLoad.get(watchId) ?? 0) <= loadId) onDoneChange(watchId, -delta)
        if (loadId !== latestLoad) return
        setDone(itemId, !done)
        messages.value[itemId] = checkFailureMessage(failure)
      },
    )
  }

  function isPending(itemId) {
    return pending.has(itemId)
  }

  return { items, loading, error, messages, open, retry, toggle, isPending }
}
