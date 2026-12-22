// FR-USER-02.11 (디자인 시안 v2): 빈 · 오류 안내 문구를 하십시오체로 바꿔(…어요 → …습니다, …세요 → …십시오) 기대 글자를 고침. 확인하는 동작은 그대로다.
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest'
import { flushPromises, mount } from '@vue/test-utils'
import { RouterView } from 'vue-router'

import ApiError from '@/api/ApiError'
import { refresh } from '@/api/auth'
import { getRecommendedBids, getRecommendedPreSpecs } from '@/api/recommended'
import BidCardSkeleton from '@/components/BidCardSkeleton.vue'
import router from '@/router'
import { SECTION_COLLECTED_KEY } from '@/utils/sectionShell'

// FR-MATCH-01.14 맞춤 공고 탭 (체크리스트 1~11, 12는 사람이 본다)
// 실제 라우터(@/router)로 /recommended…를 열고, getRecommendedBids는 호출마다 테스트가 쥔 deferred를 돌려주는 목이다.
vi.mock('@/api/auth')
// 빈 목록 안내(FR-MATCH-01.15)가 부르는 내 조건 API. 값을 정하지 않아 [10]은 「표시할 공고가 없습니다」 쪽이다
vi.mock('@/api/companies')
vi.mock('@/api/recommended')

const member = {
  id: 1,
  name: '홍길동',
  email: 'a@b.com',
  role: 'OWNER',
  companyId: 10,
  companyName: '테스트(주)',
}
const COLLECTED_AT = '2026-12-03T10:00:00+09:00'

function deferred() {
  let resolve
  let reject
  const promise = new Promise((res, rej) => {
    resolve = res
    reject = rej
  })
  return { promise, resolve, reject }
}

// 07 BidSummary + score. 제목으로 카드를 구분한다.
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

function body(overrides = {}) {
  return {
    items: [bid(1, { score: 3 }), bid(2, { score: 2 }), bid(3, { score: 1 })],
    page: 1,
    size: 20,
    totalCount: 3,
    collectedAt: COLLECTED_AT,
    ...overrides,
  }
}

let requests
let reportedCollectedAt = []
let wrapper

const calls = () => vi.mocked(getRecommendedBids).mock.calls.map(([params]) => params)
const url = () => router.currentRoute.value.fullPath

async function mountAt(path) {
  await router.push('/')
  await router.push(path)
  reportedCollectedAt = []
  wrapper = mount(RouterView, {
    attachTo: document.body,
    global: {
      plugins: [router],
      provide: { [SECTION_COLLECTED_KEY]: (value) => reportedCollectedAt.push(value) },
    },
  })
  await flushPromises()
}

async function answer(index, response = body()) {
  expect(requests.length, `${index + 1}번째 호출이 있어야 한다`).toBeGreaterThan(index)
  requests[index].resolve(response)
  await flushPromises()
}

async function fail(index, error) {
  expect(requests.length, `${index + 1}번째 호출이 있어야 한다`).toBeGreaterThan(index)
  requests[index].reject(error)
  await flushPromises()
}

// 이동이 끝나고 화면이 갱신될 때까지 기다린다
async function settleAt(path) {
  await vi.waitFor(() => expect(url()).toBe(path))
  await flushPromises()
}

// FR-MATCH-01.26(12/08)에서 고친 것 (구조 · 문구만, 부른 값 · 주소 기대값은 그대로):
// 정렬 탭 → 고르기(select), 카드 → 줄(.bid-row, 「n개 일치」는 줄 왼쪽 글자 → 01.64 바뀜 2로 없앰), 로딩 · 쪽 초과 문구 하십시오체, 스켈레톤 감싸개 선택자.
// FR-BID-01.39(12/11): select → UiSelect. 고른 글자 · 항목 누르기로 조작만 바꿨다 (기대값은 그대로)
// FR-MATCH-02.7 R3(배포 검수 2차): 정렬 이름 「마감순」 → 「마감 임박순」으로 기대 글자만 고쳤다 (값 closeAt · 주소 · 요청은 그대로).
const SORT_LABELS = ['일치 많은순', '마감 임박순', '금액 높은순']
const sortField = () => wrapper.find('.ui-select__field')
// 옛 탭처럼 선택 상태를 [일치 많은순, 마감 임박순, 금액 높은순] 순서의 'true'/'false'로 돌려준다
const sortTabs = () =>
  SORT_LABELS.map((label) => ({
    attributes: () => String(sortField().text() === label),
  }))
