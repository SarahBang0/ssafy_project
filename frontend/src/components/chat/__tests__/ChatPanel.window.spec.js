import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest'
import { flushPromises, mount } from '@vue/test-utils'
import { createMemoryHistory, createRouter } from 'vue-router'

import ChatWidget from '@/components/chat/ChatWidget.vue'
import HomePickCards from '@/components/home/HomePickCards.vue'
import { useAuthStore } from '@/stores/auth'
import { useChatStore } from '@/stores/chat'

// FR-AI-01.21 챗봇 창: 여는 자리 · 크기 조절 · 공고 이름 링크
vi.mock('@/api/http', () => ({ default: { get: vi.fn(), post: vi.fn() } }))

const bidTarget = { type: 'BID', no: 'R1', title: '스마트 민원 용역', summary: '' }
const preSpecTarget = { type: 'PRE_SPEC', no: 'P1', title: '차세대 시스템 사전규격', summary: '' }

let wrapper
let cards
let router
async function mountWidget(path = '/') {
  useAuthStore().setLogin({ accessToken: 'a', member: {} })
  router = createRouter({
    history: createMemoryHistory(),
    routes: [{ path: '/:any(.*)*', component: { template: '<div />' } }],
  })
  await router.push(path)
  wrapper = mount(ChatWidget, { attachTo: document.body, global: { plugins: [router] } })
}
const openWith = async (value, at) => {
  useChatStore().showWith(value, at)
  await flushPromises()
}
const link = () => wrapper.find('.chat__target-link')

describe('FR-AI-01.21 챗봇 창', () => {
  const size = { width: window.innerWidth, height: window.innerHeight }
  beforeEach(() => {
    window.innerWidth = 1920
    window.innerHeight = 1080
  })
  afterEach(() => {
    wrapper?.unmount()
    cards?.unmount()
    cards = null
    document.body.innerHTML = ''
    window.innerWidth = size.width
    window.innerHeight = size.height
    delete window.matchMedia
  })

  it('[1][2] 찰떡은 앞 카드 가운데를 넘기고, 챗봇 버튼 · 「AI 분석」은 자리를 넘기지 않는다', async () => {
    await mountWidget()
    cards = mount(HomePickCards, {
      props: { bids: [{ bidNoticeNo: 'R1', title: '맞춤 공고' }] },
      global: { plugins: [router] },
    })
    cards.find('.pick__stack').element.getBoundingClientRect = () => ({
      left: 1000,
      top: 300,
      width: 600,
      height: 250,
    })
    const chat = useChatStore()

    await cards.find('[data-testid="home-pick-ask"]').trigger('click')
    await flushPromises()
    expect(chat.anchor).toEqual({ x: 1300, y: 425 })
    expect(wrapper.find('.chat').classes()).toContain('chat--placed')

    // 닫았다가 챗봇 버튼으로 다시 열면 오른쪽 아래
    chat.close()
    await wrapper.find('.chat-widget__button').trigger('click')
    expect(chat.anchor).toBeNull()
    expect(wrapper.find('.chat').classes()).not.toContain('chat--placed')

    // 상세의 「AI 분석」은 자리 없이 showWith를 부른다
    await openWith(bidTarget, { x: 1, y: 1 })
    await openWith(bidTarget)
    expect(chat.anchor).toBeNull()
    expect(wrapper.find('.chat').classes()).not.toContain('chat--placed')
  })

  it('[4][5] 손잡이에서 화살표를 누르면 16px씩 560~672에서 바뀌고, 다시 열어도 크기가 남는다', async () => {
    await mountWidget()
    await openWith(bidTarget)
    const chat = useChatStore()
    // jsdom은 배치를 계산하지 않아, 보이는 크기를 바꾼 크기(없으면 672)로 준다
    const panel = wrapper.find('.chat').element
    Object.defineProperty(panel, 'offsetWidth', { get: () => chat.size.width ?? 672 })
    Object.defineProperty(panel, 'offsetHeight', { get: () => chat.size.height ?? 672 })
    const handle = wrapper.find('button[aria-label="챗봇 창 크기 조절"]')
    const press = (key) => handle.trigger('keydown', { key })

    await press('ArrowLeft') // 이미 최대
    expect(chat.size).toEqual({ width: null, height: null })
    await press('ArrowRight')
    expect(chat.size).toEqual({ width: 656, height: null })
    await press('ArrowDown')
    await press('ArrowDown')
    await press('ArrowUp')
    expect(chat.size).toEqual({ width: 656, height: 656 })
    for (let i = 0; i < 8; i += 1) await press('ArrowRight')
    expect(chat.size.width).toBe(560)
    for (let i = 0; i < 9; i += 1) await press('ArrowLeft')
    expect(chat.size.width).toBe(672)

    chat.close()
    await flushPromises()
    await wrapper.find('.chat-widget__button').trigger('click')
    expect(wrapper.find('.chat').element.style.getPropertyValue('--chat-h')).toBe('656px')
  })

  it('[8] 다른 화면에서는 공고 이름이 상세 링크이고, 이미 그 상세면 글자만 보인다', async () => {
    await mountWidget()
    await openWith(bidTarget)
    // FR-MYPAGE-01.33: 이름 윗줄 문구는 다른 화면 · 그 상세로 갈린다
    const label = () => wrapper.find('.chat__target-label').text()
    expect(label()).toBe('대화 중인 공고')
    expect(link().attributes('href')).toBe('/bids/R1')
    expect(link().attributes('title')).toBe(bidTarget.title)
    expect(link().text()).toBe(bidTarget.title)
    expect(link().find('.v-icon').attributes('aria-hidden')).toBe('true')

    await openWith(preSpecTarget)
    expect(link().attributes('href')).toBe('/pre-specs/P1')
    expect(label()).toBe('대화 중인 사전규격')

    await router.push('/pre-specs/P1')
    await flushPromises()
    expect(link().exists()).toBe(false)
    expect(wrapper.find('.chat__target-title').text()).toBe(preSpecTarget.title)
    expect(label()).toBe('현재 보고 있는 사전규격')

    await openWith(bidTarget)
    await router.push('/bids/R1')
    await flushPromises()
    expect(label()).toBe('현재 보고 있는 공고')
  })

  it('[9] 960 미만에서 링크를 누르면 상세로 가며 창을 닫고 대화는 남긴다', async () => {
    window.matchMedia = vi.fn(() => ({ matches: true }))
    await mountWidget()
    await openWith(bidTarget)
    const chat = useChatStore()
    chat.messages.push({ id: 1, role: 'user', text: '남는 질문' })

    await link().trigger('click', { button: 0 })
    await flushPromises()

    expect(router.currentRoute.value.path).toBe('/bids/R1')
    expect(chat.open).toBe(false)
    expect(chat.messages).toHaveLength(1)
  })
})
