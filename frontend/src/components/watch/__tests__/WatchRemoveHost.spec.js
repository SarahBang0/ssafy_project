import { flushPromises, mount } from '@vue/test-utils'
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest'
import { h } from 'vue'
import { createMemoryHistory, createRouter } from 'vue-router'

import { unwatchBid } from '@/api/watches'
import WatchRemoveHost from '@/components/watch/WatchRemoveHost.vue'
import { loginAs, stubVisualViewport } from '@/components/watch/__tests__/watchTestHelpers'
import { useWatchToggle } from '@/composables/useWatchToggle'

// FR-WATCH-01.10 확인 창 연결: 실제 useWatchToggle + WatchRemoveHost + ConfirmDialog. 창 안은 document.body에서 찾는다.
vi.mock('@/api/watches', () => ({
  watchBid: vi.fn(),
  unwatchBid: vi.fn(),
  watchPreSpec: vi.fn(),
  unwatchPreSpec: vi.fn(),
}))

const NO = 'R26BK01736987'

// 하트 하나만 있는 화면
const Screen = {
  setup() {
    const watch = useWatchToggle('bid')
    return () => [
      h(
        'button',
        { class: 'heart', onClick: () => watch.toggle(NO, true) },
        watch.isWatched(NO, true) ? '찜 해제' : '찜하기',
      ),
      h(WatchRemoveHost),
    ]
  },
}

let router
let wrapper

const dialog = () => document.body.querySelector('[role="dialog"].v-overlay--active')
const dialogButton = (text) =>
  [...dialog().querySelectorAll('button')].find((b) => b.textContent.trim() === text)

const dismissals = {
  '취소 버튼': () => dialogButton('취소').click(),
  Esc: () =>
    dialog()
      .querySelector('.v-overlay__content')
      .dispatchEvent(new KeyboardEvent('keydown', { key: 'Escape', bubbles: true })),
  '창 밖 클릭': () => {
    const scrim = document.body.querySelector('.v-overlay__scrim')
    for (const type of ['mousedown', 'mouseup', 'click']) {
      scrim.dispatchEvent(new MouseEvent(type, { bubbles: true }))
    }
  },
}

beforeEach(async () => {
  vi.resetAllMocks()
  stubVisualViewport()
  loginAs()
  router = createRouter({
    history: createMemoryHistory(),
    routes: [
      { path: '/', component: { template: '<div />' } },
      { path: '/other', component: { template: '<div />' } },
    ],
  })
  router.push('/')
  await router.isReady()
})

afterEach(() => {
  wrapper?.unmount()
  wrapper = undefined
  vi.unstubAllGlobals()
})

async function openRemoveDialog() {
  wrapper = mount(Screen, {
    global: { plugins: [router], stubs: { transition: false } },
    attachTo: document.body,
  })
  await wrapper.get('.heart').trigger('click')
  await vi.waitFor(() => expect(dialog()).not.toBeNull())
  await flushPromises()
}

const heartText = () => wrapper.get('.heart').text()

describe('FR-WATCH-01.10 WatchRemoveHost 확인 창 연결', () => {
  it('찬 하트를 누르면 제목·문구·버튼이 있는 창이 열리고 요청은 아직 없다', async () => {
    await openRemoveDialog()

    expect(dialog().querySelector('h2').textContent).toBe('찜 해제')
    expect(dialog().textContent).toContain('찜을 해제하면 메모와 준비 체크리스트도 함께 지워집니다')
    expect(dialogButton('해제')).toBeTruthy()
    expect(dialogButton('취소')).toBeTruthy()
    expect(unwatchBid).not.toHaveBeenCalled()
    expect(heartText()).toBe('찜 해제')
  })

  it('「해제」를 누르면 해제 요청이 한 번 나가고 하트가 비며 창이 닫힌다', async () => {
    await openRemoveDialog()

    dialogButton('해제').click()
    await flushPromises()

    expect(unwatchBid).toHaveBeenCalledTimes(1)
    expect(unwatchBid).toHaveBeenCalledWith(NO)
    expect(heartText()).toBe('찜하기')
    await vi.waitFor(() => expect(dialog()).toBeNull())
  })

  it.each(Object.keys(dismissals))('%s: 창만 닫히고 요청 없이 하트가 그대로다', async (how) => {
    await openRemoveDialog()

    dismissals[how]()

    await vi.waitFor(() => expect(dialog()).toBeNull())
    expect(unwatchBid).not.toHaveBeenCalled()
    expect(heartText()).toBe('찜 해제')
  })

  it('창이 열린 채 다른 화면으로 옮기면 닫히고 요청이 없다', async () => {
    await openRemoveDialog()

    await router.push('/other')

    await vi.waitFor(() => expect(dialog()).toBeNull())
    expect(unwatchBid).not.toHaveBeenCalled()
    expect(heartText()).toBe('찜 해제')
  })
})
