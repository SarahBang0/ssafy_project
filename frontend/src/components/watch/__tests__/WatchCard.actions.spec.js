import { mount } from '@vue/test-utils'
import { afterEach, describe, expect, it, vi } from 'vitest'
import { createMemoryHistory, createRouter } from 'vue-router'

import WatchCard from '@/components/watch/WatchCard.vue'

// FR-WATCH-03.8 WatchCard의 새 props: busy(해제 요청 중 잠금), unwatchError(해제 실패 안내)
// (docs/tdd/FR-WATCH-03/FR-WATCH-03.8.md 케이스 6·7의 카드 쪽)
vi.mock('@/api/watches', () => ({
  saveBidMemo: vi.fn(),
  savePreSpecMemo: vi.fn(),
}))

const NOW = new Date('2026-12-03T10:00:00+09:00')
const UNWATCH_FAILED = '찜을 해제하지 못했어요'

const item = {
  watchId: 11,
  targetType: 'BID',
  bid: {
    bidNoticeNo: 'R26BK01774739',
    bidNoticeOrd: '000',
    title: '2026년 스마트 민원 안내 시스템 구축 용역',
    demandAgencyName: '○○광역시 ○○구',
    estimatedPrice: 120000000,
    budgetAmount: null,
    closeAt: '2026-12-05T17:00:00+09:00',
    noticeKind: '등록공고',
    isNegotiation: false,
    watched: true,
  },
  preSpec: null,
  memo: null,
  stage: 'NOTICE',
  gaveUpAt: null,
  closeAt: '2026-12-05T17:00:00+09:00',
  closed: false,
  canceled: false,
  fromPreSpec: false,
}

let wrapper

afterEach(() => {
  wrapper?.unmount()
  wrapper = undefined
})

async function mountCard(props = {}) {
  const router = createRouter({
    history: createMemoryHistory(),
    routes: [
      { path: '/', component: { template: '<div />' } },
      { path: '/bids/:bidNo', component: { template: '<div />' } },
    ],
  })
  router.push('/')
  await router.isReady()
  wrapper = mount(WatchCard, { props: { item, now: NOW, ...props }, global: { plugins: [router] } })
  return wrapper
}

const unwatchButton = () => wrapper.findAll('button').find((b) => b.text().includes('찜 해제'))

describe('FR-WATCH-03.8 WatchCard busy·unwatchError', () => {
  it('[6] busy가 true이면 「♥ 찜 해제」 버튼이 잠긴다(disabled)', async () => {
    await mountCard({ busy: true })

    expect(unwatchButton().element.disabled).toBe(true)
  })

  it('[6] busy가 true일 때 누르려 해도 unwatch를 보내지 않는다', async () => {
    await mountCard({ busy: true })

    await unwatchButton().trigger('click')

    expect(wrapper.emitted('unwatch')).toBeUndefined()
  })

  it('[6] busy가 없으면(기본) 「♥ 찜 해제」 버튼이 잠기지 않고 누르면 unwatch(item)을 보낸다', async () => {
    await mountCard()

    await unwatchButton().trigger('click')

    expect(unwatchButton().element.disabled).toBe(false)
    expect(wrapper.emitted('unwatch')).toEqual([[item]])
  })

  it('[7] unwatchError가 있으면 그 글자가 카드 안에 보인다', async () => {
    await mountCard({ unwatchError: UNWATCH_FAILED })

    expect(wrapper.text()).toContain(UNWATCH_FAILED)
  })

  it('[7] unwatchError가 비어 있으면(기본·빈 글자) 안내는 없다', async () => {
    await mountCard({ unwatchError: '' })

    expect(wrapper.text()).not.toContain(UNWATCH_FAILED)
  })

  it('[7] unwatchError가 있어도 「♥ 찜 해제」 버튼은 잠기지 않는다(다시 시도할 수 있다)', async () => {
    await mountCard({ unwatchError: UNWATCH_FAILED, busy: false })

    expect(unwatchButton().element.disabled).toBe(false)
  })
})
