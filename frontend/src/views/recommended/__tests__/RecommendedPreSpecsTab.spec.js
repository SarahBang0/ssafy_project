// FR-USER-02.11 (디자인 시안 v2): 빈 · 오류 안내 문구를 하십시오체로 바꿔(…어요 → …습니다, …세요 → …십시오) 기대 글자를 고침. 확인하는 동작은 그대로다.
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest'
import { flushPromises, mount } from '@vue/test-utils'
import { RouterView } from 'vue-router'

import ApiError from '@/api/ApiError'
import { refresh } from '@/api/auth'
import { getConditions } from '@/api/companies'
import { getRecommendedBids, getRecommendedPreSpecs } from '@/api/recommended'
import { unwatchPreSpec, watchPreSpec } from '@/api/watches'
import BidCardSkeleton from '@/components/BidCardSkeleton.vue'
import PreSpecRow from '@/components/recommended/PreSpecRow.vue'
import {
  confirmRemove,
  hold,
  LOGIN_DIALOG_TITLE,
  stubVisualViewport,
  waitLoginDialogText,
} from '@/components/watch/__tests__/watchTestHelpers'
import router from '@/router'
import { SECTION_COLLECTED_KEY } from '@/utils/sectionShell'
import { useAuthStore } from '@/stores/auth'

// FR-MATCH-01.18 맞춤 사전규격 탭 (체크리스트 1~11, 12는 사람이 본다)
// 실제 라우터로 /recommended/pre-specs…를 열고, getRecommendedPreSpecs는 호출마다 테스트가 쥔 deferred를 돌려주는 목이다.
vi.mock('@/api/auth')
vi.mock('@/api/companies')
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
const COLLECTED_AT = '2026-12-03T09:00:00+09:00'
const NO_1 = 'PS2026120001'

function deferred() {
  let resolve
  let reject
  const promise = new Promise((res, rej) => {
    resolve = res
    reject = rej
  })
  return { promise, resolve, reject }
}

// 07 PreSpecSummary. 사업명으로 카드를 구분한다.
function preSpec(n, overrides = {}) {
  return {
    preSpecNo: `PS202612000${n}`,
    title: `사전규격 ${n}`,
    demandAgencyName: '○○시',
    budgetAmount: 250000000,
    opinionCloseAt: '2099-12-04T18:00:00+09:00',
    registeredAt: '2026-11-25T09:30:00+09:00',
    attachmentUrl: null,
    watched: false,
    ...overrides,
  }
}

