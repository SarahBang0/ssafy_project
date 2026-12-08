import { flushPromises, mount } from '@vue/test-utils'
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest'
import { createMemoryHistory, createRouter } from 'vue-router'

import { askQuestion } from '@/api/ai'
import ApiError from '@/api/ApiError'
import { getWatches } from '@/api/watches'
import HomeAiBox from '@/components/home/HomeAiBox.vue'
import { useAuthStore } from '@/stores/auth'
import { useChatStore } from '@/stores/chat'

vi.mock('@/api/ai')
vi.mock('@/api/watches')

// FR-AI-01.14 로그인 메인 「AI에게 묻기」 상자 (수용 기준 1~6, 「크게 보기」는 프론트 정한 것 7번).
// 찜 목록은 07 WatchItem 모양. 질문 접수는 챗 스토어(FR-AI-01.13)를 그대로 쓰고 askQuestion만 목이다.

const bidItem = {
  watchId: 1,
  targetType: 'BID',
  bid: {
    bidNoticeNo: 'R26BK00000001',
    title: '시청 홈페이지 고도화',
    demandAgencyName: '○○시',
    estimatedPrice: 100000000,
    closeAt: '2026-12-20T10:00:00+09:00',
  },
  preSpec: null,
}
const preSpecItem = {
  watchId: 2,
  targetType: 'PRE_SPEC',
  bid: null,
  preSpec: { preSpecNo: 'R26BD00000002', title: '도서관 통합 시스템', budgetAmount: 50000000 },
}
const page = (items) => ({ items, page: 1, size: 20, totalCount: items.length })

let wrapper

beforeEach(() => {
  vi.mocked(getWatches).mockReset()
  vi.mocked(askQuestion)
    .mockReset()
    .mockReturnValue(new Promise(() => {}))
  useAuthStore().setLogin({ accessToken: 'a', member: { id: 1, name: '홍길동' } })
})

afterEach(() => {
  wrapper?.unmount()
  wrapper = undefined
})

async function mountBox() {
  const router = createRouter({
    history: createMemoryHistory(),
    routes: [{ path: '/:pathMatch(.*)*', component: { template: '<div />' } }],
  })
  wrapper = mount(HomeAiBox, { global: { plugins: [router] }, attachTo: document.body })
  await flushPromises()
  return wrapper
}

const select = (w) => w.find('[data-testid="home-ai-select"]')
const input = (w) => w.find('input[aria-label="AI에게 물을 질문"]')
const button = (w, text) => w.findAll('button').find((b) => b.text() === text)

async function pick(w, key) {
  await select(w).setValue(key)
  await flushPromises()
}

