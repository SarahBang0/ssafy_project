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
    // FR-AI-01.15: 근거가 「근거 · 문서 쪽」 한 줄에서 번호를 맞춘 「근거 1 문서 쪽」 목록으로 바뀌어 기대 글자를 고침
    expect(wrapper.text()).toContain('근거 1 제안요청서 12쪽')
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

    // FR-BID-03.15: 버튼 이름이 「AI 분석」으로 바뀌어 안내 글의 버튼 이름 기대값만 고쳤다
    expect(wrapper.text()).toContain('「AI 분석」')
    expect(input().attributes('disabled')).toBeDefined()
  })

  it('비로그인이면 로그인 안내만 보인다', async () => {
    await mountWidget({ loggedIn: false })
    await openWith()

    expect(wrapper.text()).toContain('로그인하면 AI에게 질문할 수 있습니다')
    expect(input().attributes('disabled')).toBeDefined()
  })
})

// #965 AI 답 안내 문구와 실패 다시 시도
describe('#965 챗봇 안내 · 실패', () => {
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

  it('공고에 물은 답 아래에 「AI가 찾은 내용입니다 · 공고문 원문을 확인해 주십시오」가 있다', async () => {
    post.mockResolvedValue({ questionId: 3 })
    get.mockResolvedValue({ status: 'DONE', answer: '제안서입니다', citations: [] })
    await mountWidget()
    await openWith()
    await submit('질문')
    await vi.advanceTimersByTimeAsync(2000)

    const answer = wrapper.find('.chat__bubble--ai')
    expect(answer.text()).toContain('제안서입니다')
    expect(answer.find('.chat__ai-notice').text()).toBe(
      'AI가 찾은 내용입니다 · 공고문 원문을 확인해 주십시오',
    )
    // 질문 말풍선에는 없다
    expect(wrapper.find('.chat__bubble--user .chat__ai-notice').exists()).toBe(false)
  })

  it('사전규격에 물은 답 아래에는 「공고문」 대신 「규격서」다', async () => {
    post.mockResolvedValue({ questionId: 3 })
    get.mockResolvedValue({ status: 'DONE', answer: '실적 1건', citations: [] })
    await mountWidget()
    await openWith({ type: 'PRE_SPEC', no: 'PS1', title: '사전규격', summary: '' })
    await submit('질문')
    await vi.advanceTimersByTimeAsync(2000)

    expect(wrapper.find('.chat__ai-notice').text()).toBe(
      'AI가 찾은 내용입니다 · 규격서 원문을 확인해 주십시오',
    )
  })

  it('FAILED면 답 말풍선이 아니라 실패 안내(alert)와 「다시 시도」이고, 누르면 같은 질문을 다시 보내 답을 보인다', async () => {
    post.mockResolvedValue({ questionId: 3 })
    get.mockResolvedValueOnce({
      status: 'FAILED',
      errorMessage: '답을 만들지 못했어요. 다시 물어봐 주세요',
    })
    await mountWidget()
    await openWith()
    await submit('제출 서류가 무엇입니까')
    await vi.advanceTimersByTimeAsync(2000)

    expect(wrapper.find('.chat__bubble--ai').exists()).toBe(false)
    expect(wrapper.find('.chat__ai-notice').exists()).toBe(false)
    const alert = wrapper.find('.chat__failed')
    expect(alert.attributes('role')).toBe('alert')
    expect(alert.text()).toContain('답을 만들지 못했어요. 다시 물어봐 주세요')
    expect(alert.find('.chat__retry').text()).toBe('다시 시도')

    get.mockResolvedValueOnce({ status: 'DONE', answer: '제안서입니다', citations: [] })
    await alert.find('.chat__retry').trigger('click')
    await vi.advanceTimersByTimeAsync(2000)

    expect(post).toHaveBeenCalledTimes(2)
    expect(post).toHaveBeenLastCalledWith('/ai/questions', {
      targetType: 'BID',
      targetNo: 'R1',
      question: '제출 서류가 무엇입니까',
    })
    expect(wrapper.find('.chat__failed').exists()).toBe(false)
    expect(wrapper.findAll('.chat__bubble--user')).toHaveLength(1) // 질문 말풍선은 다시 생기지 않는다
    expect(wrapper.find('.chat__bubble--ai').text()).toContain('제안서입니다')
  })

  it('요청이 실패(429)해도 실패 안내와 「다시 시도」다', async () => {
    post.mockRejectedValue(new ApiError({ code: 'AI_QUESTION_IN_PROGRESS', status: 429 }))
    await mountWidget()
    await openWith()
    await submit('질문')
    await flushPromises()

    const alert = wrapper.find('.chat__failed')
    expect(alert.text()).toContain('아직 만드는 중입니다')
    expect(alert.find('.chat__retry').exists()).toBe(true)
    expect(wrapper.find('.chat__bubble--ai').exists()).toBe(false)
  })
})