function body(overrides = {}) {
  return {
    items: [preSpec(1), preSpec(2), preSpec(3)],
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

const calls = () => vi.mocked(getRecommendedPreSpecs).mock.calls.map(([params]) => params)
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

// index번째 요청에 응답한다. 실제 응답처럼 매번 새 배열이다.
async function answer(index, response = body()) {
  expect(requests.length, `${index + 1}번째 호출이 있어야 한다`).toBeGreaterThan(index)
  requests[index].resolve({ ...response, items: response.items.map((item) => ({ ...item })) })
  await flushPromises()
}

async function fail(index, error) {
  expect(requests.length, `${index + 1}번째 호출이 있어야 한다`).toBeGreaterThan(index)
  requests[index].reject(error)
  await flushPromises()
}

async function settleAt(path) {
  await vi.waitFor(() => expect(url()).toBe(path))
  await flushPromises()
}

const serverError = () => new ApiError({ code: 'INTERNAL_ERROR', message: 'x', status: 500 })
const cards = () => wrapper.findAll('.pre-spec-row')
const cardTitles = () => wrapper.findAll('h3').map((h) => h.text())
const heartOf = (card) => card.find('.pre-spec-row__heart')
const labelOf = (card) => heartOf(card).attributes('aria-label')
const messageOf = (card) => card.find('[data-testid="watch-message"]').text()
// 01.24: 틀이 맞춤 조건 줄(h2·role=status·「다시 시도」)을 같이 그리므로 탭 안(section)에서만 찾는다
const tabArea = () => wrapper.find('[data-testid="recommended-pre-specs-tab"]')
const buttonByText = (text) =>
  tabArea()
    .findAll('button')
    .find((b) => b.text() === text)
const pill = () => wrapper.findAll('.v-chip').find((c) => c.text().endsWith('기준'))
const pageButton = (n) =>
  wrapper.findAll('.list-pagination button').find((b) => b.text() === String(n))
const hasPagination = () => wrapper.find('.list-pagination').exists()

async function press(card) {
  await heartOf(card).trigger('click')
  await flushPromises()
}

beforeEach(() => {
  vi.resetAllMocks()
  stubVisualViewport()
  requests = []
  vi.mocked(refresh).mockResolvedValue({ accessToken: 'a', member })
  vi.mocked(getRecommendedPreSpecs).mockImplementation(() => {
    const pending = deferred()
    requests.push(pending)
    return pending.promise
  })
})

afterEach(async () => {
  wrapper?.unmount()
  wrapper = undefined
  vi.unstubAllGlobals()
  await router.replace('/')
})

// FR-BID-02.25: 목록 한 쪽 8개로 고정해 요청에 size=8이 붙는다 (12/09 예진 지시 13-2)
// → FR-MATCH-02.7 R1(배포 검수 2차): 맞춤 사전규격 탭이 카드(PreSpecCard) 대신 입찰 탭과 같은 줄(PreSpecRow)이고 한 쪽 7개라 size=7로 고침. → FR-BID-01.64 바뀜 6: 8개로 되돌아가 size=8.
//   `.pre-spec-card…` 선택자는 `.pre-spec-row…`로, 「카드」 이름은 「줄」로 바꿨다. 기대하는 동작(하트 · 일치 칩 · 서버 순서)은 그대로다.
describe('RecommendedPreSpecsTab (FR-MATCH-01.18)', () => {
  describe('불러오기', () => {
    // FR-BID-01.66 15번(요구사항 변경): 주소의 sort를 읽어 요청에 보낸다
    it('[1] ?sort=price&page=abc는 sort price · page 1로 한 번 부르고 주소는 그대로다', async () => {
      await mountAt('/recommended/pre-specs?sort=price&page=abc')

      expect(calls()).toEqual([{ sort: 'price', page: 1, size: 8 }])
      expect(getRecommendedBids).not.toHaveBeenCalled()
      expect(url()).toBe('/recommended/pre-specs?sort=price&page=abc')
    })

    it('[1] page가 바뀌면 다시 부르고, 뒤로 가면 앞 쪽으로 또 부른다', async () => {
      await mountAt('/recommended/pre-specs')
      await router.push('/recommended/pre-specs?page=3')
      await flushPromises()

      router.back()
      await settleAt('/recommended/pre-specs')

      expect(calls()).toEqual([
        { sort: 'score', page: 1, size: 8 },
        { sort: 'score', page: 3, size: 8 },
        { sort: 'score', page: 1, size: 8 },
      ])
    })

    it('[1] 공고 탭으로 떠나면 사전규격을 다시 부르지 않는다', async () => {
      vi.mocked(getRecommendedBids).mockReturnValue(new Promise(() => {}))
      await mountAt('/recommended/pre-specs?page=2')
      await answer(0)

      await router.push('/recommended?page=2')
      await settleAt('/recommended?page=2')

      expect(calls()).toEqual([{ sort: 'score', page: 2, size: 8 }])
    })
  })

  it('[2] 응답 전에는 role=status 문구와 스켈레톤 4개가 있고 건수·알약은 없다', async () => {
    await mountAt('/recommended/pre-specs')

    expect(tabArea().find('[role="status"]').text()).toBe('사전규격을 불러오는 중입니다')
    expect(wrapper.findAllComponents(BidCardSkeleton)).toHaveLength(4)
    expect(wrapper.text()).not.toMatch(/\d건/)
    expect(pill()).toBeUndefined()

    await answer(0)

    expect(tabArea().find('[role="status"]').exists()).toBe(false)
    expect(wrapper.findAllComponents(BidCardSkeleton)).toHaveLength(0)
  })

  it('[3] 실패하면 「사전규격을 불러오지 못했습니다」, 다시 시도는 응답이 올 때까지 막혔다가 성공하면 카드가 보인다', async () => {
    await mountAt('/recommended/pre-specs')
    await fail(0, serverError())
    expect(wrapper.text()).toContain('사전규격을 불러오지 못했습니다')

    await buttonByText('다시 시도').trigger('click')
    await flushPromises()

    expect(requests).toHaveLength(2)
    expect(buttonByText('다시 시도').attributes('disabled')).toBeDefined()

    await answer(1)

    expect(wrapper.text()).not.toContain('사전규격을 불러오지 못했습니다')
    expect(cards()).toHaveLength(3)
  })

  // FR-BID-01.66 14번(요구사항 변경): 고정 안내 한 줄과 목록 위 「n건」 줄을 없앴다
  describe('[4] 안내 한 줄 · 건수 줄 없음', () => {
    it('목록·로딩·실패 어느 때나 안내 문구가 없고, 점수 칩은 없다', async () => {
      const notice = '사전규격은 관심·제외 키워드와 예산만 반영합니다'
      await mountAt('/recommended/pre-specs')
      expect(wrapper.text()).not.toContain(notice)

      await fail(0, serverError())
      expect(wrapper.text()).not.toContain(notice)

      await buttonByText('다시 시도').trigger('click')
      await answer(1)

      expect(wrapper.text()).not.toContain(notice)
      expect(wrapper.text()).not.toContain('개 일치')
    })
  })

  describe('[5] 기준 시각', () => {
    // FR-MYPAGE-01.11 (디자이너 검수 12/08): 제목 옆 기준 시각 알약을 없애고 LNB 상자(SectionShell)로 넘긴다
    it('성공하면 「n건」 줄 없이 응답 기준 시각을 묶음 틀로 넘기며 알약은 없다', async () => {
      await mountAt('/recommended/pre-specs')
      await answer(0, body({ totalCount: 1234 }))

      expect(tabArea().text()).not.toContain('1,234건')
      expect(reportedCollectedAt.at(-1)).toBe(COLLECTED_AT)
      expect(pill()).toBeUndefined()
    })

    it('collectedAt이 null이면 알약만 없고 카드는 보인다', async () => {
      await mountAt('/recommended/pre-specs')
      await answer(0, body({ collectedAt: null }))

      expect(pill()).toBeUndefined()
      expect(cards()).toHaveLength(3)
    })
  })

  it('[6] 줄은 서버 순서 그대로 PreSpecRow다', async () => {
    await mountAt('/recommended/pre-specs')
    await answer(0, body({ items: [preSpec(3), preSpec(1), preSpec(2)] }))

    expect(wrapper.findAllComponents(PreSpecRow)).toHaveLength(3)
    expect(cardTitles()).toEqual(['사전규격 3', '사전규격 1', '사전규격 2'])
  })

  // FR-BID-01.64 바뀜 2(요구사항 변경): 「n개 일치」를 빼고 기관 이름 옆 「#키워드」 글자라 기대를 고쳤다
  it('[FR-MATCH-02.5] preSpec.matchedKeywords가 「#」 글자로 보이고, 키가 없는 카드는 없다', async () => {
    await mountAt('/recommended/pre-specs')
    await answer(
      0,
      body({ items: [preSpec(1, { matchedKeywords: ['AI', '클라우드'] }), preSpec(2)] }),
    )

    const [first, second] = wrapper.findAllComponents(PreSpecRow)
    expect(
      first.findAll('.matched-chips--plain [role="listitem"]').map((c) => c.attributes('title')),
    ).toEqual(['AI', '클라우드'])
    expect(second.find('.matched-chips').exists()).toBe(false)
    expect(wrapper.text()).not.toContain('개 일치')
  })

  // FR-MATCH-02.7 R1: 줄 누르면 상세 · 내려받기와 찜은 이동 없음 · 한 쪽 7줄 (→ FR-BID-01.64 바뀜 6: 8줄)
  describe('[FR-MATCH-02.7] 사전규격 줄', () => {
    it('한 쪽 8줄이 입찰 탭과 같은 줄 모양(카드 아님)으로 나오고 요청 size는 8이다', async () => {
      await mountAt('/recommended/pre-specs')
      const items = Array.from({ length: 8 }, (_, i) => preSpec(i + 1))
      await answer(0, body({ items, size: 8, totalCount: 20 }))

      expect(calls()).toEqual([{ sort: 'score', page: 1, size: 8 }])
      expect(wrapper.findAll('.pre-spec-row')).toHaveLength(8)
      expect(wrapper.find('.pre-spec-card').exists()).toBe(false)
      expect(wrapper.find('.recommended-pre-specs__rows').exists()).toBe(true)
    })

    it('사업명 링크를 누르면 /pre-specs/{번호}로 간다', async () => {
      await mountAt('/recommended/pre-specs')
      await answer(0)

      await cards()[0].find('h3 a').trigger('click')
      await settleAt(`/pre-specs/${NO_1}`)

      expect(url()).toBe(`/pre-specs/${NO_1}`)
    })

    it('내려받기(http · https만, 새 탭)와 찜 하트를 눌러도 상세로 가지 않는다', async () => {
      hold(watchPreSpec)
      await mountAt('/recommended/pre-specs')
      await answer(
        0,
        body({
          items: [
            preSpec(1, { attachmentUrl: 'https://example.com/spec.hwp' }),
            preSpec(2, { attachmentUrl: 'javascript:alert(1)' }),
            preSpec(3),
          ],
        }),
      )
      // 내려받기 클릭이 jsdom에서 이동을 시도하지 않게 막아 둔다
      const stop = (e) => e.preventDefault()
      document.addEventListener('click', stop)

      const download = cards()[0].find('a.pre-spec-row__download')
      expect(download.attributes('href')).toBe('https://example.com/spec.hwp')
      expect(download.attributes('target')).toBe('_blank')
      expect(cards()[1].find('a.pre-spec-row__download').exists()).toBe(false)
      expect(cards()[2].find('a.pre-spec-row__download').exists()).toBe(false)

      await download.trigger('click')
      await press(cards()[0])
      document.removeEventListener('click', stop)

      expect(url()).toBe('/recommended/pre-specs')
      expect(watchPreSpec).toHaveBeenCalledWith(NO_1)
      // 둘 다 사업명 링크가 줄 전체로 넓어질 때 그 위에 놓인다
      expect(download.classes()).toContain('pre-spec-row__over')
      expect(heartOf(cards()[0]).classes()).toContain('pre-spec-row__over')
    })
  })

  describe('[7] 하트', () => {
    it('빈 하트 → watchPreSpec(번호), 바로 「찜 해제」이고 요청 중 aria-busy, 다시 눌러도 요청 하나', async () => {
      const request = hold(watchPreSpec)
      await mountAt('/recommended/pre-specs')
      await answer(0)

      await press(cards()[0])
      await press(cards()[0])

      expect(watchPreSpec).toHaveBeenCalledTimes(1)
      expect(watchPreSpec).toHaveBeenCalledWith(NO_1)
      expect(labelOf(cards()[0])).toBe('찜 해제')
      expect(heartOf(cards()[0]).attributes('aria-busy')).toBe('true')

      request.resolve({ watchId: 1, stage: 'NOTICE' })
      await flushPromises()

      expect(heartOf(cards()[0]).attributes('aria-busy')).not.toBe('true')
    })

    it('찬 하트 → unwatchPreSpec, 「찜하기」가 된다', async () => {
      hold(unwatchPreSpec)
      await mountAt('/recommended/pre-specs')
      await answer(0, body({ items: [preSpec(1, { watched: true }), preSpec(2)] }))

      await press(cards()[0])
      await confirmRemove()

      expect(unwatchPreSpec).toHaveBeenCalledWith(NO_1)
      expect(labelOf(cards()[0])).toBe('찜하기')
    })

    it.each([
      // FR-MYPAGE-01.10 (디자인 시안 v2): 찜 실패 문구(watchMessage.js)가 하십시오체로 바뀌어 고침
      ['500', '찜하지 못했습니다', serverError()],
      [
        '404 PRE_SPEC_NOT_FOUND',
        '찾을 수 없는 사전규격입니다',
        new ApiError({ code: 'PRE_SPEC_NOT_FOUND', message: 'x', status: 404 }),
      ],
    ])(
      '%s로 실패하면 되돌아가고 그 카드에만 「%s」, 다시 누르면 지워진다',
      async (_l, text, error) => {
        const request = hold(watchPreSpec)
        await mountAt('/recommended/pre-specs')
        await answer(0)
        await press(cards()[0])

        request.reject(error)
        await flushPromises()

        expect(labelOf(cards()[0])).toBe('찜하기')
        expect(messageOf(cards()[0])).toBe(text)
        expect(messageOf(cards()[1])).toBe('')

        hold(watchPreSpec)
        await press(cards()[0])

        expect(messageOf(cards()[0])).toBe('')
      },
    )

    it('로그인이 비어 있으면 찜 요청 없이 로그인 안내 창이 열린다', async () => {
      await mountAt('/recommended/pre-specs')
      await answer(0)
      useAuthStore().clear()
      await flushPromises()

      await press(cards()[0])

      expect(watchPreSpec).not.toHaveBeenCalled()
      expect(await waitLoginDialogText()).toContain(LOGIN_DIALOG_TITLE)
    })

    it('쪽을 바꿔 다시 받으면 누른 값과 문구가 지워지고 서버 watched를 따른다', async () => {
      const request = hold(watchPreSpec)
      await mountAt('/recommended/pre-specs')
      await answer(0, body({ totalCount: 40 }))
      await press(cards()[0])
      request.reject(serverError())
      await flushPromises()
      hold(watchPreSpec)
      await press(cards()[1])
      expect(labelOf(cards()[1])).toBe('찜 해제')

      await router.push('/recommended/pre-specs?page=2')
      await flushPromises()
      await answer(1, body({ page: 2, totalCount: 40 }))

      expect(messageOf(cards()[0])).toBe('')
      expect(labelOf(cards()[1])).toBe('찜하기')
    })
  })

  describe('쪽', () => {
    // FR-BID-01.66 15번(요구사항 변경): 쪽을 옮겨도 sort가 남는다
    it('[8] 총 쪽수가 2 이상이면 쪽 줄이 보이고, 2쪽을 누르면 sort는 남고 page가 붙는다', async () => {
      await mountAt('/recommended/pre-specs?sort=price')
      await answer(0, body({ totalCount: 41 }))
      expect(hasPagination()).toBe(true)

      await pageButton(2).trigger('click')
      await settleAt('/recommended/pre-specs?sort=price&page=2')

      expect(calls()).toEqual([
        { sort: 'price', page: 1, size: 8 },
        { sort: 'price', page: 2, size: 8 },
      ])
    })

    it('[8] 총 쪽수가 1이면 쪽 줄이 없다', async () => {
      await mountAt('/recommended/pre-specs')
      await answer(0, body({ totalCount: 20 }))

      expect(hasPagination()).toBe(false)
    })

    it('[9] 쪽 초과면 「이 쪽에는 사전규격이 없습니다」, 「첫 쪽으로」는 page를 뺀다', async () => {
      await mountAt('/recommended/pre-specs?page=9')
      await answer(0, body({ items: [], totalCount: 5, page: 9 }))

      expect(wrapper.text()).toContain('이 쪽에는 사전규격이 없습니다')
      expect(hasPagination()).toBe(false)
      expect(getConditions).toHaveBeenCalledTimes(1) // 틀이 한 번 부른 것뿐이다 (01.24)

      await buttonByText('첫 쪽으로').trigger('click')
      await settleAt('/recommended/pre-specs')
    })
  })

  describe('[10] 빈 목록', () => {
    it('totalCount 0이면 맞춤 조건으로 판정한 사전규격 문구가 보인다', async () => {
      vi.mocked(getConditions).mockResolvedValue({
        includeKeywords: ['클라우드'],
        excludeKeywords: [],
        budgetMin: null,
        budgetMax: null,
        categories: [],
        negotiationOnly: false,
      })
      await mountAt('/recommended/pre-specs')
      await answer(0, body({ items: [], totalCount: 0 }))

      expect(getConditions).toHaveBeenCalledTimes(1)
      expect(wrapper.text()).toContain('조건에 맞는 사전규격이 없습니다')
      expect(wrapper.text()).toContain('관심 키워드를 넓혀 보십시오')
      expect(hasPagination()).toBe(false)
    })

    it('쪽을 바꿔 또 빈 목록을 받아도 조건은 다시 부르지 않고 틀의 값으로 판정한다', async () => {
      vi.mocked(getConditions).mockResolvedValue({
        includeKeywords: [],
        excludeKeywords: [],
        budgetMin: null,
        budgetMax: null,
        categories: [],
        negotiationOnly: false,
      })
      await mountAt('/recommended/pre-specs')
      await answer(0, body({ items: [], totalCount: 0 }))

      await router.push('/recommended/pre-specs?page=2')
      await flushPromises()
      await answer(1, body({ items: [], totalCount: 0, page: 2 }))

      expect(getConditions).toHaveBeenCalledTimes(1)
      expect(wrapper.text()).toContain('조건을 저장하면 맞춤 사전규격이 보입니다')
    })
  })

  it('[11] 화면 읽기용 h2 「맞춤 사전규격 목록」이 있다', async () => {
    await mountAt('/recommended/pre-specs')

    expect(tabArea().find('h2').text()).toBe('맞춤 사전규격 목록')
  })
})

describe('FR-BID-01.66 15번 사전규격 정렬', () => {
  // FR-BID-01.66 2차-1: 정렬 칸이 탭 안이 아니라 맞춤 공고 틀의 탭 줄에 있다
  const sortField = () => wrapper.find('.ui-sort-tabs__bar .ui-select__field')
  const openSort = async () => {
    await sortField().trigger('click')
    return wrapper.findAll('.ui-sort-tabs__bar [role="option"]')
  }
  const choose = async (label) => {
    const options = await openSort()
    await options.find((o) => o.text() === label).trigger('click')
  }

  it('선택지는 네 개이고, 「최신순」을 고르면 주소와 요청의 sort가 latest다', async () => {
    await mountAt('/recommended/pre-specs')
    await answer(0)

    expect((await openSort()).map((o) => o.text())).toEqual([
      '일치 많은순',
      '최신순',
      '마감 임박순',
      '금액 높은순',
    ])
    await sortField().trigger('click')
    await choose('최신순')
    await settleAt('/recommended/pre-specs?sort=latest')

    expect(calls().at(-1)).toEqual({ sort: 'latest', page: 1, size: 8 })
  })

  it('모르는 sort는 「일치 많은순」(score)으로 본다', async () => {
    await mountAt('/recommended/pre-specs?sort=zzz')

    expect(calls()).toEqual([{ sort: 'score', page: 1, size: 8 }])
    expect(sortField().text()).toBe('일치 많은순')
  })

  it('정렬을 바꾸면 1쪽으로 가고, 쪽을 옮겨도 sort는 남는다', async () => {
    await mountAt('/recommended/pre-specs?page=2')
    await answer(0, body({ page: 2, totalCount: 40 }))

    await choose('마감 임박순')
    await settleAt('/recommended/pre-specs?sort=closeAt')
    await answer(1, body({ totalCount: 40 }))

    await pageButton(2).trigger('click')
    await settleAt('/recommended/pre-specs?sort=closeAt&page=2')

    expect(calls().at(-1)).toEqual({ sort: 'closeAt', page: 2, size: 8 })
  })
})
