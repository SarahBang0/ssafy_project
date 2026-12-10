// FR-MYPAGE-01.10 (디자인 시안 v2): 입찰 관리(찜 · 보드 · 요약) 문구를 하십시오체로 바꿔(…어요 → …습니다) 기대 글자를 고침. 확인하는 동작은 그대로다.
import { beforeEach, describe, expect, it, vi } from 'vitest'
import { flushPromises } from '@vue/test-utils'

import ApiError from '@/api/ApiError'
import { getChecklist, updateChecklistItem } from '@/api/plans'
import { usePlanChecklist } from '@/composables/usePlanChecklist'

// FR-PLAN-02.8 카드 대화상자 상태 (체크리스트 3·4·5·6·7번). API는 목이다.
vi.mock('@/api/plans', () => ({ getChecklist: vi.fn(), updateChecklistItem: vi.fn() }))

function deferred() {
  let resolve
  let reject
  const promise = new Promise((res, rej) => {
    resolve = res
    reject = rej
  })
  return { promise, resolve, reject }
}

const ITEMS = [
  { itemId: 11, title: '서류 확인', done: true, sortOrder: 0 },
  { itemId: 12, title: '제안서', done: false, sortOrder: 1 },
]
const apiError = (status = 500) => new ApiError({ code: 'X', message: '오류', status })

let loads
let updates
let onCounts
let onDoneChange
let checklist

beforeEach(() => {
  loads = []
  updates = []
  onCounts = vi.fn()
  onDoneChange = vi.fn()
  checklist = usePlanChecklist({ onCounts, onDoneChange })
  vi.mocked(getChecklist).mockReset()
  vi.mocked(getChecklist).mockImplementation(() => {
    const pending = deferred()
    loads.push(pending)
    return pending.promise
  })
  vi.mocked(updateChecklistItem).mockReset()
  vi.mocked(updateChecklistItem).mockImplementation(() => {
    const pending = deferred()
    updates.push(pending)
    return pending.promise
  })
})

async function openAndLoad(watchId = 7) {
  checklist.open(watchId)
  loads.at(-1).resolve({ items: ITEMS })
  await flushPromises()
}

describe('usePlanChecklist 불러오기', () => {
  it('[3] open하면 로딩이고, 응답이 오면 항목이 서버 순서 그대로 들어온다', async () => {
    checklist.open(7)
    expect(checklist.loading.value).toBe(true)
    expect(getChecklist).toHaveBeenCalledWith(7)

    loads[0].resolve({ items: ITEMS })
    await flushPromises()

    expect(checklist.loading.value).toBe(false)
    expect(checklist.items.value.map((item) => item.itemId)).toEqual([11, 12])
  })

  it('[4] 불러오면 완료 수·전체 수로 onCounts를 부른다', async () => {
    await openAndLoad(7)

    expect(onCounts).toHaveBeenCalledWith(7, 1, 2)
  })

  it('[3] 실패하면 error에 status가 들어가고 onCounts는 부르지 않는다', async () => {
    checklist.open(7)
    loads[0].reject(apiError(404))
    await flushPromises()

    expect(checklist.error.value.status).toBe(404)
    expect(checklist.loading.value).toBe(false)
    expect(onCounts).not.toHaveBeenCalled()
  })

  it('[3] retry는 같은 카드를 다시 부르고, 불러오는 중이거나 연 적이 없으면 아무것도 안 한다', async () => {
    checklist.retry()
    expect(getChecklist).not.toHaveBeenCalled()

    checklist.open(7)
    checklist.retry()
    expect(getChecklist).toHaveBeenCalledTimes(1)

    loads[0].reject(apiError(500))
    await flushPromises()
    checklist.retry()

    expect(getChecklist).toHaveBeenCalledTimes(2)
    expect(getChecklist).toHaveBeenLastCalledWith(7)
    expect(checklist.error.value).toBeNull()
  })

  it('[3] 요청이 겹치면 마지막으로 시작한 요청의 응답만 반영한다', async () => {
    checklist.open(7)
    checklist.open(8)

    loads[0].resolve({ items: ITEMS })
    await flushPromises()
    expect(checklist.items.value).toEqual([])
    expect(onCounts).not.toHaveBeenCalled()

    loads[1].resolve({ items: [ITEMS[0]] })
    await flushPromises()
    expect(checklist.items.value).toHaveLength(1)
    expect(onCounts).toHaveBeenCalledWith(8, 1, 1)
  })
})

