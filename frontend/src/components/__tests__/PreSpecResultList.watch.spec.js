import { flushPromises, mount } from '@vue/test-utils'
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest'
import { createMemoryHistory, createRouter } from 'vue-router'

import ApiError from '@/api/ApiError'
import { unwatchPreSpec, watchPreSpec } from '@/api/watches'
import PreSpecResultList from '@/components/PreSpecResultList.vue'
import {
  confirmRemove,
  LOGIN_DIALOG_TITLE,
  hold,
  loginAs,
  stubVisualViewport,
  waitLoginDialogText,
} from '@/components/watch/__tests__/watchTestHelpers'

// FR-BID-02.38 사전규격 탭 목록의 하트 연결 (SearchResultList.watch.spec.js · RecommendedPreSpecsTab과 같은 동작).
vi.mock('@/api/watches', () => ({
  watchBid: vi.fn(),
  unwatchBid: vi.fn(),
  watchPreSpec: vi.fn(),
  unwatchPreSpec: vi.fn(),
}))

const NOW = new Date('2026-12-03T10:00:00+09:00')
const NO_1 = 'R26BD00000001'

function preSpec(n, overrides = {}) {
  return {
    preSpecNo: `R26BD${String(n).padStart(8, '0')}`,
    title: `테스트 사전규격 ${n}`,
    demandAgencyName: '조달청',
    budgetAmount: 300000000,
    opinionCloseAt: '2026-12-08T18:00:00+09:00',
    registeredAt: '2026-12-01T09:00:00+09:00',
    attachmentUrl: null,
    watched: false,
    ...overrides,
  }
}

let router
let wrapper

beforeEach(async () => {
  vi.resetAllMocks()
  stubVisualViewport()
  router = createRouter({
    history: createMemoryHistory(),
    routes: [
      { path: '/', component: { template: '<div />' } },
      { path: '/bids', component: { template: '<div />' } },
      { path: '/login', component: { template: '<div />' } },
    ],
  })
  router.push('/bids?tab=prespec&keyword=서버')
  await router.isReady()
})

afterEach(() => {
  wrapper?.unmount()
  wrapper = undefined
  vi.unstubAllGlobals()
})

function mountList(items) {
  wrapper = mount(PreSpecResultList, {
    props: { items, totalCount: items.length, status: 'ready', now: NOW },
    global: { plugins: [router] },
    attachTo: document.body,
  })
  return wrapper
}

const rows = (w) => w.findAll('.pre-spec-row')
const heartOf = (row) => row.find('.pre-spec-row__heart')
const labelOf = (row) => heartOf(row).attributes('aria-label')
const messageOf = (row) => row.find('[data-testid="watch-message"]').text()
async function press(row) {
  await heartOf(row).trigger('click')
  await flushPromises()
}
const serverError = () =>
  new ApiError({ code: 'INTERNAL_ERROR', message: '서버 메시지', status: 500 })

describe('FR-BID-02.38 PreSpecResultList 하트 (체크리스트 8~10)', () => {
  it('[8] 로그인 상태에서 하트를 누르면 watchPreSpec이 그 번호로 불리고 찬 하트가 된다. 찜한 줄은 unwatchPreSpec이다', async () => {
    loginAs()
    hold(watchPreSpec)
    const w = mountList([preSpec(1), preSpec(2, { watched: true })])

    await press(rows(w)[0])
    expect(watchPreSpec).toHaveBeenCalledWith(NO_1)
    expect(labelOf(rows(w)[0])).toBe('찜 해제')

    hold(unwatchPreSpec)
    await press(rows(w)[1])
    await confirmRemove()
    expect(unwatchPreSpec).toHaveBeenCalledWith('R26BD00000002')
    expect(labelOf(rows(w)[1])).toBe('찜하기')
    expect(watchPreSpec).toHaveBeenCalledTimes(1)
  })

  it('[9] 비로그인이 하트를 누르면 요청 없이 로그인 창이 열리고 「로그인」은 지금 주소를 redirect로 달아 /login으로 보낸다', async () => {
    const w = mountList([preSpec(1)])

    await press(rows(w)[0])
    expect(watchPreSpec).not.toHaveBeenCalled()
    expect(await waitLoginDialogText()).toContain(LOGIN_DIALOG_TITLE)

    const login = [...document.body.querySelectorAll('[role="dialog"] button')].find(
      (b) => b.textContent.trim() === '로그인',
    )
    login.click()
    await flushPromises()
    await vi.waitFor(() => expect(router.currentRoute.value.path).toBe('/login'))
    expect(router.currentRoute.value.query.redirect).toBe('/bids?tab=prespec&keyword=서버')
  })

  it('[10] 실패하면 하트가 되돌아가고 그 줄에만 문구가 나온다(없는 번호는 「찾을 수 없는 사전규격입니다」). items가 새로 오면 문구와 덮어쓴 하트가 비워진다', async () => {
    loginAs()
    const first = hold(watchPreSpec)
    const w = mountList([preSpec(1), preSpec(2)])
    await press(rows(w)[0])
    first.reject(serverError())
    await flushPromises()
    expect(labelOf(rows(w)[0])).toBe('찜하기')
    expect(messageOf(rows(w)[0])).toBe('찜하지 못했습니다')
    expect(messageOf(rows(w)[1])).toBe('')

    const second = hold(watchPreSpec)
    await press(rows(w)[1])
    second.reject(new ApiError({ code: 'PRE_SPEC_NOT_FOUND', message: '서버 메시지', status: 404 }))
    await flushPromises()
    expect(messageOf(rows(w)[1])).toBe('찾을 수 없는 사전규격입니다')

    hold(watchPreSpec)
    await press(rows(w)[0])
    expect(labelOf(rows(w)[0])).toBe('찜 해제')
    await w.setProps({ items: [preSpec(1), preSpec(2)] }) // 다시 받음: 서버는 여전히 watched=false
    await flushPromises()
    expect(labelOf(rows(w)[0])).toBe('찜하기')
    expect(messageOf(rows(w)[1])).toBe('')
  })
})
