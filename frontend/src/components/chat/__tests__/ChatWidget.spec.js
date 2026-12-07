import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest'
import { flushPromises, mount } from '@vue/test-utils'
import { createMemoryHistory, createRouter } from 'vue-router'

import ApiError from '@/api/ApiError'
import http from '@/api/http'
import ChatWidget from '@/components/chat/ChatWidget.vue'
import { useAuthStore } from '@/stores/auth'
import { useChatStore } from '@/stores/chat'

// FR-AI-01 챗봇
vi.mock('@/api/http', () => ({ default: { get: vi.fn(), post: vi.fn() } }))

const get = vi.mocked(http.get)
const post = vi.mocked(http.post)

const target = { type: 'BID', no: 'R1', title: '스마트 민원 용역', summary: '교육청 · D-1' }

let wrapper
async function mountWidget({ loggedIn = true } = {}) {
  if (loggedIn) useAuthStore().setLogin({ accessToken: 'a', member: {} })
  const router = createRouter({
    history: createMemoryHistory(),
    routes: [{ path: '/:any(.*)*', component: { template: '<div />' } }],
  })
  await router.push('/')
  wrapper = mount(ChatWidget, { attachTo: document.body, global: { plugins: [router] } })
}
const openWith = async (value = target) => {
  useChatStore().showWith(value)
  await flushPromises()
}
const input = () => wrapper.find('.chat__input')
const submit = async (text) => {
  await input().setValue(text)
  await wrapper.find('form').trigger('submit')
}

describe('FR-AI-01 챗봇', () => {
  beforeEach(() => {
    get.mockReset()
    post.mockReset()
    vi.useFakeTimers()
  })
  afterEach(() => {
    wrapper?.unmount()
    document.body.innerHTML = ''
    vi.useRealTimers()
  })

  it('보내면 답변 중 표시와 함께 입력이 잠기고, 2초 뒤 답과 근거가 보인다', async () => {
    post.mockResolvedValue({ questionId: 3, status: 'PENDING' })
    get.mockResolvedValue({
      status: 'DONE',
      answer: '제안서입니다',
      citations: [{ n: 1, title: '제안요청서', location: '12쪽' }],
    })
    await mountWidget()
    await openWith()
    await submit('제출 서류가 무엇입니까')

    expect(post).toHaveBeenCalledWith('/ai/questions', {
      targetType: 'BID',
      targetNo: 'R1',
      question: '제출 서류가 무엇입니까',
    })
    expect(wrapper.text()).toContain('답변을 준비하고 있습니다')
    expect(input().attributes('disabled')).toBeDefined()
    expect(input().attributes('placeholder')).toBe('답변이 끝나면 입력할 수 있습니다')

    await vi.advanceTimersByTimeAsync(2000)
    expect(wrapper.text()).toContain('제안서입니다')
    expect(wrapper.text()).toContain('근거 · 제안요청서 12쪽')
    expect(input().attributes('disabled')).toBeUndefined()
  })

  it('「답변 중지」 뒤에 온 답은 보이지 않는다', async () => {
    post.mockResolvedValue({ questionId: 3 })
    get.mockResolvedValue({ status: 'DONE', answer: '늦은 답', citations: [] })
    await mountWidget()
    await openWith()
    await submit('질문')
    await wrapper.find('.chat__stop').trigger('click')
    await vi.advanceTimersByTimeAsync(4000)

    expect(wrapper.text()).toContain('답변을 중지했습니다')
    expect(wrapper.text()).not.toContain('늦은 답')
  })

  it('답에는 취소 안내와 기준 시각을 붙이고, 실패하면 서버 문구를 보인다', async () => {
    post.mockResolvedValue({ questionId: 3 })
    get.mockResolvedValueOnce({
      status: 'DONE',
      answer: '답',
      citations: [],
      canceled: true,
      collectedAt: '2026-12-07T10:00:00+09:00',
    })
    get.mockResolvedValueOnce({ status: 'FAILED', errorMessage: '지금 AI를 쓸 수 없어요' })
    await mountWidget()
    await openWith()
    await submit('첫 질문')
    await vi.advanceTimersByTimeAsync(2000)
    expect(wrapper.text()).toContain('취소된 공고입니다')
    expect(wrapper.text()).toContain('12월 7일 10:00 기준')

    await submit('둘째 질문')
    await vi.advanceTimersByTimeAsync(2000)
    expect(wrapper.text()).toContain('지금 AI를 쓸 수 없어요')
  })

  it('진행 중인 질문이 있으면(429) 안내를 보인다', async () => {
    post.mockRejectedValue(new ApiError({ code: 'AI_QUESTION_IN_PROGRESS', status: 429 }))
    await mountWidget()
    await openWith()
    await submit('질문')
    await flushPromises()

    expect(wrapper.text()).toContain('아직 만드는 중입니다')
  })

  it('닫아도 대화는 남고 「대화 종료」는 비운다', async () => {
    post.mockRejectedValue(new ApiError({ code: 'UNKNOWN_ERROR', status: 500 }))
    await mountWidget()
    await openWith()
    await submit('남는 질문')
    await flushPromises()
    await wrapper.find('.chat__close').trigger('click')
    expect(wrapper.find('.chat').exists()).toBe(false)

    await wrapper.find('.chat-widget__button').trigger('click')
    expect(wrapper.text()).toContain('남는 질문')

    await wrapper.find('.chat__end').trigger('click')
    expect(useChatStore().messages).toEqual([])
  })

  it('연결을 끊으면 입력이 잠기고 연결 방법을 알려 준다', async () => {
    await mountWidget()
    await openWith()
    await wrapper.find('.chat__disconnect').trigger('click')

    expect(wrapper.text()).toContain('「AI와 분석하기」')
    expect(input().attributes('disabled')).toBeDefined()
  })

  it('비로그인이면 로그인 안내만 보인다', async () => {
    await mountWidget({ loggedIn: false })
    await openWith()

    expect(wrapper.text()).toContain('로그인하면 AI에게 질문할 수 있습니다')
    expect(input().attributes('disabled')).toBeDefined()
  })
})