// 옛 「탭 누르기」 = 칸을 열고 그 정렬 항목 누르기
const sortTab = (label) => ({
  trigger: async () => {
    await sortField().trigger('click')
    await wrapper
      .findAll('[role="option"]')
      .find((o) => o.text() === label)
      .trigger('click')
  },
})
const pageButton = (n) =>
  wrapper.findAll('.list-pagination button').find((b) => b.text() === String(n))
const hasPagination = () => wrapper.find('.list-pagination').exists()
const cardTitles = () => wrapper.findAll('h3').map((h) => h.text())
// 01.24: 틀이 맞춤 조건 줄(h2·role=status·「다시 시도」)을 같이 그리므로 탭 안(section)에서만 찾는다
const tabArea = () => wrapper.find('[data-testid="recommended-bids-tab"]')
const buttonByText = (text) =>
  tabArea()
    .findAll('button')
    .find((b) => b.text() === text)
const pill = () => wrapper.findAll('.v-chip').find((c) => c.text().endsWith('기준'))

beforeEach(() => {
  requests = []
  vi.mocked(refresh).mockResolvedValue({ accessToken: 'a', member })
  vi.mocked(getRecommendedBids).mockReset()
  vi.mocked(getRecommendedBids).mockImplementation(() => {
    const pending = deferred()
    requests.push(pending)
    return pending.promise
  })
  // 사전규격 탭(01.18)으로 떠나는 테스트가 그 탭을 그릴 때 부른다. 응답 없이 두어 이 파일의 검사에 섞이지 않게 한다
  vi.mocked(getRecommendedPreSpecs).mockReturnValue(new Promise(() => {}))
})

afterEach(async () => {
  wrapper?.unmount()
  wrapper = undefined
  await router.replace('/')
})