describe('HomeAiBox (FR-AI-01.14)', () => {
  it('[1] 찜한 공고·사전규격을 size=20으로 불러 「[공고] 제목」·「[사전규격] 제목」으로 고르게 한다', async () => {
    vi.mocked(getWatches).mockResolvedValue(page([bidItem, preSpecItem]))
    const w = await mountBox()

    expect(getWatches).toHaveBeenCalledWith({ size: 20 })
    expect(w.text()).toContain('입찰떡 AI')
    const labels = select(w)
      .findAll('option')
      .map((o) => o.text())
    expect(labels).toEqual([
      '사업을 골라 주십시오',
      '[공고] 시청 홈페이지 고도화',
      '[사전규격] 도서관 통합 시스템',
    ])
  })

  it('[2] 찜이 없으면 안내와 「공고 검색」 링크이고 입력·제안 질문이 막힌다', async () => {
    vi.mocked(getWatches).mockResolvedValue(page([]))
    const w = await mountBox()

    const empty = w.find('[data-testid="home-ai-empty"]')
    expect(empty.text()).toContain(
      '찜한 사업이 없습니다. 공고를 찜하면 여기서 바로 물어볼 수 있습니다',
    )
    expect(empty.find('a').attributes('href')).toBe('/bids')
    expect(input(w).attributes('disabled')).toBeDefined()
    expect(button(w, '사업 내용을 요약해 주십시오').attributes('disabled')).toBeDefined()
  })

  it('[3] 공고를 골라 질문을 쓰고 Enter를 누르면 창이 그 공고로 열리고 질문이 접수되며, 상자 안에는 답을 그리지 않는다', async () => {
    vi.mocked(getWatches).mockResolvedValue(page([bidItem, preSpecItem]))
    const w = await mountBox()
    const chat = useChatStore()

    await pick(w, 'BID:R26BK00000001')
    await input(w).setValue('  지역 제한이 있습니까 ')
    await input(w).trigger('keydown', { key: 'Enter' })
    await flushPromises()

    expect(askQuestion).toHaveBeenCalledWith({
      targetType: 'BID',
      targetNo: 'R26BK00000001',
      question: '지역 제한이 있습니까',
    })
    expect(chat.open).toBe(true)
    expect(chat.target).toMatchObject({
      type: 'BID',
      no: 'R26BK00000001',
      title: '시청 홈페이지 고도화',
    })
    expect(input(w).element.value).toBe('')
    expect(w.text()).not.toContain('답변을 준비하고 있습니다')
  })

  it('[3] 사전규격을 골라 제안 질문을 누르면 바로 그 사전규격으로 접수된다', async () => {
    vi.mocked(getWatches).mockResolvedValue(page([bidItem, preSpecItem]))
    const w = await mountBox()

    await pick(w, 'PRE_SPEC:R26BD00000002')
    await button(w, '준비할 서류가 무엇입니까').trigger('click')
    await flushPromises()

    expect(askQuestion).toHaveBeenCalledWith({
      targetType: 'PRE_SPEC',
      targetNo: 'R26BD00000002',
      question: '준비할 서류가 무엇입니까',
    })
    expect(useChatStore().open).toBe(true)
  })

  it('[4] 사업을 고르지 않고 보내면 「물어볼 사업을 골라 주십시오」이고 요청이 가지 않으며 창도 열리지 않는다', async () => {
    vi.mocked(getWatches).mockResolvedValue(page([bidItem]))
    const w = await mountBox()

    await button(w, '참가 자격 조건이 있습니까').trigger('click')
    await flushPromises()

    expect(w.find('[role="alert"]').text()).toBe('물어볼 사업을 골라 주십시오')
    expect(askQuestion).not.toHaveBeenCalled()
    expect(useChatStore().open).toBe(false)
  })

  it('[5] 서버가 429 AI_QUESTION_IN_PROGRESS면 창의 대화에 기존 안내가 들어간다', async () => {
    vi.mocked(getWatches).mockResolvedValue(page([bidItem]))
    vi.mocked(askQuestion).mockRejectedValue(
      new ApiError({ code: 'AI_QUESTION_IN_PROGRESS', message: '서버 메시지', status: 429 }),
    )
    const w = await mountBox()

    await pick(w, 'BID:R26BK00000001')
    await button(w, '사업 내용을 요약해 주십시오').trigger('click')
    await flushPromises()

    expect(useChatStore().messages.at(-1).text).toBe(
      '이전 질문의 답변을 아직 만드는 중입니다. 잠시 후 다시 시도해 주십시오',
    )
  })

  it('[6] 찜 목록을 못 부르면 안내와 「다시 시도」이고, 다시 시도가 성공하면 고르기가 나온다', async () => {
    vi.mocked(getWatches)
      .mockRejectedValueOnce(new ApiError({ code: 'INTERNAL_ERROR', message: 'x', status: 500 }))
      .mockResolvedValueOnce(page([bidItem]))
    const w = await mountBox()

    expect(w.text()).toContain('찜한 사업을 불러오지 못했습니다')
    expect(input(w).attributes('disabled')).toBeDefined()
    await button(w, '다시 시도').trigger('click')
    await flushPromises()

    expect(getWatches).toHaveBeenCalledTimes(2)
    expect(select(w).exists()).toBe(true)
  })

  it('「크게 보기」는 챗봇 창을 열고, 고른 사업이 있으면 그 대상으로 연다', async () => {
    vi.mocked(getWatches).mockResolvedValue(page([bidItem]))
    const w = await mountBox()
    const chat = useChatStore()

    await button(w, '크게 보기').trigger('click')
    expect(chat.open).toBe(true)
    expect(chat.target).toBeNull()

    chat.close()
    await pick(w, 'BID:R26BK00000001')
    await button(w, '크게 보기').trigger('click')
    expect(chat.open).toBe(true)
    expect(chat.target?.no).toBe('R26BK00000001')
    expect(askQuestion).not.toHaveBeenCalled()
  })
})
