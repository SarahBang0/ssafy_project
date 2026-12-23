// FR-USER-02.11 (디자인 시안 v2): 빈 · 오류 안내 문구를 하십시오체로 바꿔(…어요 → …습니다, …세요 → …십시오) 기대 글자를 고침. 확인하는 동작은 그대로다.
// FR-USER-03.16 (디자인 시안 v2): 우리 회사 · 마이페이지 문구를 하십시오체로 바꿔(…어요 → …습니다, …세요 → …십시오) 기대 글자를 고침. 확인하는 동작은 그대로다.
// FR-MATCH-01.26(12/08): 탭 이름 뒤에 받은 건수가 붙어(「입찰 공고 3」) 탭 이름은 건수를 떼고 비교한다 (구조만 고침)
// FR-MATCH-02.7 R1(배포 검수 2차): 맞춤 사전규격 탭도 한 쪽 7개라 사전규격 요청 기대값 size 8 → 7로 고침 ([7]·[8], 요청 시점·횟수는 그대로).
// FR-MATCH-02.6 M3(1.5차): 탭 건수를 지워 「맞춤 공고 탭 건수」 묶음의 기대값을 이름만으로 고침 (같은 상황에서 건수가 붙지 않는지 본다)
// FR-MATCH-02.9 (#1589): M3를 되돌려 틀이 열 때 두 탭 건수(count… 함수)를 함께 받는다. 「맞춤 공고 탭 건수」 묶음을 02.9 기대값으로 고쳤다.
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest'
import { flushPromises, mount } from '@vue/test-utils'
import { RouterView } from 'vue-router'

import ApiError from '@/api/ApiError'
import { refresh } from '@/api/auth'
import { getCategories } from '@/api/categories'
import { getConditions, saveConditions } from '@/api/companies'
import {
  countRecommendedBids,
  countRecommendedPreSpecs,
  getRecommendedBids,
  getRecommendedPreSpecs,
} from '@/api/recommended'
import ConditionBadges from '@/components/conditions/ConditionBadges.vue'
import ConditionsBar from '@/components/conditions/ConditionsBar.vue'
import ConditionsForm from '@/components/conditions/ConditionsForm.vue'
import router from '@/router'

// FR-MATCH-01.24 맞춤 공고 틀의 맞춤 조건 줄 (화면 체크리스트 1~11, 12는 사람이 본다).
// 실제 라우터로 /recommended…를 열고 ConditionsBar·두 탭은 실제로 그린다. 목록 API는 바로 응답하는 목이다.
// 저장은 [5]에서만 박스를 열어 폼으로 저장하고, 나머지는 ConditionsBar의 saved를 일으킨다 (박스·폼은 01.22·01.23 테스트가 본다).
vi.mock('@/api/auth')
vi.mock('@/api/categories')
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
const EMPTY = {
  includeKeywords: [],
  excludeKeywords: [],
  budgetMin: null,
  budgetMax: null,
  categories: [],
  negotiationOnly: false,
}
const SAVED = { ...EMPTY, includeKeywords: ['클라우드'] }
const NEXT = { ...EMPTY, includeKeywords: ['챗봇'], budgetMin: 50000000 }
const GROUPS = { groups: [], collectedAt: '2026-12-02T09:00:00+09:00' }

function deferred() {
  let resolve
  let reject
  const promise = new Promise((res, rej) => {
    resolve = res
    reject = rej
  })
  return { promise, resolve, reject }
}

function list({ items = [], totalCount = items.length, page = 1 } = {}) {
  return { items, page, size: 20, totalCount, collectedAt: null }
}

let wrapper

async function mountAt(path) {
  await router.push('/')
  await router.push(path)
  wrapper = mount(RouterView, { attachTo: document.body, global: { plugins: [router] } })
  await flushPromises()
}