// FR-BID-02.25: 목록 한 쪽 8개로 고정해 요청에 size=8이 붙는다 (12/09 예진 지시 13-2)
// FR-MATCH-02.6 M2(1.5차): 맞춤 공고 탭은 한 쪽 7개라 요청 기대값을 size=7로 고침 (동작 검사는 그대로)
// → FR-BID-01.64 바뀜 6: 「n개 일치」 줄이 없어져 한 쪽 8개로 되돌아가 size=8로 고침.
describe('RecommendedBidsTab (FR-MATCH-01.14)', () => {
  describe('불러오기', () => {
    it('[1] ?sort=latest&page=abc는 { sort: score, page: 1 }로 한 번 부르고 주소는 그대로다', async () => {
      await mountAt('/recommended?sort=latest&page=abc')

      expect(calls()).toEqual([{ sort: 'score', page: 1, size: 8 }])
      expect(url()).toBe('/recommended?sort=latest&page=abc')
    })

    it('[1] 주소 쿼리가 바뀌면 다시 부르고, 뒤로 가면 앞 조건으로 또 부른다', async () => {
      await mountAt('/recommended')
      await router.push('/recommended?sort=price&page=3')
      await flushPromises()
      expect(calls()).toEqual([
        { sort: 'score', page: 1, size: 8 },
        { sort: 'price', page: 3, size: 8 },
      ])

      router.back()
      await settleAt('/recommended')

      expect(calls()).toEqual([
        { sort: 'score', page: 1, size: 8 },
        { sort: 'price', page: 3, size: 8 },
        { sort: 'score', page: 1, size: 8 },
      ])
    })

    it.each([
      ['사전규격 탭', '/recommended/pre-specs?page=2'],
      ['다른 화면', '/me/watches?page=2'],
    ])('[1] %s으로 떠나면 맞춤 공고를 다시 부르지 않는다', async (_label, path) => {
      await mountAt('/recommended?sort=price')
      await answer(0)

      await router.push(path)
      await settleAt(path)

      expect(calls()).toEqual([{ sort: 'price', page: 1, size: 8 }])
    })
  })

  describe('로딩', () => {
    it('[2] 응답 전에는 role=status 문구와 스켈레톤 4개(aria-hidden)가 있고 건수·알약은 없다', async () => {
      await mountAt('/recommended')

      expect(tabArea().find('[role="status"]').text()).toBe('공고를 불러오는 중입니다')
      const skeletons = wrapper.findAllComponents(BidCardSkeleton)
      expect(skeletons).toHaveLength(4)
      expect(wrapper.find('.v-row').attributes('aria-hidden')).toBe('true')
      expect(wrapper.text()).not.toMatch(/\d건/)
      expect(pill()).toBeUndefined()
    })

    it('[2] 응답이 오면 로딩 문구와 스켈레톤이 사라진다', async () => {
      await mountAt('/recommended')
      await answer(0)

      expect(tabArea().find('[role="status"]').exists()).toBe(false)
      expect(wrapper.findAllComponents(BidCardSkeleton)).toHaveLength(0)
    })
  })

  describe('실패', () => {
    it('[3] 실패하면 RetryNotice가 보이고, 다시 시도는 응답이 올 때까지 막혔다가 성공하면 카드가 보인다', async () => {
      await mountAt('/recommended')
      await fail(0, new ApiError({ code: 'INTERNAL', message: 'x', status: 500 }))
      expect(wrapper.text()).toContain('공고를 불러오지 못했습니다')

      await buttonByText('다시 시도').trigger('click')
      await flushPromises()

      expect(requests).toHaveLength(2)
      expect(wrapper.text()).toContain('공고를 불러오지 못했습니다')
      expect(buttonByText('다시 시도').attributes('disabled')).toBeDefined()

      await answer(1)

      expect(wrapper.text()).not.toContain('공고를 불러오지 못했습니다')
      expect(cardTitles()).toEqual(['공고 1', '공고 2', '공고 3'])
    })

    it('[3] 다시 시도가 또 실패하면 RetryNotice가 남고 버튼이 다시 열린다', async () => {
      await mountAt('/recommended')
      await fail(0, new ApiError({ code: 'INTERNAL', message: 'x', status: 500 }))
      await buttonByText('다시 시도').trigger('click')
      await fail(1, new ApiError({ code: 'INTERNAL', message: 'x', status: 500 }))

      expect(wrapper.text()).toContain('공고를 불러오지 못했습니다')
      expect(buttonByText('다시 시도').attributes('disabled')).toBeUndefined()
    })
  })

  describe('건수·기준 시각·제목', () => {
    // FR-MYPAGE-01.11 (디자이너 검수 12/08): 제목 옆 기준 시각 알약을 없애고 LNB 상자(SectionShell)로 넘긴다
    // FR-BID-01.66 2차-1: 목록 위 「n건」 줄을 없앴다 (건수는 탭 이름에만)
    it('[4] 성공해도 「3건」 줄은 없고 응답 기준 시각을 묶음 틀로 넘기며 알약은 없다', async () => {
      await mountAt('/recommended')
      await answer(0)

      expect(tabArea().text()).not.toMatch(/\d건/)
      expect(reportedCollectedAt.at(-1)).toBe(COLLECTED_AT)
      expect(pill()).toBeUndefined()
    })

    it('[4] 건수가 커도 목록에 「1,234건」 줄은 없다', async () => {
      await mountAt('/recommended')
      await answer(0, body({ totalCount: 1234 }))

      expect(tabArea().text()).not.toContain('1,234건')
    })

    it('[4] collectedAt이 null이면 알약만 없고 목록은 보인다', async () => {
      await mountAt('/recommended')
      await answer(0, body({ collectedAt: null }))

      expect(pill()).toBeUndefined()
      expect(cardTitles()).toHaveLength(3)
    })

    it('[11] 화면 읽기용 h2 「맞춤 공고 목록」이 있다', async () => {
      await mountAt('/recommended')
      await answer(0)

      expect(
        tabArea()
          .findAll('h2')
          .map((h) => h.text()),
      ).toEqual(['맞춤 공고 목록'])
    })
  })

  describe('정렬 바', () => {
    it('[5] 주소의 sort가 선택돼 있다 (알 수 없는 값이면 일치 많은순)', async () => {
      await mountAt('/recommended?sort=price')
      await answer(0)
      expect(sortTabs().map((t) => t.attributes('aria-selected'))).toEqual([
        'false',
        'false',
        'true',
      ])

      await router.push('/recommended?sort=latest')
      await flushPromises()
      expect(sortTabs().map((t) => t.attributes('aria-selected'))).toEqual([
        'true',
        'false',
        'false',
      ])
    })

    it('[5] ?sort=price&page=3에서 「마감 임박순」을 누르면 ?sort=closeAt로 가고 page가 빠진다', async () => {
      await mountAt('/recommended?sort=price&page=3')
      await answer(0)

      await sortTab('마감 임박순').trigger('click')

      await settleAt('/recommended?sort=closeAt')
      expect(calls().at(-1)).toEqual({ sort: 'closeAt', page: 1, size: 8 })
    })

    it('[5] 「일치 많은순」을 누르면 쿼리 없는 /recommended로 간다', async () => {
      await mountAt('/recommended?sort=closeAt&page=2')
      await answer(0)

      await sortTab('일치 많은순').trigger('click')

      await settleAt('/recommended')
      expect(calls().at(-1)).toEqual({ sort: 'score', page: 1, size: 8 })
    })

    it('[5] 지금 정렬을 누르면 이동도 다시 부르기도 없다', async () => {
      await mountAt('/recommended?sort=closeAt&page=2')
      await answer(0)

      await sortTab('마감 임박순').trigger('click')
      await flushPromises()

      expect(url()).toBe('/recommended?sort=closeAt&page=2')
      expect(calls()).toHaveLength(1)
    })
  })

  describe('카드', () => {
    // FR-BID-01.64 바뀜 2(요구사항 변경): 「n개 일치」를 빼고 맞은 조건은 기관 이름 옆 「#키워드」 글자라 기대를 고쳤다
    it('[6] 서버 순서 그대로이고 「n개 일치」 없이 맞은 키워드가 「#」 글자로 있다 (0개면 없음)', async () => {
      await mountAt('/recommended')
      await answer(
        0,
        body({
          items: [
            bid(2, { score: 2, matchedKeywords: ['AI', '클라우드'] }),
            bid(1, { score: 0, matchedKeywords: [] }),
            bid(3, { score: 1, matchedKeywords: ['AI'] }),
          ],
        }),
      )

      expect(cardTitles()).toEqual(['공고 2', '공고 1', '공고 3'])
      expect(wrapper.text()).not.toContain('개 일치')
      const tags = wrapper.findAll('.bid-row').map((row) => {
        const plain = row.find('.matched-chips--plain')
        return plain.exists() ? plain.text().replace(/\s+/g, '') : undefined
      })
      expect(tags).toEqual(['#AI#클라우드', undefined, '#AI'])
    })

    it('[FR-MATCH-02.5] bid.matchedKeywords · matchedCategory가 「#」 글자로 보이고, 키가 없는 항목은 없다 (01.64 바뀜 2)', async () => {
      await mountAt('/recommended')
      await answer(
        0,
        body({
          items: [
            bid(1, { matchedKeywords: ['AI'], matchedCategory: '소프트웨어개발' }),
            bid(2, { score: 2 }),
          ],
        }),
      )

      const [first, second] = wrapper.findAll('.bid-row')
      expect(
        first.findAll('.matched-chips--plain [role="listitem"]').map((c) => c.attributes('title')),
      ).toEqual(['AI', '소프트웨어개발'])
      expect(first.find('.bid-row__meta').text()).not.toContain('공고번호')
      expect(second.find('.matched-chips').exists()).toBe(false)
      expect(wrapper.text()).not.toContain('개 일치')
    })
  })

  describe('쪽', () => {
    it('[8] 총 쪽수가 2 이상이면 쪽 줄이 보이고, 2쪽을 누르면 page만 바뀐다 (sort 그대로)', async () => {
      await mountAt('/recommended?sort=price')
      await answer(0, body({ totalCount: 45 }))
      expect(hasPagination()).toBe(true)

      await pageButton(2).trigger('click')

      await settleAt('/recommended?sort=price&page=2')
      expect(calls().at(-1)).toEqual({ sort: 'price', page: 2, size: 8 })
    })

    it('[8] 총 쪽수가 1이면 쪽 줄이 없다', async () => {
      await mountAt('/recommended')
      await answer(0, body({ totalCount: 20 }))

      expect(hasPagination()).toBe(false)
    })

    it('[9] 쪽 초과면 안내와 「첫 쪽으로」만 있고 쪽 줄은 없다. 누르면 page를 빼고 sort를 남긴다', async () => {
      await mountAt('/recommended?sort=price&page=9')
      await answer(0, body({ items: [], page: 9, totalCount: 5 }))

      expect(wrapper.text()).toContain('이 쪽에는 공고가 없습니다')
      expect(hasPagination()).toBe(false)
      expect(url()).toBe('/recommended?sort=price&page=9') // 자동 이동 없음

      await buttonByText('첫 쪽으로').trigger('click')

      await settleAt('/recommended?sort=price')
    })
  })

  describe('빈 목록', () => {
    it('[10] totalCount 0이면 「표시할 공고가 없습니다」이고 쪽 줄은 없다', async () => {
      await mountAt('/recommended')
      await answer(0, body({ items: [], totalCount: 0 }))

      expect(wrapper.text()).toContain('표시할 공고가 없습니다')
      expect(wrapper.text()).not.toContain('이 쪽에는 공고가 없습니다')
      expect(hasPagination()).toBe(false)
    })
  })
})