describe('FR-AI-01.16 준비할 것을 만드는 중일 때 챗봇 안내', () => {
  const preSpec = { type: 'PRE_SPEC', no: 'P1', title: '사전규격', summary: '' }
  const busy = () => new ApiError({ code: 'AI_QUESTION_IN_PROGRESS', status: 429 })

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

  it('[1] 사전규격에 묻다가 진행 중(429)이면 「준비할 것을 만드는 중입니다…」와 「다시 시도」', async () => {
    post.mockRejectedValueOnce(busy())
    await mountWidget()
    await openWith(preSpec)
    await submit('준비할 서류가 무엇입니까')
    await flushPromises()

    const alert = wrapper.find('.chat__failed')
    expect(alert.text()).toContain('준비할 것을 만드는 중입니다. 끝난 뒤 다시 물어 주십시오')
    expect(alert.text()).not.toContain('이전 질문의 답변을')
    expect(alert.find('.chat__retry').exists()).toBe(true)
  })

  it('[1] 「다시 시도」는 같은 질문을 사전규격으로 다시 보낸다', async () => {
    post.mockRejectedValueOnce(busy()).mockResolvedValueOnce({ questionId: 7, status: 'PENDING' })
    get.mockResolvedValue({ status: 'DONE', answer: '제안서입니다', citations: [] })
    await mountWidget()
    await openWith(preSpec)
    await submit('준비할 서류가 무엇입니까')
    await flushPromises()

    await wrapper.find('.chat__retry').trigger('click')
    await vi.advanceTimersByTimeAsync(2000)
    await flushPromises()

    expect(post).toHaveBeenLastCalledWith('/ai/questions', {
      targetType: 'PRE_SPEC',
      targetNo: 'P1',
      question: '준비할 서류가 무엇입니까',
    })
    expect(wrapper.find('.chat__failed').exists()).toBe(false)
    expect(wrapper.find('.chat__bubble--ai').text()).toContain('제안서입니다')
  })

  it('[2] 공고에 묻다가 진행 중(429)이면 지금 문구 그대로', async () => {
    post.mockRejectedValueOnce(busy())
    await mountWidget()
    await openWith()
    await submit('질문')
    await flushPromises()

    expect(wrapper.find('.chat__failed').text()).toContain(
      '이전 질문의 답변을 아직 만드는 중입니다. 잠시 후 다시 시도해 주십시오',
    )
    expect(wrapper.text()).not.toContain('준비할 것을 만드는 중입니다')
  })

  it('[3] 사전규격이라도 다른 오류는 지금 실패 문구 그대로', async () => {
    post.mockRejectedValueOnce(new ApiError({ code: 'UNKNOWN_ERROR', status: 500 }))
    await mountWidget()
    await openWith(preSpec)
    await submit('질문')
    await flushPromises()

    expect(wrapper.find('.chat__failed').text()).toContain(
      '답변하지 못했습니다. 잠시 후 다시 시도해 주십시오',
    )
  })

  it('[3] 답을 기다리는 동안만 입력이 잠기고, 실패 안내 뒤에는 다시 쓸 수 있다', async () => {
    let reject
    post.mockReturnValueOnce(new Promise((_, no) => (reject = no)))
    await mountWidget()
    await openWith(preSpec)
    expect(input().attributes('disabled')).toBeUndefined()

    await submit('질문')
    await flushPromises()
    expect(input().attributes('disabled')).toBeDefined()

    reject(busy())
    await flushPromises()

    expect(input().attributes('disabled')).toBeUndefined()
  })
})