const url = () => router.currentRoute.value.fullPath
const bar = () => wrapper.findComponent(ConditionsBar)
// 맞춤 화면이 부른 것만 센다. 로그인 회원의 /는 로그인 메인이라 할 일 카드가 size=1로 건수만 부른다 (FR-BID-01.13, D-93).
// FR-BID-01.15 (디자인 시안 v2 F2): 로그인 메인 오른쪽 카드 묶음도 size=3으로 앞 3건을 부른다
// FR-BID-01.18 (디자이너 검수 2차): 로그인 메인은 이제 size=5로 한 번만 부른다 (할 일 숫자는 보드로 세고, 2구역이 상위 5건).
// 홈이 부르는 크기만 바뀌었고 맞춤 화면 호출을 세는 기대값은 그대로다
const HOME_SIZES = [5]
const bidCalls = () =>
  vi
    .mocked(getRecommendedBids)
    .mock.calls.map(([params]) => params)
    .filter((params) => !HOME_SIZES.includes(params?.size))
const preSpecCalls = () => vi.mocked(getRecommendedPreSpecs).mock.calls.map(([params]) => params)
const tabName = (t) =>
  t
    .text()
    .replace(/[\d,]+$/, '')
    .trim()
const tab = (title) =>
  wrapper
    .findAll('[role="tablist"]:not([aria-label="정렬"]) [role="tab"]')
    .find((t) => tabName(t) === title)
const buttonByText = (text) => wrapper.findAll('button').find((b) => b.text() === text)
const toggle = () => wrapper.find('[data-testid="conditions-toggle"]')
const box = () => wrapper.find('[data-testid="conditions-box"]')

// 저장이 끝난 것처럼 줄의 saved를 일으킨다
async function emitSaved(payload) {
  bar().vm.$emit('saved', payload)
  await flushPromises()
}

// 박스를 열고 관심 키워드를 하나 더해 「저장하고 다시 보기」를 누른다
async function saveThroughBox(keyword) {
  await toggle().trigger('click')
  await flushPromises()
  const input = wrapper.find('#conditions-include-keyword')
  await input.setValue(keyword)
  input.element.dispatchEvent(
    new KeyboardEvent('keydown', { key: 'Enter', bubbles: true, cancelable: true }),
  )
  await flushPromises()
  await buttonByText('저장하고 다시 보기').trigger('click')
  await flushPromises()
}

beforeEach(() => {
  vi.resetAllMocks()
  vi.mocked(refresh).mockResolvedValue({ accessToken: 'a', member })
  vi.mocked(getConditions).mockResolvedValue(SAVED)
  vi.mocked(saveConditions).mockResolvedValue(undefined)
  vi.mocked(getCategories).mockResolvedValue(GROUPS)
  vi.mocked(getRecommendedBids).mockImplementation(() => Promise.resolve(list()))
  vi.mocked(getRecommendedPreSpecs).mockImplementation(() => Promise.resolve(list()))
})

afterEach(async () => {
  wrapper?.unmount()
  wrapper = undefined
  await router.replace('/')
})

