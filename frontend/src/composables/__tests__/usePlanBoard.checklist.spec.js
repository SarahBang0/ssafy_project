import { beforeEach, describe, expect, it, vi } from 'vitest'
import { flushPromises } from '@vue/test-utils'

import { getBoard } from '@/api/plans'
import { usePlanBoard } from '@/composables/usePlanBoard'

// FR-PLAN-02.8 보드 카드 n/m 갱신 (체크리스트 4·5번). getBoard는 목이다.
vi.mock('@/api/plans', () => ({ getBoard: vi.fn(), moveStage: vi.fn() }))

const planCard = (id) => ({
  watchId: id,
  stage: 'PREP',
  targetType: 'BID',
  title: `카드 ${id}`,
  checklistDone: 1,
  checklistTotal: 4,
})

let board

beforeEach(async () => {
  vi.mocked(getBoard).mockReset()
  vi.mocked(getBoard).mockResolvedValue({ items: [planCard(1), planCard(2)], collectedAt: null })
  board = usePlanBoard()
  board.load()
  await flushPromises()
})

describe('usePlanBoard 체크리스트 n/m', () => {
  it('[4] setChecklistCount는 그 카드의 완료·전체 수만 바꾼다', () => {
    board.setChecklistCount(1, 3, 5)

    expect(board.items.value[0]).toMatchObject({ checklistDone: 3, checklistTotal: 5 })
    expect(board.items.value[1]).toMatchObject({ checklistDone: 1, checklistTotal: 4 })
  })

  it('[5] addChecklistDone은 그 카드의 완료 수를 증감한다', () => {
    board.addChecklistDone(2, 1)
    board.addChecklistDone(2, 1)
    board.addChecklistDone(2, -1)

    expect(board.items.value[1].checklistDone).toBe(2)
    expect(board.items.value[0].checklistDone).toBe(1)
  })

  it('[4] 보드에 없는 카드면 아무 일도 없다', () => {
    board.setChecklistCount(99, 3, 5)
    board.addChecklistDone(99, 1)

    expect(board.items.value.map((card) => card.checklistDone)).toEqual([1, 1])
  })

  it('[6] addChecklistDone은 0 밑이나 전체 수 위로 가지 않는다', () => {
    board.addChecklistDone(1, -1)
    board.addChecklistDone(1, -1)
    expect(board.items.value[0].checklistDone).toBe(0)

    board.setChecklistCount(2, 4, 4)
    board.addChecklistDone(2, 1)
    expect(board.items.value[1].checklistDone).toBe(4)
  })

  it('[9] addChecklistTotal은 그 카드의 전체·완료 수를 같이 증감한다 (FR-PLAN-02.9)', () => {
    board.addChecklistTotal(1, 1, 0)
    expect(board.items.value[0]).toMatchObject({ checklistDone: 1, checklistTotal: 5 })

    board.addChecklistTotal(1, -1, -1)
    expect(board.items.value[0]).toMatchObject({ checklistDone: 0, checklistTotal: 4 })
    expect(board.items.value[1]).toMatchObject({ checklistDone: 1, checklistTotal: 4 })
  })

  it('[9] addChecklistTotal은 보드에 없는 카드면 아무 일도 없고, 전체는 0 밑, 완료는 0 밑·전체 위로 가지 않는다', () => {
    board.addChecklistTotal(99, 1, 1)
    expect(board.items.value.map((card) => card.checklistTotal)).toEqual([4, 4])

    board.setChecklistCount(1, 1, 1)
    board.addChecklistTotal(1, -1, 0)
    expect(board.items.value[0]).toMatchObject({ checklistDone: 0, checklistTotal: 0 })
    board.addChecklistTotal(1, -1, -1)
    expect(board.items.value[0]).toMatchObject({ checklistDone: 0, checklistTotal: 0 })
  })
})
