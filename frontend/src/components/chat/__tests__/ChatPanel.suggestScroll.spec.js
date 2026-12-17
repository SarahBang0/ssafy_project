import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest'
import { flushPromises, mount } from '@vue/test-utils'
import { createMemoryHistory, createRouter } from 'vue-router'

import ChatWidget from '@/components/chat/ChatWidget.vue'
import { useAuthStore } from '@/stores/auth'
import { useChatStore } from '@/stores/chat'

// BUG-1587 챗봇 추천 질문 줄이 옆으로 넘어가지 않는다.
// 줄은 overflow-x: auto에 스크롤 막대를 숨겨, 넘쳐도 마우스로 넘길 방법이 없었다.
// 고친 뒤: 넘칠 때만 양끝 화살표(「이전 · 다음 추천 질문」), 누르면 보이는 폭의 80%만큼 넘김, ← →로 질문 사이 초점 이동.
vi.mock('@/api/http', () => ({ default: { get: vi.fn(), post: vi.fn() } }))

// jsdom은 배치를 계산하지 않으므로 추천 질문 줄(.chat__suggest)의 폭 · 스크롤 위치를 직접 준다
const box = { scrollWidth: 817, clientWidth: 560, left: 0 }
const isRow = (el) => el.classList?.contains('chat__suggest')
const saved = {}
function fakeLayout() {
  for (const key of ['scrollWidth', 'clientWidth', 'scrollLeft']) {
    saved[key] = Object.getOwnPropertyDescriptor(Element.prototype, key)
  }
  saved.scrollBy = Element.prototype.scrollBy
  Object.defineProperty(Element.prototype, 'scrollWidth', {
    configurable: true,
    get() {
      return isRow(this) ? box.scrollWidth : 0
    },
  })
  Object.defineProperty(Element.prototype, 'clientWidth', {
    configurable: true,
    get() {
      return isRow(this) ? box.clientWidth : 0
    },
  })
  Object.defineProperty(Element.prototype, 'scrollLeft', {
    configurable: true,
    get() {
      return isRow(this) ? box.left : 0
    },
    set(value) {
      if (isRow(this)) box.left = value
    },
  })
  // 브라우저처럼 0 ~ (scrollWidth - clientWidth) 안으로 옮기고 scroll 이벤트를 낸다
  Element.prototype.scrollBy = vi.fn(function ({ left = 0 } = {}) {
    if (!isRow(this)) return
    const max = box.scrollWidth - box.clientWidth
    box.left = Math.min(max, Math.max(0, box.left + left))
    this.dispatchEvent(new Event('scroll'))
  })
}
function restoreLayout() {
  for (const [key, descriptor] of Object.entries(saved)) {
    if (key === 'scrollBy') Element.prototype.scrollBy = descriptor
    else if (descriptor) Object.defineProperty(Element.prototype, key, descriptor)
    else delete Element.prototype[key]
  }
}

let wrapper
async function openChat() {
  useAuthStore().setLogin({ accessToken: 'a', member: {} })
  const router = createRouter({
    history: createMemoryHistory(),
    routes: [{ path: '/:any(.*)*', component: { template: '<div />' } }],
  })
  await router.push('/')
  wrapper = mount(ChatWidget, { attachTo: document.body, global: { plugins: [router] } })
  useChatStore().showWith({
    type: 'BID',
    no: 'R1',
    title: '스마트 민원 용역',
    summary: '교육청 · D-1',
  })
  await flushPromises()
}
const button = (name) => wrapper.find(`button[aria-label="${name}"]`)
const suggestions = () => wrapper.findAll('.chat__suggest button')

describe('BUG-1587 챗봇 추천 질문 줄 넘기기', () => {
  beforeEach(() => {
    Object.assign(box, { scrollWidth: 817, clientWidth: 560, left: 0 })
    fakeLayout()
    window.matchMedia = vi.fn(() => ({ matches: false }))
  })
  afterEach(() => {
    wrapper?.unmount()
    document.body.innerHTML = ''
    restoreLayout()
    delete window.matchMedia
  })

  it('[1] 줄이 넘치면 「다음 추천 질문」 화살표가 있고, 처음 위치에서는 「이전」 화살표가 없다', async () => {
    await openChat()

    expect(button('다음 추천 질문').exists()).toBe(true)
    expect(button('이전 추천 질문').exists()).toBe(false)
  })

  it('[2] 「다음」을 누르면 보이는 폭의 80%만큼 부드럽게 오른쪽으로 넘어가고 「이전」이 생긴다', async () => {
    await openChat()

    await button('다음 추천 질문').trigger('click')
    await flushPromises()

    expect(Element.prototype.scrollBy).toHaveBeenCalledWith({ left: 448, behavior: 'smooth' })
    expect(box.left).toBe(257) // 끝(817 - 560)에서 멈춘다
    expect(button('이전 추천 질문').exists()).toBe(true)
    expect(button('다음 추천 질문').exists()).toBe(false)
  })

  it('[3] 끝에서 「이전」을 누르면 왼쪽으로 넘어간다', async () => {
    await openChat()
    await button('다음 추천 질문').trigger('click')
    await flushPromises()

    await button('이전 추천 질문').trigger('click')
    await flushPromises()

    expect(Element.prototype.scrollBy).toHaveBeenLastCalledWith({ left: -448, behavior: 'smooth' })
    expect(box.left).toBe(0)
    expect(button('이전 추천 질문').exists()).toBe(false)
    expect(button('다음 추천 질문').exists()).toBe(true)
  })

  it('[4] 줄이 넘치지 않으면 화살표가 없다', async () => {
    box.scrollWidth = 500
    await openChat()

    expect(button('다음 추천 질문').exists()).toBe(false)
    expect(button('이전 추천 질문').exists()).toBe(false)
  })

  it('[5] 화살표는 추천 질문 목록 밖에 있어 추천 질문 수는 그대로다', async () => {
    await openChat()

    expect(suggestions()).toHaveLength(5)
    expect(wrapper.find('.chat__suggest [aria-label="다음 추천 질문"]').exists()).toBe(false)
  })

  it('[6] 「동작 줄이기」면 애니메이션 없이 바로 넘긴다', async () => {
    window.matchMedia = vi.fn((query) => ({ matches: query.includes('reduce') }))
    await openChat()

    await button('다음 추천 질문').trigger('click')

    expect(Element.prototype.scrollBy).toHaveBeenCalledWith({ left: 448, behavior: 'auto' })
  })

  it('[7] 추천 질문에서 → · ←로 다음 · 앞 질문으로 초점이 옮겨 가고, 양끝에서는 그대로다', async () => {
    await openChat()
    const list = suggestions()
    list[0].element.focus()

    await list[0].trigger('keydown', { key: 'ArrowRight' })
    expect(document.activeElement).toBe(list[1].element)

    await list[1].trigger('keydown', { key: 'ArrowLeft' })
    expect(document.activeElement).toBe(list[0].element)

    await list[0].trigger('keydown', { key: 'ArrowLeft' })
    expect(document.activeElement).toBe(list[0].element)

    list[4].element.focus()
    await list[4].trigger('keydown', { key: 'ArrowRight' })
    expect(document.activeElement).toBe(list[4].element)
  })
})
