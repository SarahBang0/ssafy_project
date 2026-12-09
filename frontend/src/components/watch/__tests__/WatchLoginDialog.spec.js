// FR-MYPAGE-01.10 (디자인 시안 v2): 입찰 관리(찜 · 보드 · 요약) 문구를 하십시오체로 바꿔(…어요 → …습니다) 기대 글자를 고침. 확인하는 동작은 그대로다.
import { flushPromises, mount } from '@vue/test-utils'
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest'
import { h, ref } from 'vue'
import { createMemoryHistory, createRouter } from 'vue-router'

import WatchLoginDialog from '@/components/watch/WatchLoginDialog.vue'

const TITLE = '로그인하면 찜할 수 있습니다'
const SEARCH_PATH = '/bids?keyword=도로&page=2'
const DETAIL_PATH = '/bids/R26BK01736987'

// v-dialog는 body 쪽 오버레이로 옮겨 그려지므로 컴포넌트는 문서에 붙이고, 창 안은 document.body에서 찾는다
let wrapper
let router
const makeRouter = async (path) => {
  const page = { render: () => null }
  router = createRouter({
    history: createMemoryHistory(),
    routes: [
      { path: '/login', component: page },
      { path: '/bids', component: page },
      { path: '/bids/:bidNo', component: page },
      { path: '/:pathMatch(.*)*', component: page },
    ],
  })
  await router.push(path)
  await router.isReady()
}
const mountDialog = async (path, modelValue = true) => {
  await makeRouter(path)
  wrapper = mount(WatchLoginDialog, {
    props: { modelValue },
    attachTo: document.body,
    global: { plugins: [router], stubs: { transition: false } },
  })
  await flushPromises()
  return wrapper
}

const dialog = () => document.body.querySelector('[role="dialog"]')
const dialogCount = () => document.body.querySelectorAll('[role="dialog"]').length
// jsdom에서는 전환이 꾸며진 것이라 닫혀도 요소가 문서에 남는다. 열려 있는지는 Vuetify의 활성 표시로 본다.
const isOpen = () => Boolean(dialog()?.classList.contains('v-overlay--active'))
const dialogButton = (text) =>
  [...(dialog()?.querySelectorAll('button') ?? [])].find((b) => b.textContent.trim() === text)
const lastEmitted = () => wrapper.emitted('update:modelValue')?.at(-1)

// 창이 열리고(활성 표시) 포커스가 창 안으로 들어올 때까지 기다린다
const waitEntered = async () => {
  await vi.waitFor(() => expect(isOpen()).toBe(true))
  await vi.waitFor(() => expect(dialog().contains(document.activeElement)).toBe(true))
  await flushPromises()
}
const press = async (text) => {
  dialogButton(text).click()
  await flushPromises()
}
const pressEscape = async () => {
  dialog()
    .querySelector('.v-overlay__content')
    .dispatchEvent(new KeyboardEvent('keydown', { key: 'Escape', bubbles: true }))
  await flushPromises()
}
const clickScrim = async () => {
  const scrim = document.body.querySelector('.v-overlay__scrim')
  scrim.dispatchEvent(new MouseEvent('mousedown', { bubbles: true }))
  scrim.dispatchEvent(new MouseEvent('mouseup', { bubbles: true }))
  scrim.dispatchEvent(new MouseEvent('click', { bubbles: true }))
  // Vuetify는 창 밖 클릭 처리를 setTimeout 0으로 미룬다
  await new Promise((resolve) => setTimeout(resolve, 0))
  await flushPromises()
}

