// FR-MYPAGE-01.10 (디자인 시안 v2): 입찰 관리(찜 · 보드 · 요약) 문구를 하십시오체로 바꿔(…어요 → …습니다) 기대 글자를 고침. 확인하는 동작은 그대로다.
import { beforeEach, describe, expect, it, vi } from 'vitest'
import { flushPromises } from '@vue/test-utils'

import ApiError from '@/api/ApiError'
import {
  addChecklistItem,
  deleteChecklistItem,
  getChecklist,
  updateChecklistItem,
} from '@/api/plans'
import { usePlanChecklist } from '@/composables/usePlanChecklist'

// FR-PLAN-02.9 항목 추가·삭제 상태 (체크리스트 2·3·5·6·7·8·9·10번). API는 목이다.
vi.mock('@/api/plans', () => ({
  getChecklist: vi.fn(),
  updateChecklistItem: vi.fn(),
  addChecklistItem: vi.fn(),
  deleteChecklistItem: vi.fn(),
}))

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
const created = (itemId, title) => ({ itemId, title, done: false, sortOrder: 9 })

let loads
let adds // addChecklistItem 호출마다 { watchId, title, ...deferred }
let deletes // deleteChecklistItem 호출마다 { itemId, ...deferred }
let onTotalChange
let onDoneChange
let checklist

beforeEach(() => {
  loads = []
  adds = []
  deletes = []
  onTotalChange = vi.fn()
  onDoneChange = vi.fn()
  checklist = usePlanChecklist({ onTotalChange, onDoneChange })
  vi.mocked(getChecklist).mockReset()
  vi.mocked(getChecklist).mockImplementation(() => {
    const pending = deferred()
    loads.push(pending)
    return pending.promise
  })
  vi.mocked(updateChecklistItem).mockReset()
  vi.mocked(updateChecklistItem).mockImplementation(() => new Promise(() => {}))
  vi.mocked(addChecklistItem).mockReset()
  vi.mocked(addChecklistItem).mockImplementation((watchId, title) => {
    const pending = deferred()
    adds.push({ watchId, title, ...pending })
    return pending.promise
  })
  vi.mocked(deleteChecklistItem).mockReset()
  vi.mocked(deleteChecklistItem).mockImplementation((itemId) => {
    const pending = deferred()
    deletes.push({ itemId, ...pending })
    return pending.promise
  })
})

async function openAndLoad(watchId = 7, items = ITEMS) {
  checklist.open(watchId)
  loads.at(-1).resolve({ items })
  await flushPromises()
}

