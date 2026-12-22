// FR-MYPAGE-01.10 (디자인 시안 v2): 입찰 관리(찜 · 보드 · 요약) 문구를 하십시오체로 바꿔(…어요 → …습니다) 기대 글자를 고침. 확인하는 동작은 그대로다.
// FR-MATCH-01.26(12/08): 맞춤 공고가 카드에서 줄로 바뀌어 .bid-card → .bid-row (선택자만 고침)
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest'
import { flushPromises, mount } from '@vue/test-utils'
import { RouterView } from 'vue-router'

import ApiError from '@/api/ApiError'
import { refresh } from '@/api/auth'
import { getRecommendedBids } from '@/api/recommended'
import { unwatchBid, watchBid } from '@/api/watches'
import {
  confirmRemove,
  heartOf,
  hold,
  LOGIN_DIALOG_TITLE,
  messageOf,
  stubVisualViewport,
  waitLoginDialogText,
} from '@/components/watch/__tests__/watchTestHelpers'
import router from '@/router'
import { useAuthStore } from '@/stores/auth'

// FR-MATCH-01.16 맞춤 공고 탭 찜 하트 (체크리스트 1~7, 8은 기존 테스트, 9는 사람이 본다)
// 실제 라우터로 /recommended를 열고, 맞춤 공고 API는 부를 때마다 그 주소의 목록을 바로 돌려주는 목이다.
// 찜 API는 목이고, hold로 붙잡아 테스트가 원하는 때 푼다.
vi.mock('@/api/auth')
vi.mock('@/api/recommended')
vi.mock('@/api/watches', () => ({
  watchBid: vi.fn(),
  unwatchBid: vi.fn(),
  watchPreSpec: vi.fn(),
  unwatchPreSpec: vi.fn(),
}))

const member = {
  id: 1,
  name: '홍길동',
  email: 'a@b.com',
  role: 'OWNER',
  companyId: 10,
  companyName: '테스트(주)',
}
const NO_1 = 'R26BK00000001'
const LABEL_OFF = '찜하기'
const LABEL_ON = '찜 해제'

function bid(n, overrides = {}) {
  return {
    bidNoticeNo: `R26BK0000000${n}`,
    bidNoticeOrd: '000',
    title: `공고 ${n}`,
    demandAgencyName: '○○시',
    estimatedPrice: 120000000,
    budgetAmount: null,
    closeAt: '2099-12-05T17:00:00+09:00',
    noticeKind: '등록공고',
    isNegotiation: false,
    watched: false,
    score: 1,
    ...overrides,
  }
}

// 서버가 돌려줄 목록. 테스트가 바꿔 두면 다음 호출부터 그 목록이 온다.
let serverItems

// 실제 응답처럼 호출마다 새 배열·새 객체다
function body() {
  return {
    items: serverItems.map((item) => ({ ...item })),
    page: 1,
    size: 20,
    totalCount: serverItems.length,
    collectedAt: '2026-12-03T10:00:00+09:00',
  }
}

let wrapper

async function mountAt(path) {
  await router.push('/')
  await router.push(path)
  wrapper = mount(RouterView, { attachTo: document.body, global: { plugins: [router] } })
  await flushPromises()
}

const cards = () => wrapper.findAll('.bid-row')
const labelOf = (card) => heartOf(card).attributes('aria-label')

async function press(card) {
  await heartOf(card).trigger('click')
  await flushPromises()
}

const serverError = () =>
  new ApiError({ code: 'INTERNAL_ERROR', message: '서버 메시지', status: 500 })

beforeEach(() => {
  vi.resetAllMocks()
  stubVisualViewport()
  serverItems = [bid(1), bid(2)]
  vi.mocked(refresh).mockResolvedValue({ accessToken: 'a', member })
  vi.mocked(getRecommendedBids).mockImplementation(() => Promise.resolve(body()))
})

afterEach(async () => {
  wrapper?.unmount()
  wrapper = undefined
  vi.unstubAllGlobals()
  await router.replace('/')
})

