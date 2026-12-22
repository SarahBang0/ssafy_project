import { mount } from '@vue/test-utils'
import { afterEach, describe, expect, it, vi } from 'vitest'
import { createMemoryHistory, createRouter } from 'vue-router'

import WatchCard from '@/components/watch/WatchCard.vue'

// FR-MYPAGE-01.2 7번 WatchCard의 새 prop readonly (입찰 관리 요약이 쓴다). 기존 WatchCard*.spec.js는 readonly를 주지 않은 동작을 지킨다.
vi.mock('@/api/watches', () => ({
  saveBidMemo: vi.fn(),
  savePreSpecMemo: vi.fn(),
}))

const NOW = new Date('2026-12-03T10:00:00+09:00')
const TITLE = '2026년 스마트 민원 안내 시스템 구축 용역'

const bidItem = {
  watchId: 11,
  targetType: 'BID',
  bid: {
    bidNoticeNo: 'R26BK01774739',
    bidNoticeOrd: '000',
    title: TITLE,
    demandAgencyName: '○○광역시 ○○구',
    estimatedPrice: 120000000,
    budgetAmount: null,
    closeAt: '2026-12-05T17:00:00+09:00',
    noticeKind: '등록공고',
    isNegotiation: false,
    watched: true,
  },
  preSpec: null,
  memo: '제안서 초안 12/02까지',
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

async function mountCard(props = {}, slots = {}) {
  const router = createRouter({
    history: createMemoryHistory(),
    routes: [
      { path: '/', component: { template: '<div />' } },
      { path: '/bids/:bidNo', component: { template: '<div />' } },
    ],
  })
  router.push('/')
  await router.isReady()
  wrapper = mount(WatchCard, {
    props: { item: bidItem, now: NOW, ...props },
    slots,
    global: { plugins: [router] },
  })
  return wrapper
}

const buttonByText = (text) => wrapper.findAll('button').find((b) => b.text().includes(text))

describe('FR-MYPAGE-01.2 WatchCard readonly', () => {
  it('[7] readonly이면 「♥ 찜 해제」 버튼이 없다', async () => {
    await mountCard({ readonly: true })

    expect(buttonByText('찜 해제')).toBeUndefined()
  })

  // FR-MYPAGE-01.30 83번(요구사항 변경): 입찰 현황 줄에는 메모와 「사전규격에서 넘어옴」 칩이 없다
  it('[7] readonly이면 메모가 있어도 메모 글 · 「수정」 · 입력창이 없고 「사전규격에서 넘어옴」 칩도 없다', async () => {
    await mountCard({ readonly: true, item: { ...bidItem, fromPreSpec: true } })

    expect(wrapper.text()).not.toContain('메모')
    expect(wrapper.text()).not.toContain('제안서 초안 12/02까지')
    expect(wrapper.text()).not.toContain('사전규격에서 넘어옴')
    expect(buttonByText('수정')).toBeUndefined()
    expect(wrapper.find('textarea').exists()).toBe(false)
  })

  it('[7] readonly는 여러 줄 메모도 그리지 않는다', async () => {
    await mountCard({ readonly: true, item: { ...bidItem, memo: '제안서 초안\n실적증명서' } })

    expect(wrapper.text()).not.toContain('제안서 초안')
    expect(wrapper.text()).not.toContain('실적증명서')
  })

  it.each([null, ''])('[7] readonly이고 메모가 %j이면 메모 줄 자체가 없다', async (memo) => {
    await mountCard({ readonly: true, item: { ...bidItem, memo } })

    expect(wrapper.text()).not.toContain('메모')
    expect(buttonByText('수정')).toBeUndefined()
  })

  it('[7] readonly여도 칩·D-day·제목 링크·정보 줄·actions 슬롯은 그대로다', async () => {
    await mountCard({ readonly: true }, { actions: '<button type="button">보드에서 보기</button>' })

    // FR-MYPAGE-01.14 (디자이너 검수 2차): 보드 단계 칩은 왼쪽 칸 단계 칩으로 옮겼다 (글자는 같다)
    expect(wrapper.findAll('[data-testid="watch-chip"]').map((c) => c.text())).toEqual([])
    expect(wrapper.find('[data-testid="watch-stage"]').text()).toBe('보드: 공고')
    expect(wrapper.find('[data-testid="dday-chip"]').text()).toBe('D-2')
    expect(wrapper.find('a').attributes('href')).toBe('/bids/R26BK01774739')
    expect(wrapper.find('[data-testid="watch-info"]').text()).toContain('○○광역시 ○○구')
    expect(buttonByText('보드에서 보기')).toBeDefined()
  })

  it('[7] readonly를 안 주면(기본) 기존처럼 「♥ 찜 해제」·「수정」이 있다 (회귀)', async () => {
    await mountCard()

    expect(buttonByText('찜 해제')).toBeDefined()
    expect(buttonByText('수정')).toBeDefined()
    expect(wrapper.text()).toContain('메모: 제안서 초안 12/02까지')
  })

  it('[7] readonly이고 메모 없는 기본 카드는 「메모 없음」이 있다 (회귀 대조)', async () => {
    await mountCard({ item: { ...bidItem, memo: null } })

    expect(wrapper.text()).toContain('메모 없음')
  })
})

describe('WatchCard 읽기 전용 단계 배지 색 (FR-MYPAGE-01.30 2차)', () => {
  it('사전규격 → 결과가 보드 칩과 같은 단계 색(step-1 ~ 5)이다', async () => {
    const stages = ['PRE_SPEC', 'NOTICE', 'PREP', 'BID', 'RESULT']
    for (const [index, stage] of stages.entries()) {
      await mountCard({ item: { ...bidItem, stage }, readonly: true })
      expect(wrapper.find('[data-testid="watch-stage"]').classes()).toContain(
        `ui-chip--step-${index + 1}`,
      )
      wrapper.unmount()
    }
  })
})
