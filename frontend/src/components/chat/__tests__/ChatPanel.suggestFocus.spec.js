import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest'
import { flushPromises, mount } from '@vue/test-utils'
import { createMemoryHistory, createRouter } from 'vue-router'

import ChatWidget from '@/components/chat/ChatWidget.vue'
import { useAuthStore } from '@/stores/auth'
import { useChatStore } from '@/stores/chat'

// BUG-1613 추천 질문 화살표가 끝에서 사라질 때 초점이 문서 처음(body)으로 빠진다.
// 고친 뒤: 사라지기 직전 초점이 그 화살표에 있었다면 다음 → 마지막 질문, 이전 → 첫 질문으로 옮긴다. 아니면 그대로.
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
const scrollRowTo = async (left) => {
  box.left = left
  wrapper.find('.chat__suggest').element.dispatchEvent(new Event('scroll'))
  await flushPromises()
}

describe('BUG-1613 추천 질문 화살표가 사라질 때 초점', () => {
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

  it('[1] 「다음」에 초점을 둔 채 끝까지 넘겨 화살표가 사라지면 마지막 추천 질문으로 초점이 옮겨 간다', async () => {
    await openChat()
    button('다음 추천 질문').element.focus()
    expect(document.activeElement).toBe(button('다음 추천 질문').element)

    await scrollRowTo(257)

    expect(button('다음 추천 질문').exists()).toBe(false)
    const list = suggestions()
    expect(document.activeElement).toBe(list[list.length - 1].element)
  })

  it('[2] 「이전」에 초점을 둔 채 처음까지 넘겨 화살표가 사라지면 첫 추천 질문으로 초점이 옮겨 간다', async () => {
    await openChat()
    await scrollRowTo(257)
    button('이전 추천 질문').element.focus()
    expect(document.activeElement).toBe(button('이전 추천 질문').element)

    await scrollRowTo(0)

    expect(button('이전 추천 질문').exists()).toBe(false)
    expect(document.activeElement).toBe(suggestions()[0].element)
  })

  it('[3] 초점이 입력칸에 있으면 화살표가 사라져도 초점은 그대로다', async () => {
    await openChat()
    const input = wrapper.find('input.chat__input').element
    input.focus()

    await scrollRowTo(257)

    expect(button('다음 추천 질문').exists()).toBe(false)
    expect(document.activeElement).toBe(input)
  })

  it('[4] 화살표를 눌러 넘기다 끝에 닿아도 마지막 질문으로 초점이 가고, 다음 화살표는 다시 생기지 않는다', async () => {
    await openChat()
    button('다음 추천 질문').element.focus()

    await button('다음 추천 질문').trigger('click')
    await flushPromises()

    const list = suggestions()
    expect(document.activeElement).toBe(list[list.length - 1].element)
    expect(button('이전 추천 질문').exists()).toBe(true)
  })
})