describe('FR-WATCH-01.6 비로그인 찜 안내 WatchLoginDialog', () => {
  beforeEach(() => {
    // jsdom에는 visualViewport가 없다. v-dialog가 열릴 때 위치를 계산하며 쓰므로 빈 구현으로 채운다.
    vi.stubGlobal('visualViewport', {
      width: window.innerWidth,
      height: window.innerHeight,
      offsetLeft: 0,
      offsetTop: 0,
      scale: 1,
      addEventListener() {},
      removeEventListener() {},
    })
  })
  afterEach(() => {
    wrapper?.unmount()
    wrapper = undefined
    vi.unstubAllGlobals()
  })

  it('[1] modelValue가 true이면 role=dialog 창에 제목과 「로그인」·「닫기」 버튼이 있다', async () => {
    await mountDialog(DETAIL_PATH)
    await waitEntered()

    expect(dialog().getAttribute('role')).toBe('dialog')
    expect(dialog().textContent).toContain(TITLE)
    expect(dialogButton('로그인')).toBeTruthy()
    expect(dialogButton('닫기')).toBeTruthy()
  })

  it('[2] 검색 화면에서 「로그인」을 누르면 현재 fullPath 그대로 /login?redirect=로 이동하고 창을 닫는다', async () => {
    await mountDialog(SEARCH_PATH)
    await waitEntered()
    const from = router.currentRoute.value.fullPath

    await press('로그인')

    await vi.waitFor(() => expect(router.currentRoute.value.path).toBe('/login'))
    expect(router.currentRoute.value.query.redirect).toBe(from)
    expect(lastEmitted()).toEqual([false])
  })

  it('[3] 상세 화면에서 「로그인」을 누르면 redirect가 공고 상세 경로다', async () => {
    await mountDialog(DETAIL_PATH)
    await waitEntered()

    await press('로그인')

    await vi.waitFor(() => expect(router.currentRoute.value.path).toBe('/login'))
    expect(router.currentRoute.value.query.redirect).toBe('/bids/R26BK01736987')
  })

  it('[4] 「닫기」는 update:modelValue false를 보내고 경로는 그대로다', async () => {
    await mountDialog(SEARCH_PATH)
    await waitEntered()
    const from = router.currentRoute.value.fullPath

    await press('닫기')

    expect(lastEmitted()).toEqual([false])
    expect(router.currentRoute.value.fullPath).toBe(from)
  })

  it.each([
    ['Esc', pressEscape],
    ['바깥(어두운 바탕) 클릭', clickScrim],
  ])('[5] (%s) update:modelValue false를 보내고 경로는 그대로다', async (_label, dismiss) => {
    await mountDialog(SEARCH_PATH)
    await waitEntered()
    const from = router.currentRoute.value.fullPath

    await dismiss()

    expect(lastEmitted()).toEqual([false])
    expect(router.currentRoute.value.fullPath).toBe(from)
  })

  it('[6] modelValue가 false이면 창이 없다', async () => {
    await mountDialog(DETAIL_PATH, false)

    expect(dialog()).toBeNull()
  })

  it('[7] 열린 채 부모가 또 열어도(true 반복) role=dialog는 1개뿐이다', async () => {
    await mountDialog(DETAIL_PATH, false)

    await wrapper.setProps({ modelValue: true })
    await waitEntered()
    await wrapper.setProps({ modelValue: true })
    await wrapper.setProps({ modelValue: true })
    await flushPromises()

    expect(dialogCount()).toBe(1)
  })

  it('[8] 바깥 버튼에 포커스한 채 열었다 「닫기」로 닫으면 포커스가 그 버튼으로 돌아온다', async () => {
    await makeRouter(DETAIL_PATH)
    const open = ref(false)
    const Host = {
      setup: () => () =>
        h('div', [
          h('button', { id: 'heart', onClick: () => (open.value = true) }, '하트'),
          h(WatchLoginDialog, {
            modelValue: open.value,
            'onUpdate:modelValue': (value) => (open.value = value),
          }),
        ]),
    }
    wrapper = mount(Host, {
      attachTo: document.body,
      global: { plugins: [router], stubs: { transition: false } },
    })
    const heart = document.getElementById('heart')
    heart.focus()
    heart.click()
    await waitEntered()

    await press('닫기')

    await vi.waitFor(() => expect(document.activeElement).toBe(heart))
  })
})