describe('RecommendedBidsTab 찜 하트 (FR-MATCH-01.16)', () => {
  it('[1] 빈 하트를 누르면 watchBid가 그 공고번호로 한 번 불리고 그 카드만 「찜 해제」가 된다', async () => {
    hold(watchBid)
    await mountAt('/recommended')

    await press(cards()[0])

    expect(watchBid).toHaveBeenCalledTimes(1)
    expect(watchBid).toHaveBeenCalledWith(NO_1)
    expect(unwatchBid).not.toHaveBeenCalled()
    expect(labelOf(cards()[0])).toBe(LABEL_ON)
    expect(labelOf(cards()[1])).toBe(LABEL_OFF)
  })

  it('[2] 찬 하트를 누르면 unwatchBid가 불리고 「찜하기」가 된다', async () => {
    serverItems = [bid(1, { watched: true }), bid(2)]
    hold(unwatchBid)
    await mountAt('/recommended')

    await press(cards()[0])
    await confirmRemove()

    expect(unwatchBid).toHaveBeenCalledWith(NO_1)
    expect(watchBid).not.toHaveBeenCalled()
    expect(labelOf(cards()[0])).toBe(LABEL_OFF)
  })

  it('[3] 요청 중에는 하트가 aria-busy이고 다시 눌러도 요청은 하나다. 끝나면 aria-busy가 풀린다', async () => {
    const request = hold(watchBid)
    await mountAt('/recommended')

    await press(cards()[0])
    await press(cards()[0])

    expect(watchBid).toHaveBeenCalledTimes(1)
    expect(heartOf(cards()[0]).attributes('aria-busy')).toBe('true')
    expect(heartOf(cards()[1]).attributes('aria-busy')).not.toBe('true')

    request.resolve({ watchId: 1, stage: 'NOTICE' })
    await flushPromises()

    expect(heartOf(cards()[0]).attributes('aria-busy')).not.toBe('true')
    expect(labelOf(cards()[0])).toBe(LABEL_ON)
  })

  it.each([
    ['500', '찜하지 못했습니다', serverError()],
    [
      '404 BID_NOT_FOUND',
      '찾을 수 없는 공고입니다',
      new ApiError({ code: 'BID_NOT_FOUND', message: 'x', status: 404 }),
    ],
  ])(
    '[4] %s로 실패하면 하트가 되돌아가고 누른 카드에만 「%s」가 보인다',
    async (_l, text, error) => {
      const request = hold(watchBid)
      await mountAt('/recommended')
      await press(cards()[0])

      request.reject(error)
      await flushPromises()

      expect(labelOf(cards()[0])).toBe(LABEL_OFF)
      expect(messageOf(cards()[0])).toBe(text)
      expect(messageOf(cards()[1])).toBe('')
    },
  )

  it('[4] 찜 해제가 실패하면 찬 하트로 되돌아가고 「찜을 해제하지 못했습니다」가 보인다', async () => {
    serverItems = [bid(1, { watched: true }), bid(2)]
    const request = hold(unwatchBid)
    await mountAt('/recommended')
    await press(cards()[0])
    await confirmRemove()

    request.reject(serverError())
    await flushPromises()

    expect(labelOf(cards()[0])).toBe(LABEL_ON)
    expect(messageOf(cards()[0])).toBe('찜을 해제하지 못했습니다')
  })

  it('[5] 실패 문구가 보이는 하트를 다시 누르면 문구가 지워진다', async () => {
    const first = hold(watchBid)
    await mountAt('/recommended')
    await press(cards()[0])
    first.reject(serverError())
    await flushPromises()
    hold(watchBid)

    await press(cards()[0])

    expect(messageOf(cards()[0])).toBe('')
  })

  it('[6] 로그인이 비어 있으면 찜 요청 없이 「로그인하면 찜할 수 있습니다」 창이 열린다', async () => {
    await mountAt('/recommended')
    useAuthStore().clear()
    await flushPromises()

    await press(cards()[0])

    expect(watchBid).not.toHaveBeenCalled()
    expect(labelOf(cards()[0])).toBe(LABEL_OFF)
    expect(await waitLoginDialogText()).toContain(LOGIN_DIALOG_TITLE)
  })

  it('[7] 하트를 바꾼 뒤 정렬을 바꿔 다시 받으면 누른 값이 지워지고 서버 watched를 따른다', async () => {
    hold(watchBid)
    await mountAt('/recommended')
    await press(cards()[0])
    expect(labelOf(cards()[0])).toBe(LABEL_ON)

    await router.push('/recommended?sort=closeAt') // 서버는 여전히 watched=false
    await flushPromises()

    expect(getRecommendedBids).toHaveBeenCalledTimes(2)
    expect(labelOf(cards()[0])).toBe(LABEL_OFF)
  })

  it('[7] 실패 문구가 있는 채로 쪽을 바꿔 다시 받으면 문구가 지워지고, 서버가 watched true로 주면 찬 하트다', async () => {
    const request = hold(watchBid)
    await mountAt('/recommended')
    await press(cards()[0])
    request.reject(serverError())
    await flushPromises()
    expect(messageOf(cards()[0])).toBe('찜하지 못했습니다')

    serverItems = [bid(1, { watched: true }), bid(2)]
    await router.push('/recommended?page=2')
    await flushPromises()

    expect(messageOf(cards()[0])).toBe('')
    expect(labelOf(cards()[0])).toBe(LABEL_ON)
  })
})
