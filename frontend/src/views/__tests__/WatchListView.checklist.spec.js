import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest'
import { flushPromises, mount } from '@vue/test-utils'
import { h } from 'vue'
import { RouterView, createMemoryHistory, createRouter } from 'vue-router'

import ApiError from '@/api/ApiError'
import { getBoard, getChecklist, giveUp, updateChecklistItem } from '@/api/plans'
import { getWatches } from '@/api/watches'
import ConfirmDialog from '@/components/ConfirmDialog.vue'
import PlanCardDialog from '@/components/plan/PlanCardDialog.vue'
import { stubVisualViewport } from '@/components/watch/__tests__/watchTestHelpers'
import { giveUpFailureMessage } from '@/utils/planMessage'
import WatchListView from '@/views/WatchListView.vue'

// FR-MYPAGE-01.35 [26] 찜한 공고 카드에서 체크리스트 창(PlanCardDialog) 열기.
// 창 안 동작(추가 · 삭제 · 오류)은 PlanCardDialog.spec.js가 보고, 여기서는 카드 · 목록과 이어졌는지만 본다.
vi.mock('@/api/watches', () => ({ getWatches: vi.fn(), getWatchCounts: vi.fn() }))
vi.mock('@/api/plans', () => ({
  getBoard: vi.fn(),
  getChecklist: vi.fn(),
  updateChecklistItem: vi.fn(),
  giveUp: vi.fn(),
}))

const closeAt = '2099-12-05T17:00:00+09:00'
const WATCHES = {
  items: [
    {
      watchId: 1,
      targetType: 'BID',
      bid: { bidNoticeNo: 'R26BK01', title: '찜한 공고 1', demandAgencyName: '기관', closeAt },
      preSpec: null,
      memo: null,
      stage: 'NOTICE',
      gaveUpAt: null,
      closeAt,
      closed: false,
      canceled: false,
      fromPreSpec: false,
    },
  ],
  page: 1,
  size: 8,
  totalCount: 1,
  counts: { all: 1, active: 1, closed: 0, stopped: 0 },
  collectedAt: null,
}
const board = () => ({
  items: [
    {
      watchId: 1,
      stage: 'NOTICE',
      targetType: 'BID',
      bidNoticeNo: 'R26BK01',
      preSpecNo: null,
      title: '찜한 공고 1',
      demandAgencyName: '기관',
      closeAt,
      closed: false,
      canceled: false,
      checklistDone: 0,
      checklistTotal: 2,
    },
  ],
  collectedAt: null,
})

let router
let wrapper

beforeEach(async () => {
  stubVisualViewport()
  vi.resetAllMocks()
  vi.mocked(getWatches).mockResolvedValue(WATCHES)
  vi.mocked(getBoard).mockImplementation(async () => board())
  vi.mocked(getChecklist).mockResolvedValue({
    items: [
      { itemId: 11, title: '서류 확인', done: false, sortOrder: 1 },
      { itemId: 12, title: '제안서', done: false, sortOrder: 2 },
    ],
  })
  const blank = { render: () => null }
  router = createRouter({
    history: createMemoryHistory(),
    routes: [
      { path: '/plans', component: blank },
      { path: '/bids/:bidNo', component: blank },
      { path: '/watches', name: 'watches', component: WatchListView },
    ],
  })
  await router.push('/watches')
  wrapper = mount(
    { render: () => h(RouterView) },
    { attachTo: document.body, global: { plugins: [router], stubs: { transition: false } } },
  )
  await flushPromises()
})

afterEach(() => {
  wrapper?.unmount()
  wrapper = undefined
  vi.unstubAllGlobals()
})

const checklistButton = () => wrapper.get('[data-testid="watch-checklist"]')
const dialog = () => wrapper.findComponent(PlanCardDialog)
async function openDialog() {
  await checklistButton().trigger('click')
  await flushPromises()
}
async function giveUpInDialog() {
  dialog().vm.$emit('give-up', dialog().props('card'))
  await flushPromises()
  expect(giveUp).not.toHaveBeenCalled() // 확인 창을 거친다
  const confirm = wrapper
    .findAllComponents(ConfirmDialog)
    .find((c) => c.props('title') === '보드에서 빼시겠습니까?')
  expect(confirm.props('modelValue')).toBe(true)
  confirm.vm.$emit('confirm')
  await flushPromises()
}

describe('찜한 공고 카드의 체크리스트 창 (FR-MYPAGE-01.35)', () => {
  it('[12 · 13 · 15] 버튼을 누르면 상세로 가지 않고 창이 열리고, 체크하면 카드의 n/m이 바뀌며, 닫으면 초점이 돌아온다', async () => {
    vi.mocked(updateChecklistItem).mockResolvedValue({
      itemId: 11,
      title: '서류 확인',
      done: true,
      sortOrder: 1,
    })
    await openDialog()
    expect(router.currentRoute.value.path).toBe('/watches')
    expect(dialog().props('modelValue')).toBe(true)
    expect(getChecklist).toHaveBeenCalledWith(1)

    document.body.querySelector('[role="dialog"] input[type="checkbox"]').click()
    await flushPromises()
    expect(checklistButton().text()).toContain('체크리스트 1/2')

    dialog().vm.$emit('update:modelValue', false)
    await flushPromises()
    expect(document.activeElement).toBe(checklistButton().element)
  })

  it('[14] 창에서 포기하면 확인 창을 거쳐 창이 닫히고 목록과 보드를 다시 부른다', async () => {
    vi.mocked(giveUp).mockResolvedValue({ watchId: 1 })
    await openDialog()
    vi.mocked(getBoard).mockResolvedValue({ items: [], collectedAt: null })
    await giveUpInDialog()
    expect(giveUp).toHaveBeenCalledWith(1)
    expect(dialog().props('modelValue')).toBe(false)
    expect(getWatches).toHaveBeenCalledTimes(2)
    expect(getBoard).toHaveBeenCalledTimes(2)
    // 포기한 찜은 보드에 없어 버튼도 없다
    expect(wrapper.find('[data-testid="watch-checklist"]').exists()).toBe(false)
  })

  it('[14] 포기가 실패하면 창은 열린 채 안에 문구가 보인다', async () => {
    const failure = new ApiError({ code: 'X', message: 'x', status: 500 })
    vi.mocked(giveUp).mockRejectedValue(failure)
    await openDialog()
    await giveUpInDialog()
    expect(dialog().props('modelValue')).toBe(true)
    expect(document.body.querySelector('[data-testid="give-up-message"]').textContent.trim()).toBe(
      giveUpFailureMessage(failure),
    )
    expect(getWatches).toHaveBeenCalledTimes(1)
  })
})