// FR-BID-02.25: 목록 한 쪽 8개로 고정해 요청에 size=8이 붙는다 (12/09 예진 지시 13-2)
// FR-MATCH-02.6 M2(1.5차): 맞춤 공고 탭만 한 쪽 7개라 공고 요청 기대값을 size=7로 고침 (사전규격은 8 그대로)
// → FR-BID-01.64 바뀜 6: 「n개 일치」 줄이 없어져 두 탭 모두 한 쪽 8개로 되돌아가 size=8로 고침.
describe('맞춤 공고 틀의 맞춤 조건 줄 (FR-MATCH-01.24)', () => {
  it('[1] 두 주소 어디로 들어와도 getConditions는 한 번이고, 탭을 오가도 다시 부르지 않는다', async () => {
    await mountAt('/recommended/pre-specs')
    expect(getConditions).toHaveBeenCalledTimes(1)

    await tab('입찰 공고').trigger('click')
    await vi.waitFor(() => expect(url()).toBe('/recommended'))
    await tab('사전규격').trigger('click')
    await vi.waitFor(() => expect(url()).toBe('/recommended/pre-specs'))
    await flushPromises()

    expect(getConditions).toHaveBeenCalledTimes(1)
    wrapper.unmount()
    vi.mocked(getConditions).mockClear()

    await mountAt('/recommended')
    expect(getConditions).toHaveBeenCalledTimes(1)
  })

  it('[2] 맞춤 조건 줄은 h1 바로 아래·탭 위에 있고 heading은 mobile이며, 「조건 바꾸기」는 링크가 아니다', async () => {
    await mountAt('/recommended')

    const h1 = wrapper.find('h1')
    expect(h1.element.nextElementSibling).toBe(bar().element)
    expect(bar().props('heading')).toBe('mobile')
    expect(bar().find('h2').classes()).toContain('d-md-none')
    // FR-BID-01.66 2차-1: 탭과 정렬 칸이 한 줄 묶음이다
    const tabRow = bar().element.nextElementSibling
    expect(tabRow.classList).toContain('ui-sort-tabs')
    expect(tabRow.querySelector('.ui-sort-tabs__bar [role="tablist"]')).not.toBeNull()
    expect(tabRow.querySelector('.ui-sort-tabs__bar > .ui-sort-tabs__sort')).not.toBeNull()
    expect(wrapper.find('a[href="/company/conditions"]').exists()).toBe(false)
  })

  it('FR-BID-01.72: 탭 줄에 Vuetify 기본 선(.v-tab__slider)이 없다', async () => {
    await mountAt('/recommended')

    expect(wrapper.find('.ui-sort-tabs__bar .v-tab--selected').exists()).toBe(true)
    expect(wrapper.find('.ui-sort-tabs__bar .v-tab__slider').exists()).toBe(false)
  })

  it('[3] dimmedKinds는 사전규격 탭이면 분류·협상이고 공고 탭이면 비어 있다', async () => {
    await mountAt('/recommended')
    const onBids = wrapper.findComponent(ConditionBadges).props('dimmedKinds')

    await tab('사전규격').trigger('click')
    await vi.waitFor(() => expect(url()).toBe('/recommended/pre-specs'))
    await flushPromises()
    const onPreSpecs = wrapper.findComponent(ConditionBadges).props('dimmedKinds')

    expect(onBids).toEqual([])
    expect(onPreSpecs).toEqual(['category', 'negotiation'])
  })

  it('[4] 불러오기에 실패하면 줄에 오류와 「다시 시도」가 있고, 누르면 다시 불러 성공하면 배지가 보인다', async () => {
    vi.mocked(getConditions).mockRejectedValueOnce(new ApiError('INTERNAL', '서버 오류', 500))

    await mountAt('/recommended')
    expect(bar().text()).toContain('맞춤 조건을 불러오지 못했습니다')
    expect(
      bar()
        .findAll('button')
        .map((b) => b.text()),
    ).toContain('다시 시도')
    expect(toggle().exists()).toBe(false)

    await bar()
      .findAll('button')
      .find((b) => b.text() === '다시 시도')
      .trigger('click')
    await flushPromises()

    expect(getConditions).toHaveBeenCalledTimes(2)
    expect(wrapper.findComponent(ConditionBadges).props('conditions')).toEqual(SAVED)
    expect(bar().text()).not.toContain('불러오지 못했어요')
  })

  it('[5] 공고 탭 ?sort=price&page=3에서 박스로 저장하면 주소는 ?sort=price, 목록은 {sort:price,page:1,size:8} 한 번 더, 조건은 다시 부르지 않고 배지는 보낸 값이다', async () => {
    await mountAt('/recommended?sort=price&page=3')
    expect(bidCalls()).toEqual([{ sort: 'price', page: 3, size: 8 }])

    await saveThroughBox('챗봇')

    const sent = vi.mocked(saveConditions).mock.calls[0][0]
    expect(sent.includeKeywords).toEqual(['클라우드', '챗봇'])
    expect(url()).toBe('/recommended?sort=price')
    expect(bidCalls()).toEqual([
      { sort: 'price', page: 3, size: 8 },
      { sort: 'price', page: 1, size: 8 },
    ])
    expect(getConditions).toHaveBeenCalledTimes(1)
    expect(wrapper.findComponent(ConditionBadges).props('conditions')).toEqual(sent)
  })

  // /recommended?from=%2Fme: 우리가 안 쓰는 값이 인코딩돼 있어도 다시 부른다 (#636 지은 참고 1)
  it.each(['/recommended', '/recommended?sort=score', '/recommended?from=%2Fme'])(
    '[6] %s(이미 1쪽)에서 저장하면 주소는 그대로이고 {sort:score,page:1,size:8}로 정확히 한 번 더 부른다',
    async (path) => {
      await mountAt(path)
      expect(bidCalls()).toHaveLength(1)

      await emitSaved(NEXT)

      expect(url()).toBe(path)
      expect(bidCalls()).toEqual([
        { sort: 'score', page: 1, size: 8 },
        { sort: 'score', page: 1, size: 8 },
      ])
      expect(getConditions).toHaveBeenCalledTimes(1)
    },
  )

  // FR-BID-01.66 15번(요구사항 변경): 사전규격 요청에도 sort가 붙는다 ([7] · [8])
  it('[7] 사전규격 탭 ?page=2에서 저장하면 쿼리 없는 주소이고 {page:1,size:8}로 한 번 더 부른다', async () => {
    await mountAt('/recommended/pre-specs?page=2')
    expect(preSpecCalls()).toEqual([{ sort: 'score', page: 2, size: 8 }])

    await emitSaved(NEXT)

    expect(url()).toBe('/recommended/pre-specs')
    expect(preSpecCalls()).toEqual([
      { sort: 'score', page: 2, size: 8 },
      { sort: 'score', page: 1, size: 8 },
    ])
    expect(getRecommendedBids).not.toHaveBeenCalled()
    expect(wrapper.findComponent(ConditionBadges).props('conditions')).toEqual(NEXT)
  })

  it('[8] 저장 요청 중 다른 탭으로 옮기면 박스는 열린 채이고, 저장이 끝난 때의 탭(사전규격)을 1쪽부터 다시 부른다', async () => {
    const pending = deferred()
    vi.mocked(saveConditions).mockReturnValue(pending.promise)
    await mountAt('/recommended?page=2')
    await toggle().trigger('click')
    await flushPromises()
    await buttonByText('저장하고 다시 보기').trigger('click')
    await flushPromises()

    await tab('사전규격').trigger('click')
    await vi.waitFor(() => expect(url()).toBe('/recommended/pre-specs'))
    await flushPromises()
    expect(preSpecCalls()).toEqual([{ sort: 'score', page: 1, size: 8 }])
    expect(box().exists()).toBe(true)
    pending.resolve()
    await flushPromises()

    expect(preSpecCalls()).toEqual([
      { sort: 'score', page: 1, size: 8 },
      { sort: 'score', page: 1, size: 8 },
    ])
    expect(bidCalls()).toEqual([{ sort: 'score', page: 2, size: 8 }])
  })

  it('[8] 저장 요청 중 맞춤 공고 화면을 떠나면 저장이 끝나도 목록을 다시 부르지 않는다', async () => {
    const pending = deferred()
    vi.mocked(saveConditions).mockReturnValue(pending.promise)
    await mountAt('/recommended?page=2')
    await toggle().trigger('click')
    await flushPromises()
    await buttonByText('저장하고 다시 보기').trigger('click')
    await flushPromises()

    await router.push('/')
    await flushPromises()
    pending.resolve()
    await flushPromises()

    expect(url()).toBe('/')
    expect(bidCalls()).toEqual([{ sort: 'score', page: 2, size: 8 }])
    expect(preSpecCalls()).toEqual([])
    expect(getConditions).toHaveBeenCalledTimes(1)
  })

  describe('[9] 빈 목록 안내', () => {
    it('0건이어도 화면 전체 getConditions는 한 번이고, 틀이 불러오는 중이면 「확인하는 중입니다」, 응답이 오면 판정한다', async () => {
      const late = deferred()
      vi.mocked(getConditions).mockReturnValue(late.promise)

      await mountAt('/recommended')
      expect(wrapper.text()).toContain('확인하는 중입니다')

      late.resolve(SAVED)
      await flushPromises()

      expect(getConditions).toHaveBeenCalledTimes(1)
      expect(wrapper.text()).toContain('조건에 맞는 공고가 없습니다')
    })

    it('틀이 조건을 못 받으면 「표시할 공고가 없습니다」이고, 「다시 시도」가 성공하면 새 조건으로 다시 판정한다', async () => {
      vi.mocked(getConditions).mockRejectedValueOnce(new ApiError('INTERNAL', '서버 오류', 500))

      await mountAt('/recommended')
      expect(wrapper.text()).toContain('표시할 공고가 없습니다')

      await bar()
        .findAll('button')
        .find((b) => b.text() === '다시 시도')
        .trigger('click')
      await flushPromises()

      expect(wrapper.text()).toContain('조건에 맞는 공고가 없습니다')
      expect(wrapper.text()).not.toContain('표시할 공고가 없습니다')
    })

    it('저장으로 조건이 바뀌면 안내도 새 조건으로 다시 정한다', async () => {
      vi.mocked(getConditions).mockResolvedValue(EMPTY)
      await mountAt('/recommended')
      expect(wrapper.text()).toContain('조건을 저장하면 맞춤 공고가 보입니다')

      await emitSaved(SAVED)

      expect(wrapper.text()).toContain('조건에 맞는 공고가 없습니다')
      expect(wrapper.text()).not.toContain('조건을 저장하면 맞춤 공고가 보입니다')
      expect(getConditions).toHaveBeenCalledTimes(1)
    })
  })

  it('[10] 0건이고 조건이 비면 줄의 「조건 정하기」(박스 열기)와 안내의 「맞춤 조건」(/company/conditions)이 둘 다 보이고 각자 동작한다', async () => {
    vi.mocked(getConditions).mockResolvedValue(EMPTY)
    await mountAt('/recommended')

    expect(toggle().text()).toBe('조건 정하기')
    const link = wrapper.findAll('a').find((a) => a.text() === '맞춤 조건')
    expect(link.attributes('href')).toBe('/company/conditions')

    await toggle().trigger('click')
    await flushPromises()
    expect(box().exists()).toBe(true)
    expect(url()).toBe('/recommended')

    await link.trigger('click')
    await vi.waitFor(() => expect(url()).toBe('/company/conditions'))
  })

  it('[11] 박스가 열린 채 탭을 바꾸면 열린 채이고, 사전규격 탭이면 배지만 흐려진다', async () => {
    await mountAt('/recommended')
    await toggle().trigger('click')
    await flushPromises()
    expect(box().exists()).toBe(true)

    await tab('사전규격').trigger('click')
    await vi.waitFor(() => expect(url()).toBe('/recommended/pre-specs'))
    await flushPromises()

    expect(box().exists()).toBe(true)
    expect(toggle().attributes('aria-expanded')).toBe('true')
    expect(wrapper.findComponent(ConditionBadges).props('dimmedKinds')).toEqual([
      'category',
      'negotiation',
    ])
  })
})

