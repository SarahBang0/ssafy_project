// FR-MYPAGE-01.10 (디자인 시안 v2): 입찰 관리(찜 · 보드 · 요약) 문구를 하십시오체로 바꿔(…어요 → …습니다) 기대 글자를 고침. 확인하는 동작은 그대로다.
import { beforeEach, describe, expect, it, vi } from 'vitest'
import { flushPromises } from '@vue/test-utils'

import ApiError from '@/api/ApiError'
import { getBoard, moveStage } from '@/api/plans'
import { usePlanBoard } from '../usePlanBoard.js'

// FR-PLAN-01.10 카드 옮기기 (체크리스트 1~5번). getBoard·moveStage는 목이고 deferred로 성공·실패 시점을 정한다.
vi.mock('@/api/plans', () => ({ getBoard: vi.fn(), moveStage: vi.fn() }))

let moves // moveStage 호출 순서대로 { watchId, stage, resolve, reject }

const card = (id, stage) => ({ watchId: id, stage, title: `카드 ${id}` })
// 서버 순서: 칸을 가로질러 섞여 있다. PREP = 1·2·3, NOTICE = 4, BID = 5·6
const ITEMS = [
  card(1, 'PREP'),
  card(4, 'NOTICE'),
  card(2, 'PREP'),
  card(5, 'BID'),
  card(3, 'PREP'),
  card(6, 'BID'),
]

beforeEach(() => {
  moves = []
  getBoard.mockReset()
  getBoard.mockResolvedValue({ items: ITEMS.map((c) => ({ ...c })), collectedAt: null })
  moveStage.mockReset()
  moveStage.mockImplementation(
    (watchId, stage) =>
      new Promise((resolve, reject) => {
        moves.push({ watchId, stage, resolve, reject })
      }),
  )
})

async function loaded() {
  const state = usePlanBoard()
  state.load()
  await flushPromises()
  return state
}

const ids = (state, stage) =>
  state.items.value.filter((c) => c.stage === stage).map((c) => c.watchId)
const byId = (state, id) => state.items.value.find((c) => c.watchId === id)
const apiError = (status, code) => new ApiError({ code, message: '서버 메시지', status })

async function succeed(index) {
  moves[index].resolve({ watchId: moves[index].watchId, stage: moves[index].stage })
  await flushPromises()
}
async function fail(index, error) {
  moves[index].reject(error)
  await flushPromises()
}

