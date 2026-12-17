// FR-PLAN-06.4 체크리스트에 담기의 고르기 · 담기 상태. 자격 검사(06.5)와 준비할 것 미리보기(06.6)가 같이 쓴다.
// - 고른 줄은 key → 제목으로 고른 순서대로 둔다. 걸러서 줄이 안 보여도 고른 것은 남는다.
// - 최대 20개. 20개를 고르면 고르지 않은 줄은 고를 수 없다 (canPick false).
// - submit: 0개이거나 요청 중이면 부르지 않는다. 성공하면 결과를 두고 고른 것을 푼다.
//   404 WATCH_NOT_FOUND는 찜이 풀린 것이라 watchLost를 켠다. 그 밖의 실패는 failed를 켜고 고른 것은 그대로 둔다.
// - 늦게 온 응답(reset 뒤)은 버린다.
// - FR-BID-03.25 이미 담김: addTaken(제목들)로 찜 체크리스트의 제목을 더한다. 담을 제목(toChecklistTitle)이 그중 하나와
//   글자 그대로 같은 줄은 isTaken이고 고를 수 없다 (이미 고른 것이면 뺀다). 담기에 성공하면 다시 받지 않고 보낸 제목을 더한다.
//   더하기만 하므로 담기보다 늦게 온 목록이 방금 담은 제목을 지우지 않는다. reset은 담긴 제목을 비우지 않는다
//   (찜 번호가 바뀔 때 부르는 쪽이 clearTaken으로 비운다).
import { computed, ref, shallowRef } from 'vue'

import { CHECKLIST_PICK_MAX, toChecklistTitle } from '@/utils/checklistPick'

/**
 * @param {(titles: string[]) => Promise<{added:number, skipped:number}>} add 담기 API (번호는 부르는 쪽이 묶는다)
 */
export function useChecklistPick(add) {
  const picked = shallowRef(new Map())
  const sending = ref(false)
  const result = shallowRef(null) // 마지막 성공 { added, skipped }
  const failed = ref(false)
  const watchLost = ref(false)
  const taken = shallowRef(new Set()) // 찜 체크리스트에 이미 있는 제목
  let seq = 0

  const count = computed(() => picked.value.size)
  const full = computed(() => count.value >= CHECKLIST_PICK_MAX)

  const isPicked = (key) => picked.value.has(key)
  const isTaken = (text) => taken.value.has(toChecklistTitle(text))

  function clearTaken() {
    taken.value = new Set()
  }

  function addTaken(titles) {
    taken.value = new Set([...taken.value, ...titles])
    const next = new Map([...picked.value].filter(([, title]) => !taken.value.has(title)))
    if (next.size !== picked.value.size) picked.value = next
  }
  const canPick = (key) => isPicked(key) || !full.value

  function toggle(key, text) {
    const next = new Map(picked.value)
    if (next.has(key)) next.delete(key)
    else if (!full.value) next.set(key, toChecklistTitle(text))
    else return
    picked.value = next
    result.value = null
  }

  async function submit() {
    if (sending.value || count.value === 0) return
    const mine = ++seq
    sending.value = true
    failed.value = false
    result.value = null
    try {
      const titles = [...picked.value.values()]
      const body = await add(titles)
      if (mine !== seq) return
      result.value = { added: body?.added ?? 0, skipped: body?.skipped ?? 0 }
      picked.value = new Map()
      addTaken(titles)
    } catch (error) {
      if (mine !== seq) return
      if (error?.status === 404 && error?.code === 'WATCH_NOT_FOUND') watchLost.value = true
      else failed.value = true
    } finally {
      if (mine === seq) sending.value = false
    }
  }

  // 찜 상태가 바뀌거나 대상이 바뀌면 처음 상태로 (진행 중 응답은 버린다)
  function reset() {
    seq += 1
    picked.value = new Map()
    sending.value = false
    result.value = null
    failed.value = false
    watchLost.value = false
  }

  return {
    count,
    full,
    sending,
    result,
    failed,
    watchLost,
    isPicked,
    isTaken,
    clearTaken,
    addTaken,
    canPick,
    toggle,
    submit,
    reset,
  }
}