describe('usePlanChecklist 체크', () => {
  it('[5] toggle은 바로 바꾸고 onDoneChange(watchId, +1)을 알리며 updateChecklistItem을 부른다', async () => {
    await openAndLoad(7)

    checklist.toggle(12, true)

    expect(checklist.items.value[1].done).toBe(true)
    expect(onDoneChange).toHaveBeenCalledWith(7, 1)
    expect(updateChecklistItem).toHaveBeenCalledWith(12, { done: true })
  })

  it('[5] 이미 그 값이면(done이 같으면) 아무것도 안 한다', async () => {
    await openAndLoad()

    checklist.toggle(11, true)

    expect(updateChecklistItem).not.toHaveBeenCalled()
    expect(onDoneChange).not.toHaveBeenCalled()
  })

  it('[6] 실패하면 항목과 카드 값을 되돌리고 그 항목 문구를 남긴다', async () => {
    await openAndLoad(7)
    checklist.toggle(12, true)

    updates[0].reject(apiError(404))
    await flushPromises()

    expect(checklist.items.value[1].done).toBe(false)
    expect(onDoneChange).toHaveBeenLastCalledWith(7, -1)
    expect(checklist.messages.value).toEqual({ 12: '찾을 수 없는 항목입니다' })
  })

  it('[6] 다른 카드를 새로 연 뒤에 끝난 실패도 처음 카드의 값은 되돌리고, 새 항목은 건드리지 않는다', async () => {
    await openAndLoad(7)
    checklist.toggle(12, true)
    await openAndLoad(8)

    updates[0].reject(apiError(500))
    await flushPromises()

    expect(onDoneChange).toHaveBeenLastCalledWith(7, -1)
    expect(checklist.items.value[1].done).toBe(false)
    expect(checklist.messages.value).toEqual({})
  })

  it('[7] 요청 중인 항목은 무시하고, 끝나면 다시 누를 수 있다', async () => {
    await openAndLoad()
    checklist.toggle(12, true)

    checklist.toggle(12, false)
    expect(updateChecklistItem).toHaveBeenCalledTimes(1)
    expect(checklist.isPending(12)).toBe(true)

    updates[0].resolve({})
    await flushPromises()
    expect(checklist.isPending(12)).toBe(false)
    checklist.toggle(12, false)

    expect(updateChecklistItem).toHaveBeenCalledTimes(2)
  })

  it('[6] 체크 요청 중 같은 카드를 다시 열어 불러오기가 성공했으면, 뒤늦은 실패도 카드 값을 또 되돌리지 않는다', async () => {
    await openAndLoad(7)
    checklist.toggle(12, true)
    onDoneChange.mockClear()
    await openAndLoad(7)

    updates[0].reject(apiError(500))
    await flushPromises()

    expect(onDoneChange).not.toHaveBeenCalled()
  })

  it('[6] 같은 카드를 다시 열었어도 불러오기가 아직 안 끝났으면 실패 때 카드 값을 되돌린다', async () => {
    await openAndLoad(7)
    checklist.toggle(12, true)
    checklist.open(7)

    updates[0].reject(apiError(500))
    await flushPromises()

    expect(onDoneChange).toHaveBeenLastCalledWith(7, -1)
  })

  it('[6] 다시 연 불러오기가 실패했으면 실패 때 카드 값을 되돌린다', async () => {
    await openAndLoad(7)
    checklist.toggle(12, true)
    checklist.open(7)
    loads.at(-1).reject(apiError(500))
    await flushPromises()

    updates[0].reject(apiError(500))
    await flushPromises()

    expect(onDoneChange).toHaveBeenLastCalledWith(7, -1)
  })
})