describe('usePlanBoard.move (FR-PLAN-01.10)', () => {
  // FR-PLAN-01.13: 화면이 「되돌리기」 안내를 띄우려고 move가 끝난 뒤 { ok, from }을 돌려준다 (무시한 요청은 null)
  it('[1] 성공하면 { ok: true, from: 옮기기 전 단계 }, 실패하면 { ok: false, from }, 무시한 요청은 null을 돌려준다', async () => {
    const state = await loaded()

    const done = state.move(byId(state, 2), 'BID')
    expect(state.move(byId(state, 2), 'NOTICE')).toBeNull()
    expect(state.move(byId(state, 1), 'PREP')).toBeNull()
    await succeed(0)
    await expect(done).resolves.toEqual({ ok: true, from: 'PREP' })

    const failed = state.move(byId(state, 3), 'RESULT')
    await fail(1, apiError(500, 'INTERNAL_ERROR'))
    await expect(failed).resolves.toEqual({ ok: false, from: 'PREP' })
  })

  it('[1] 다른 칸으로 옮기면 도착 칸 맨 위로 바로 가고 moveStage(watchId, stage)를 부른다', async () => {
    const state = await loaded()

    state.move(byId(state, 2), 'BID')

    expect(moveStage).toHaveBeenCalledTimes(1)
    expect(moveStage).toHaveBeenCalledWith(2, 'BID')
    expect(byId(state, 2).stage).toBe('BID')
    expect(ids(state, 'BID')).toEqual([2, 5, 6])
    expect(ids(state, 'PREP')).toEqual([1, 3])
  })

  it('[1] 카드가 없던 빈 칸으로도 옮긴다', async () => {
    const state = await loaded()

    state.move(byId(state, 1), 'RESULT')

    expect(ids(state, 'RESULT')).toEqual([1])
    expect(moveStage).toHaveBeenCalledWith(1, 'RESULT')
  })

  it('[1] 같은 칸이면 요청도 위치 변화도 없다', async () => {
    const state = await loaded()
    const before = state.items.value.map((c) => c.watchId)

    state.move(byId(state, 2), 'PREP')

    expect(moveStage).not.toHaveBeenCalled()
    expect(state.items.value.map((c) => c.watchId)).toEqual(before)
  })

  it('[2] 성공해도 보드를 다시 부르지 않고 칸 건수만 바뀐 채 그대로다', async () => {
    const state = await loaded()
    expect(getBoard).toHaveBeenCalledTimes(1)

    state.move(byId(state, 2), 'BID')
    expect(ids(state, 'PREP')).toHaveLength(2)
    expect(ids(state, 'BID')).toHaveLength(3)
    await succeed(0)

    expect(getBoard).toHaveBeenCalledTimes(1)
    expect(ids(state, 'PREP')).toEqual([1, 3])
    expect(ids(state, 'BID')).toEqual([2, 5, 6])
    expect(state.messages.value[2]).toBeUndefined()
  })

  it('[3] 실패하면 원래 칸에서 바로 뒤에 있던 카드 앞으로, 원래 stage로 돌아가고 건수가 복원된다', async () => {
    const state = await loaded()

    state.move(byId(state, 2), 'BID')
    await fail(0, apiError(500, 'INTERNAL_ERROR'))

    expect(ids(state, 'PREP')).toEqual([1, 2, 3])
    expect(ids(state, 'BID')).toEqual([5, 6])
    expect(byId(state, 2).stage).toBe('PREP')
  })

  it('[3] 원래 칸 맨 뒤였던 카드는 실패하면 맨 뒤로 돌아간다', async () => {
    const state = await loaded()

    state.move(byId(state, 3), 'NOTICE')
    expect(ids(state, 'NOTICE')).toEqual([3, 4])
    await fail(0, new Error('Network Error'))

    expect(ids(state, 'PREP')).toEqual([1, 2, 3])
    expect(ids(state, 'NOTICE')).toEqual([4])
  })

  it('[3] 뒤에 있던 카드가 그새 다른 칸으로 옮겨졌으면 원래 칸 맨 뒤로 돌아간다', async () => {
    const state = await loaded()

    state.move(byId(state, 2), 'BID') // 2 뒤에는 3이 있었다
    state.move(byId(state, 3), 'NOTICE') // 3이 그새 다른 칸으로
    await succeed(1)
    await fail(0, apiError(500, 'INTERNAL_ERROR'))

    expect(ids(state, 'PREP')).toEqual([1, 2])
    expect(ids(state, 'NOTICE')).toEqual([3, 4])
    expect(ids(state, 'BID')).toEqual([5, 6])
  })

  it.each([
    ['404', apiError(404, 'WATCH_NOT_FOUND'), '찾을 수 없는 카드입니다'],
    ['409 WATCH_GAVE_UP', apiError(409, 'WATCH_GAVE_UP'), '포기한 카드입니다'],
    ['500', apiError(500, 'INTERNAL_ERROR'), '단계를 옮기지 못했습니다'],
    ['다른 코드의 409', apiError(409, 'OTHER'), '단계를 옮기지 못했습니다'],
    ['네트워크 오류', new Error('Network Error'), '단계를 옮기지 못했습니다'],
  ])('[4] %s 실패는 그 카드의 message를 「%s」로 한다', async (_name, failure, text) => {
    const state = await loaded()

    state.move(byId(state, 2), 'BID')
    expect(state.messages.value[2]).toBeUndefined()
    await fail(0, failure)

    expect(state.messages.value[2]).toBe(text)
  })

  it('[4] 그 카드를 다시 옮기기 시작하면 문구가 사라지고, 다른 카드 문구는 그대로다', async () => {
    const state = await loaded()
    state.move(byId(state, 2), 'BID')
    state.move(byId(state, 4), 'BID')
    await fail(0, apiError(404, 'WATCH_NOT_FOUND'))
    await fail(1, apiError(500, 'INTERNAL_ERROR'))
    expect(state.messages.value).toEqual({
      2: '찾을 수 없는 카드입니다',
      4: '단계를 옮기지 못했습니다',
    })

    state.move(byId(state, 2), 'NOTICE')

    expect(state.messages.value[2]).toBeUndefined()
    expect(state.messages.value[4]).toBe('단계를 옮기지 못했습니다')
  })

  it('[5] 같은 카드가 요청 중이면 move를 무시한다 (요청·위치 변화 없음)', async () => {
    const state = await loaded()
    state.move(byId(state, 2), 'BID')
    const before = state.items.value.map((c) => `${c.watchId}:${c.stage}`)

    state.move(byId(state, 2), 'NOTICE')
    state.move(byId(state, 2), 'PREP')

    expect(moveStage).toHaveBeenCalledTimes(1)
    expect(state.items.value.map((c) => `${c.watchId}:${c.stage}`)).toEqual(before)
  })

  it('[5] 요청이 끝나면 같은 카드를 다시 옮길 수 있다', async () => {
    const state = await loaded()
    state.move(byId(state, 2), 'BID')
    await succeed(0)

    state.move(byId(state, 2), 'NOTICE')

    expect(moveStage).toHaveBeenCalledTimes(2)
    expect(moveStage).toHaveBeenLastCalledWith(2, 'NOTICE')
  })

  it('[5] 다른 카드는 동시에 옮길 수 있다', async () => {
    const state = await loaded()

    state.move(byId(state, 2), 'BID')
    state.move(byId(state, 4), 'BID')

    expect(moveStage).toHaveBeenCalledTimes(2)
    expect(ids(state, 'BID')).toEqual([4, 2, 5, 6])
  })
})