// FR-MATCH-01.26 [2] 탭 「입찰 공고 n」·「사전규격 n」 → 02.6 M3(1.5차): 어떤 상황에서도 탭은 이름만이다
describe('맞춤 공고 탭 건수 (FR-MATCH-01.26 → 02.6 M3 이름만 → 02.9 열 때 두 탭 건수)', () => {
  // 건수는 이름 뒤 따로 글자(.recommended__count, 사이는 CSS 여백). 없으면 null
  const countOf = (title) => {
    const count = tab(title).find('.recommended__count')
    return count.exists() ? count.text() : null
  }
  const counted = (bid, preSpec) => {
    vi.mocked(countRecommendedBids).mockResolvedValue(list({ totalCount: bid }))
    vi.mocked(countRecommendedPreSpecs).mockResolvedValue(list({ totalCount: preSpec }))
  }

  it('[1] 공고 탭으로 열면 사전규격 탭에 들어가지 않아도 두 탭 건수가 함께 보인다 (쉼표)', async () => {
    counted(1234, 12)

    await mountAt('/recommended')

    expect(countOf('입찰 공고')).toBe('1,234')
    expect(countOf('사전규격')).toBe('12')
    expect(countRecommendedBids).toHaveBeenCalledTimes(1)
    expect(countRecommendedPreSpecs).toHaveBeenCalledTimes(1)
    expect(getRecommendedPreSpecs).not.toHaveBeenCalled()
  })

  it('[1] 사전규격 탭으로 열어도 두 탭 건수가 함께 보이고, 0건도 「0」으로 보인다', async () => {
    counted(0, 3)

    await mountAt('/recommended/pre-specs')

    expect(countOf('입찰 공고')).toBe('0')
    expect(countOf('사전규격')).toBe('3')
  })

  it('[2] 탭을 옮겨도 건수를 다시 부르지 않고 그대로다', async () => {
    counted(5, 12)
    await mountAt('/recommended')

    await tab('사전규격').trigger('click')
    await vi.waitFor(() => expect(url()).toBe('/recommended/pre-specs'))
    await flushPromises()

    expect(countRecommendedBids).toHaveBeenCalledTimes(1)
    expect(countRecommendedPreSpecs).toHaveBeenCalledTimes(1)
    expect(countOf('입찰 공고')).toBe('5')
    expect(countOf('사전규격')).toBe('12')
  })

  it('[3] 조건을 저장하면 두 건수를 다시 받아 바꾼다 (#973 리뷰: 다른 탭 건수도 새 조건 값)', async () => {
    counted(5, 12)
    await mountAt('/recommended')

    counted(7, 3)
    await emitSaved(NEXT)

    expect(countRecommendedBids).toHaveBeenCalledTimes(2)
    expect(countRecommendedPreSpecs).toHaveBeenCalledTimes(2)
    expect(countOf('입찰 공고')).toBe('7')
    expect(countOf('사전규격')).toBe('3')
  })

  it('[3] 사전규격 탭에서 저장해도 두 건수를 다시 받아 바꾼다 (옛 묶음의 사전규격 탭 저장 상황)', async () => {
    counted(5, 12)
    await mountAt('/recommended/pre-specs')

    counted(7, 3)
    await emitSaved(NEXT)

    expect(countRecommendedBids).toHaveBeenCalledTimes(2)
    expect(countRecommendedPreSpecs).toHaveBeenCalledTimes(2)
    expect(countOf('입찰 공고')).toBe('7')
    expect(countOf('사전규격')).toBe('3')
  })

  it('[3] 박스 안 즉시 저장(협상 토글, applied)도 두 건수를 다시 받는다', async () => {
    counted(5, 12)
    await mountAt('/recommended')
    await toggle().trigger('click')
    await flushPromises()

    counted(7, 3)
    wrapper.findComponent(ConditionsForm).vm.$emit('applied', NEXT)
    await flushPromises()

    expect(countRecommendedBids).toHaveBeenCalledTimes(2)
    expect(countOf('입찰 공고')).toBe('7')
    expect(countOf('사전규격')).toBe('3')
  })

  it('[4] 한쪽 건수를 못 받으면 그 탭만 이름만이고 다른 탭은 건수가 보인다', async () => {
    counted(5, 12)
    vi.mocked(countRecommendedBids).mockRejectedValue(new ApiError('INTERNAL', 'x', 500))

    await mountAt('/recommended')

    expect(countOf('입찰 공고')).toBe(null)
    expect(countOf('사전규격')).toBe('12')
  })

  it('[5] 건수를 받기 전에는 두 탭 모두 이름만이고, 저장 뒤 늦게 온 옛 응답은 버린다', async () => {
    const first = deferred()
    vi.mocked(countRecommendedBids).mockReturnValueOnce(first.promise)
    vi.mocked(countRecommendedPreSpecs).mockReturnValueOnce(new Promise(() => {}))
    await mountAt('/recommended')
    expect(countOf('입찰 공고')).toBe(null)
    expect(countOf('사전규격')).toBe(null)

    counted(7, 3)
    await emitSaved(NEXT)
    first.resolve(list({ totalCount: 99 }))
    await flushPromises()

    expect(countOf('입찰 공고')).toBe('7')
    expect(countOf('사전규격')).toBe('3')
  })
})