describe('usePlanChecklist.add', () => {
  it('[2] 입력값을 그대로(공백을 지우지 않고) 보내고, 성공하면 맨 뒤에 붙이고 onTotalChange(watchId, +1, 0)을 알린다', async () => {
    await openAndLoad(7)

    const result = checklist.add('  새 항목  ')
    expect(addChecklistItem).toHaveBeenCalledWith(7, '  새 항목  ')
    adds[0].resolve(created(21, '새 항목'))

    expect(await result).toBe(true)
    expect(checklist.items.value.map((item) => item.itemId)).toEqual([11, 12, 21])
    expect(checklist.items.value[2].title).toBe('새 항목')
    expect(onTotalChange).toHaveBeenCalledWith(7, 1, 0)
    expect(checklist.adding.value).toBe(false)
  })

  it('[3] 요청 중에는 다시 불러도 요청 1개이고, 끝나면 다시 할 수 있다', async () => {
    await openAndLoad()

    checklist.add('a')
    expect(checklist.adding.value).toBe(true)
    const second = await checklist.add('a')

    expect(second).toBe(false)
    expect(addChecklistItem).toHaveBeenCalledTimes(1)

    adds[0].resolve(created(21, 'a'))
    await flushPromises()
    checklist.add('b')

    expect(addChecklistItem).toHaveBeenCalledTimes(2)
  })

  it.each([
    ['빈 글', '', '항목 이름을 입력해 주십시오'],
    ['공백만', ' 　\t ', '항목 이름을 입력해 주십시오'],
    ['101자', '가'.repeat(101), '100자까지 쓸 수 있습니다'],
    ['이모지 섞인 101 코드포인트', '😀'.repeat(101), '100자까지 쓸 수 있습니다'],
    ['앞뒤 공백 빼고 101자', ` ${'가'.repeat(101)} `, '100자까지 쓸 수 있습니다'],
  ])('[5] %s이면 요청 없이 안내만 남긴다', async (_name, text, message) => {
    await openAndLoad()

    const result = await checklist.add(text)

    expect(result).toBe(false)
    expect(addChecklistItem).not.toHaveBeenCalled()
    expect(checklist.addMessage.value).toBe(message)
    expect(checklist.adding.value).toBe(false)
  })

  it.each([
    ['100자', '가'.repeat(100)],
    ['이모지 섞인 100 코드포인트', '😀'.repeat(50) + '가'.repeat(50)],
    ['앞뒤 공백 포함 102자인데 뺀 뒤 100자', ` ${'가'.repeat(100)}　`],
  ])('[5] %s는 요청한다 (보낼 때도 그대로)', async (_name, text) => {
    await openAndLoad(7)

    checklist.add(text)

    expect(addChecklistItem).toHaveBeenCalledWith(7, text)
    expect(checklist.addMessage.value).toBe('')
  })

  it('[5] clearAddMessage는 안내를 지우고, 다시 검사를 통과하면 안내도 지운다', async () => {
    await openAndLoad()
    await checklist.add('')
    expect(checklist.addMessage.value).not.toBe('')

    checklist.clearAddMessage()
    expect(checklist.addMessage.value).toBe('')

    await checklist.add('')
    checklist.add('ok')
    expect(checklist.addMessage.value).toBe('')
  })

  it.each([
    [404, '찾을 수 없는 카드입니다'],
    [500, '항목을 추가하지 못했습니다'],
    [400, '항목을 추가하지 못했습니다'],
    [undefined, '항목을 추가하지 못했습니다'],
  ])('[6] 실패(status %s)하면 목록·카드 값은 그대로이고 문구가 남는다', async (status, message) => {
    await openAndLoad()

    const result = checklist.add('새 항목')
    adds[0].reject(status ? apiError(status) : new Error('network'))

    expect(await result).toBe(false)
    expect(checklist.items.value).toHaveLength(2)
    expect(onTotalChange).not.toHaveBeenCalled()
    expect(checklist.addMessage.value).toBe(message)
    expect(checklist.adding.value).toBe(false)
  })

  it('[10] 같은 제목을 두 번 추가하면 두 항목이다', async () => {
    await openAndLoad()

    checklist.add('투찰')
    adds[0].resolve(created(21, '투찰'))
    await flushPromises()
    checklist.add('투찰')
    adds[1].resolve(created(22, '투찰'))
    await flushPromises()

    expect(checklist.items.value.filter((item) => item.title === '투찰')).toHaveLength(2)
    expect(onTotalChange).toHaveBeenCalledTimes(2)
  })

  it('[9] 다른 카드를 연 뒤 끝난 성공도 처음 카드 n/m은 올리고, 새 목록은 건드리지 않는다', async () => {
    await openAndLoad(7)
    checklist.add('새 항목')
    await openAndLoad(8, [ITEMS[0]])
    // 8번 카드의 불러오기는 8번 카드만 맞춘다. 7번 카드는 맞춘 적 있는 번호(첫 불러오기)보다 뒤가 아니다.

    adds[0].resolve(created(21, '새 항목'))
    await flushPromises()

    expect(onTotalChange).toHaveBeenCalledWith(7, 1, 0)
    expect(checklist.items.value.map((item) => item.itemId)).toEqual([11])
    expect(checklist.adding.value).toBe(false)
  })

  it('[9] 추가를 시작한 뒤 같은 카드의 불러오기가 성공해 n/m을 다시 맞췄다면 카드 값은 또 올리지 않는다', async () => {
    await openAndLoad(7)
    checklist.add('새 항목')
    await openAndLoad(7)

    adds[0].resolve(created(21, '새 항목'))
    await flushPromises()

    expect(onTotalChange).not.toHaveBeenCalled()
    expect(checklist.items.value).toHaveLength(2)
  })

  it('[9] 같은 카드를 다시 열었어도 불러오기가 아직 안 끝났으면 카드 값은 올린다', async () => {
    await openAndLoad(7)
    checklist.add('새 항목')
    checklist.open(7)

    adds[0].resolve(created(21, '새 항목'))
    await flushPromises()

    expect(onTotalChange).toHaveBeenCalledWith(7, 1, 0)
  })
})

