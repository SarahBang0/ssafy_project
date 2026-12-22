import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest'
import { RouterLinkStub, flushPromises, mount } from '@vue/test-utils'
import { createMemoryHistory, createRouter } from 'vue-router'

import ApiError from '@/api/ApiError'
import http from '@/api/http'
import BidQualification from '@/components/biddetail/BidQualification.vue'
import { EXPLAIN_DONE, QUALIFICATION } from '@/components/biddetail/__tests__/qualificationFixtures'
import ChatWidget from '@/components/chat/ChatWidget.vue'
import { useAuthStore } from '@/stores/auth'
import { useChatStore } from '@/stores/chat'

// FR-AI-01.21 자격 검사 AI 설명이 도는 동안의 챗봇 안내
vi.mock('@/api/http', () => ({ default: { get: vi.fn(), post: vi.fn() } }))

const QUALIFYING = '자격 검사 중입니다. 잠시 뒤 질문해 주십시오'
const BUSY = '이전 질문의 답변을 아직 만드는 중입니다. 잠시 후 다시 시도해 주십시오'
const HINT = '자격 검사 중입니다. 끝나면 질문할 수 있습니다'
const busy = (questionId) =>
  new ApiError({
    code: 'AI_QUESTION_IN_PROGRESS',
    status: 429,
    details: questionId ? { questionId } : undefined,
  })

let chatWrapper
let section
// explain: 설명 접수 응답(Promise), chatError: 챗봇 질문이 받는 429
async function mountBoth({ explain, chatError }) {
  http.get.mockImplementation(async (url) =>
    url.endsWith('/qualification')
      ? structuredClone(QUALIFICATION)
      : { ...structuredClone(EXPLAIN_DONE) },
  )
  http.post.mockImplementation((url) =>
    url.endsWith('/explain') ? explain : Promise.reject(chatError),
  )
  useAuthStore().setLogin({ accessToken: 'a', member: {} })
  const router = createRouter({
    history: createMemoryHistory(),
    routes: [{ path: '/:any(.*)*', component: { template: '<div />' } }],
  })
  await router.push('/bids/R1')
  section = mount(BidQualification, {
    props: { bidNo: 'R1' },
    global: { plugins: [router], stubs: { RouterLink: RouterLinkStub } },
  })
  chatWrapper = mount(ChatWidget, { attachTo: document.body, global: { plugins: [router] } })
  useChatStore().showWith({ type: 'BID', no: 'R1', title: '공고', summary: '' })
  await flushPromises()
}
async function ask() {
  await chatWrapper.find('.chat__input').setValue('질문')
  await chatWrapper.find('form').trigger('submit')
  await flushPromises()
}
const failedText = () => chatWrapper.find('.chat__failed-text').text()
const hint = () => chatWrapper.find('[data-testid="chat-qualifying"]').text()

describe('FR-AI-01.21 자격 검사 중 안내', () => {
  beforeEach(() => vi.useFakeTimers())
  afterEach(() => {
    section?.unmount()
    section = null
    chatWrapper?.unmount()
    document.body.innerHTML = ''
    http.get.mockReset()
    http.post.mockReset()
    vi.useRealTimers()
  })

  it('[10] 429의 번호가 자격 검사 설명의 번호면 상세를 떠난 뒤에도 자격 검사 문구다', async () => {
    await mountBoth({ explain: Promise.resolve({ questionId: 11 }), chatError: busy(11) })
    section.unmount()
    section = null
    await flushPromises()
    expect(hint()).toBe('')

    await ask()

    expect(failedText()).toBe(QUALIFYING)
  })

  it('[10] 번호가 다르면 지금 문구 그대로다', async () => {
    await mountBoth({ explain: Promise.resolve({ questionId: 11 }), chatError: busy(99) })

    await ask()

    expect(failedText()).toBe(BUSY)
    expect(chatWrapper.find('.chat__retry').text()).toBe('다시 시도')
  })

  it('[10] 번호를 받기 전에 설명을 요청 중이면 자격 검사 문구다', async () => {
    await mountBoth({ explain: new Promise(() => {}), chatError: busy(11) })

    await ask()

    expect(failedText()).toBe(QUALIFYING)
  })

  it('[11] 설명이 도는 동안 입력칸 위에 안내가 있고 입력은 막지 않으며, 끝나면 사라진다', async () => {
    await mountBoth({ explain: Promise.resolve({ questionId: 11 }), chatError: busy(11) })
    expect(hint()).toBe(HINT)
    expect(chatWrapper.find('.chat__input').attributes('disabled')).toBeUndefined()

    await vi.advanceTimersByTimeAsync(2000)
    await flushPromises()

    expect(hint()).toBe('')
  })
})