describe('FR-AI-01.17 창을 닫아 둔 사이 온 답 알림', () => {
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

  const chatButton = () => wrapper.find('.chat-widget__button')
  const dot = () => wrapper.find('.chat-widget__dot')
  const toast = () => wrapper.find('.chat-widget__toast')
  const status = () => wrapper.find('[data-testid="chat-arrived-status"]')
  const done = () => ({ status: 'DONE', answer: '제안서입니다', citations: [] })
  async function askThenClose() {
    post.mockResolvedValue({ questionId: 3, status: 'PENDING' })
    await mountWidget()
    await openWith()
    await submit('제출 서류가 무엇입니까')
    await flushPromises()
    await wrapper.find('.chat__close').trigger('click')
  }
  const answer = async () => {
    await vi.advanceTimersByTimeAsync(2000)
    await flushPromises()
  }

  it('[1][2][4] 닫은 사이 답이 오면 점 · 「답변이 도착했습니다」 · 버튼 이름 「새 답변 있음」', async () => {
    get.mockResolvedValue(done())
    await askThenClose()
    expect(dot().exists()).toBe(false)
    expect(status().text()).toBe('')
    expect(chatButton().attributes('aria-label')).toBe('입찰떡 AI에게 물어보기')

    await answer()

    expect(dot().exists()).toBe(true)
    expect(dot().attributes('aria-hidden')).toBe('true')
    expect(status().attributes('role')).toBe('status')
    expect(toast().text()).toBe('답변이 도착했습니다')
    expect(chatButton().attributes('aria-label')).toBe('입찰떡 AI에게 물어보기, 새 답변 있음')
  })

  it('[2] 알림은 4초 뒤 사라지고 점은 남는다', async () => {
    get.mockResolvedValue(done())
    await askThenClose()
    await answer()

    await vi.advanceTimersByTimeAsync(3999)
    expect(toast().exists()).toBe(true)
    await vi.advanceTimersByTimeAsync(1)
    expect(toast().exists()).toBe(false)
    expect(status().exists()).toBe(true)
    expect(dot().exists()).toBe(true)
  })

  it('[2] 또 오면 다시 4초다', async () => {
    get.mockResolvedValue(done())
    await askThenClose()
    await answer()
    await vi.advanceTimersByTimeAsync(3000)

    await openWith()
    await submit('둘째 질문')
    await flushPromises()
    await wrapper.find('.chat__close').trigger('click')
    await answer()
    await vi.advanceTimersByTimeAsync(3000)

    expect(toast().exists()).toBe(true)
    await vi.advanceTimersByTimeAsync(1000)
    expect(toast().exists()).toBe(false)
  })

  it('[2][3] 알림을 누르면 창이 열리고 점과 알림이 사라진다', async () => {
    get.mockResolvedValue(done())
    await askThenClose()
    await answer()

    await toast().trigger('click')

    expect(useChatStore().open).toBe(true)
    expect(dot().exists()).toBe(false)
    expect(toast().exists()).toBe(false)
    expect(wrapper.find('.chat__bubble--ai').text()).toContain('제안서입니다')
  })

  it('[3] 버튼으로 열어도 점과 알림이 사라진다', async () => {
    get.mockResolvedValue(done())
    await askThenClose()
    await answer()

    await chatButton().trigger('click')

    expect(dot().exists()).toBe(false)
    expect(toast().exists()).toBe(false)
    expect(chatButton().attributes('aria-label')).toBe('입찰떡 AI에게 물어보기')
  })

  it('[3] 「AI와 분석하기」로 열어도 점이 사라진다', async () => {
    get.mockResolvedValue(done())
    await askThenClose()
    await answer()

    await openWith()

    expect(dot().exists()).toBe(false)
  })

  it('[3] 창이 열려 있을 때 온 답에는 점 · 알림이 없다', async () => {
    get.mockResolvedValue(done())
    post.mockResolvedValue({ questionId: 3, status: 'PENDING' })
    await mountWidget()
    await openWith()
    await submit('제출 서류가 무엇입니까')
    await answer()

    expect(wrapper.find('.chat__bubble--ai').exists()).toBe(true)
    expect(dot().exists()).toBe(false)
    expect(toast().exists()).toBe(false)
  })

  it('[5] 닫은 사이 실패 결과가 와도 점 · 알림이 없다', async () => {
    get.mockResolvedValue({ status: 'FAILED', errorMessage: '지금 AI를 쓸 수 없어요' })
    await askThenClose()
    await answer()

    expect(dot().exists()).toBe(false)
    expect(toast().exists()).toBe(false)
  })

  it('[5] 「답변 중지」로 버린 늦은 답에는 점 · 알림이 없다', async () => {
    get.mockResolvedValue(done())
    await askThenClose()
    useChatStore().stop()
    await answer()

    expect(dot().exists()).toBe(false)
    expect(toast().exists()).toBe(false)
  })

  it('[5] 알림이 떠 있는 동안 「대화 종료」하면 알림도 사라진다', async () => {
    get.mockResolvedValue(done())
    await askThenClose()
    await answer()
    expect(toast().exists()).toBe(true)

    useChatStore().end()
    await flushPromises()

    expect(toast().exists()).toBe(false)
    expect(status().exists()).toBe(true)
  })

  it('[5] 「대화 종료」와 로그아웃은 점을 지운다', async () => {
    get.mockResolvedValue(done())
    await askThenClose()
    await answer()
    expect(dot().exists()).toBe(true)

    useChatStore().end()
    await flushPromises()
    expect(dot().exists()).toBe(false)

    await openWith()
    await submit('둘째 질문')
    await flushPromises()
    await wrapper.find('.chat__close').trigger('click')
    await answer()
    expect(dot().exists()).toBe(true)

    useAuthStore().clear()
    await flushPromises()
    expect(dot().exists()).toBe(false)
  })
})