describe('usePlanChecklist.remove', () => {
  it('[7] 확인 없이 deleteChecklistItem을 부르고, 성공하면 항목이 사라진다', async () => {
    await openAndLoad(7)

    checklist.remove(12)
    expect(deleteChecklistItem).toHaveBeenCalledWith(12)
    expect(checklist.items.value).toHaveLength(2)
    deletes[0].resolve(null)
    await flushPromises()

    expect(checklist.items.value.map((item) => item.itemId)).toEqual([11])
    expect(checklist.isPending(12)).toBe(false)
  })

  it('[9] 안 한 항목을 지우면 전체만 −1, 완료 항목을 지우면 완료도 −1로 알린다', async () => {
    await openAndLoad(7)

    checklist.remove(12)
    deletes[0].resolve(null)
    await flushPromises()
    expect(onTotalChange).toHaveBeenLastCalledWith(7, -1, 0)

    checklist.remove(11)
    deletes[1].resolve(null)
    await flushPromises()
    expect(onTotalChange).toHaveBeenLastCalledWith(7, -1, -1)
    expect(checklist.items.value).toEqual([])
  })

  it('[8] 같은 항목이 삭제 중이면 다시 눌러도, 체크해도 무시한다', async () => {
    await openAndLoad()
    checklist.remove(12)

    checklist.remove(12)
    checklist.toggle(12, true)

    expect(deleteChecklistItem).toHaveBeenCalledTimes(1)
    expect(updateChecklistItem).not.toHaveBeenCalled()
  })

  it('[8] 체크 요청 중인 항목은 삭제를 누르면 무시한다 (pending 공유)', async () => {
    await openAndLoad()
    checklist.toggle(12, true)

    checklist.remove(12)

    expect(deleteChecklistItem).not.toHaveBeenCalled()
  })

  it.each([
    [404, '찾을 수 없는 항목입니다'],
    [500, '삭제하지 못했습니다'],
    [undefined, '삭제하지 못했습니다'],
  ])(
    '[8] 실패(status %s)하면 항목 그대로 + 그 항목 문구, 카드 값은 그대로',
    async (status, message) => {
      await openAndLoad()

      checklist.remove(12)
      deletes[0].reject(status ? apiError(status) : new Error('network'))
      await flushPromises()

      expect(checklist.items.value).toHaveLength(2)
      expect(checklist.messages.value).toEqual({ 12: message })
      expect(onTotalChange).not.toHaveBeenCalled()
      expect(checklist.isPending(12)).toBe(false)
    },
  )

  it('[8] 실패 뒤 다시 누르면 문구를 지우고 다시 시도한다', async () => {
    await openAndLoad()
    checklist.remove(12)
    deletes[0].reject(apiError(500))
    await flushPromises()

    checklist.remove(12)

    expect(checklist.messages.value).toEqual({})
    expect(deleteChecklistItem).toHaveBeenCalledTimes(2)
  })

  it('[9] 다른 카드를 연 뒤 끝난 삭제 성공도 처음 카드 n/m은 줄이고, 새 목록은 건드리지 않는다', async () => {
    await openAndLoad(7)
    checklist.remove(11)
    await openAndLoad(8, [{ itemId: 11, title: '다른 카드', done: false, sortOrder: 0 }])

    deletes[0].resolve(null)
    await flushPromises()

    expect(onTotalChange).toHaveBeenCalledWith(7, -1, -1)
    expect(checklist.items.value.map((item) => item.itemId)).toEqual([11])
  })

  it('[9] 삭제를 시작한 뒤 같은 카드의 불러오기가 n/m을 다시 맞췄다면 카드 값은 또 줄이지 않는다', async () => {
    await openAndLoad(7)
    checklist.remove(11)
    await openAndLoad(7)

    deletes[0].resolve(null)
    await flushPromises()

    expect(onTotalChange).not.toHaveBeenCalled()
  })

  it('[9] 다른 카드를 연 뒤 끝난 삭제 실패는 새 목록의 문구를 건드리지 않는다', async () => {
    await openAndLoad(7)
    checklist.remove(11)
    await openAndLoad(8)

    deletes[0].reject(apiError(500))
    await flushPromises()

    expect(checklist.messages.value).toEqual({})
  })
})