// 첫 질문은 FR-AI-01.19로 바뀐 글이다 (회사 정보 없이 공고문으로 답할 수 있는 질문)
describe('FR-AI-01.18 추천 질문 말투', () => {
  beforeEach(() => {
    get.mockReset()
    post.mockReset()
  })
  afterEach(() => {
    wrapper?.unmount()
    document.body.innerHTML = ''
  })

  const suggestTexts = () => wrapper.findAll('.chat__suggest button').map((b) => b.text())

  it('[1][4] 공고는 사용자 말투 5개', async () => {
    await mountWidget()
    await openWith()
    expect(suggestTexts()).toEqual([
      '참가 자격이 어떻게 되나요?',
      '마감까지 뭘 준비해야 하나요?',
      '지역 제한이 있나요?',
      '공동수급도 되나요?',
      '평가는 어떻게 하나요?',
    ])
  })

  it('[1][4] 사전규격은 사용자 말투 4개', async () => {
    await mountWidget()
    await openWith({ type: 'PRE_SPEC', no: 'PS1', title: '차세대 시스템 사전규격' })
    expect(suggestTexts()).toEqual([
      '참가 조건이 어떻게 되나요?',
      '어떤 서류를 준비해야 하나요?',
      '투입 인력 조건이 있나요?',
      '사업 내용을 요약해 주세요',
    ])
  })

  it('[1] 추천 질문은 하십시오체(「~십시오」 · 「~니까」)로 끝나지 않는다', async () => {
    await mountWidget()
    await openWith()
    suggestTexts().forEach((text) => expect(text).not.toMatch(/(십시오|니까)\??$/))
  })

  it('[2] 누르면 버튼 글 그대로 보내고 내 말풍선도 그 글이다', async () => {
    post.mockResolvedValue({ questionId: 9, status: 'PENDING' })
    get.mockResolvedValue({ status: 'PENDING' })
    await mountWidget()
    await openWith()

    await wrapper.findAll('.chat__suggest button')[0].trigger('click')
    await flushPromises()

    expect(post).toHaveBeenCalledWith('/ai/questions', {
      targetType: 'BID',
      targetNo: 'R1',
      question: '참가 자격이 어떻게 되나요?',
    })
    expect(wrapper.find('.chat__bubble--user').text()).toBe('참가 자격이 어떻게 되나요?')
  })

  it('[3] 입력 칸 안내 · 대상 표시는 하십시오체 그대로', async () => {
    await mountWidget()
    await openWith()
    expect(input().attributes('placeholder')).toBe('질문을 입력해 주십시오')
    expect(wrapper.find('.chat__suggest').attributes('aria-label')).toBe('추천 질문')
  })
})

describe('FR-AI-01.19 첫 추천 질문은 공고문으로 답할 수 있는 질문', () => {
  beforeEach(() => {
    get.mockReset()
    post.mockReset()
  })
  afterEach(() => {
    wrapper?.unmount()
    document.body.innerHTML = ''
  })

  const suggestTexts = () => wrapper.findAll('.chat__suggest button').map((b) => b.text())

  it('[1] 공고의 첫 추천 질문은 「참가 자격이 어떻게 되나요?」', async () => {
    await mountWidget()
    await openWith()
    expect(suggestTexts()[0]).toBe('참가 자격이 어떻게 되나요?')
  })

  it('[1] 사전규격의 첫 추천 질문은 「참가 조건이 어떻게 되나요?」', async () => {
    await mountWidget()
    await openWith({ type: 'PRE_SPEC', no: 'PS1', title: '차세대 시스템 사전규격' })
    expect(suggestTexts()[0]).toBe('참가 조건이 어떻게 되나요?')
  })

  it('[3] 공고 · 사전규격 추천 질문 어디에도 「우리 회사」가 없다', async () => {
    await mountWidget()
    await openWith()
    const bid = suggestTexts()
    wrapper.unmount()
    document.body.innerHTML = ''
    await mountWidget()
    await openWith({ type: 'PRE_SPEC', no: 'PS1', title: '차세대 시스템 사전규격' })
    ;[...bid, ...suggestTexts()].forEach((text) => expect(text).not.toContain('우리 회사'))
  })

  it('[2] 첫 추천 질문을 누르면 그 글 그대로 보낸다', async () => {
    post.mockResolvedValue({ questionId: 9, status: 'PENDING' })
    get.mockResolvedValue({ status: 'PENDING' })
    await mountWidget()
    await openWith({ type: 'PRE_SPEC', no: 'PS1', title: '차세대 시스템 사전규격' })

    await wrapper.findAll('.chat__suggest button')[0].trigger('click')
    await flushPromises()

    expect(post).toHaveBeenCalledWith('/ai/questions', {
      targetType: 'PRE_SPEC',
      targetNo: 'PS1',
      question: '참가 조건이 어떻게 되나요?',
    })
    expect(wrapper.find('.chat__bubble--user').text()).toBe('참가 조건이 어떻게 되나요?')
  })
})
