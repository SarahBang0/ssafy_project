import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest'
import { flushPromises, mount } from '@vue/test-utils'
import { h } from 'vue'
import { RouterView, createMemoryHistory, createRouter } from 'vue-router'

import { searchBids } from '@/api/bids'
import { getCategories } from '@/api/categories'
import { getPreSpecs } from '@/api/preSpecs'
import SearchFilterPanel from '@/components/SearchFilterPanel.vue'
import { SECTION_COLLECTED_KEY } from '@/utils/sectionShell'
import BidSearchView from '@/views/BidSearchView.vue'

// FR-BID-02.38 사전규격 탭 필터. 기존 BidSearchView 테스트는 그대로 두고 필터 부분만 본다.
// api는 목이고 응답은 이 파일에서 바로 준다 (목록 내용보다 패널과 주소를 본다).
vi.mock('@/api/bids')
vi.mock('@/api/categories')
vi.mock('@/api/preSpecs')

const emptyBody = { items: [], page: 1, size: 8, totalCount: 0, collectedAt: null }

let router
let wrapper

const url = () => decodeURIComponent(router.currentRoute.value.fullPath)

let pendingNavigations = 0
async function settle() {
  await flushPromises()
  await vi.waitFor(() => expect(pendingNavigations).toBe(0))
  await flushPromises()
}

async function mountAt(path) {
  wrapper?.unmount()
  const blank = { render: () => null }
  router = createRouter({
    history: createMemoryHistory(),
    routes: [
      { path: '/', component: blank },
      { path: '/bids', name: 'bids', component: BidSearchView },
      { path: '/pre-specs/:preSpecNo', component: blank },
    ],
  })
  pendingNavigations = 0
  router.beforeEach(() => {
    pendingNavigations += 1
  })
  router.afterEach(() => {
    pendingNavigations -= 1
  })
  await router.push(path)
  await router.isReady()
  wrapper = mount(
    { render: () => h(RouterView) },
    { global: { plugins: [router], provide: { [SECTION_COLLECTED_KEY]: () => {} } } },
  )
  await flushPromises()
}

const panel = () => wrapper.findComponent(SearchFilterPanel)
const field = (id) => wrapper.find(`#${id}`)
const chipsText = () => wrapper.find('[data-testid="filter-chips"]').text()
const buttonByText = (text) => wrapper.findAll('button').find((b) => b.text() === text)
const categoryPlaceholder = () => field('filter-category').attributes('placeholder')
const tabByName = (name) => wrapper.findAll('[role="tab"]').find((t) => t.text().startsWith(name))
async function clickTab(name) {
  await tabByName(name).trigger('click')
  await settle()
}
async function collapsePanel() {
  await buttonByText('접기').trigger('click')
}
const lastApply = () => panel().emitted('apply').at(-1)[0]
const NOTE = '사전규격에는 분류·협상 정보가 없습니다'

beforeEach(() => {
  vi.mocked(getCategories).mockReset()
  vi.mocked(getCategories).mockResolvedValue({ groups: [] })
  vi.mocked(searchBids).mockReset()
  vi.mocked(searchBids).mockResolvedValue(emptyBody)
  vi.mocked(getPreSpecs).mockReset()
  vi.mocked(getPreSpecs).mockResolvedValue(emptyBody)
})

afterEach(() => {
  wrapper?.unmount()
  wrapper = undefined
})

describe('FR-BID-02.38 분류 · 협상 칸 (체크리스트 1·2·7)', () => {
  it('[1][7] 사전규격 탭에서는 분류 칸 · 협상 토글이 disabled이고 분류 칸 자리 글자가 안내다. 입찰 공고 탭으로 돌아오면 다시 누를 수 있고 안내가 없다', async () => {
    await mountAt('/bids?tab=prespec')
    expect(field('filter-category').attributes('disabled')).toBeDefined()
    expect(field('filter-negotiation').attributes('disabled')).toBeDefined()
    expect(field('filter-include-closed').attributes('disabled')).toBeUndefined()
    expect(categoryPlaceholder()).toBe(NOTE) // FR-BID-01.72: 칸 아래 줄 → 자리 글자

    await clickTab('입찰 공고')
    expect(field('filter-category').attributes('disabled')).toBeUndefined()
    expect(field('filter-negotiation').attributes('disabled')).toBeUndefined()
    expect(categoryPlaceholder()).toBe('중분류')
  })

  it('FR-BID-01.72: 사전규격 탭은 화살표와 안내 문단이 없고, 입찰 공고 탭으로 돌아오면 「중분류」와 화살표가 다시 있다', async () => {
    await mountAt('/bids?tab=prespec')
    const arrow = () => wrapper.find('.filter-panel__category .v-autocomplete__menu-icon')
    expect(categoryPlaceholder()).toBe(NOTE)
    expect(arrow().exists()).toBe(false)
    expect(wrapper.find('p.filter-panel__note').exists()).toBe(false)
    expect(wrapper.text()).not.toContain(NOTE)

    await clickTab('입찰 공고')
    expect(categoryPlaceholder()).toBe('중분류')
    expect(arrow().exists()).toBe(true)
  })

  it('FR-BID-01.72: 탭 줄에 Vuetify 기본 선(.v-tab__slider)이 없다', async () => {
    await mountAt('/bids')
    expect(tabByName('입찰 공고').exists()).toBe(true)
    expect(wrapper.find('.ui-sort-tabs__bar .v-tab__slider').exists()).toBe(false)
  })

  it('[2] ?tab=prespec&category=SW&negotiation=true로 열어도 두 칸은 비어 있고 적용 칩에 분류 · 협상이 없으며 필터 초기화도 나오지 않는다', async () => {
    await mountAt('/bids?tab=prespec&category=SW&negotiation=true')
    expect(field('filter-negotiation').element.checked).toBe(false)
    expect(wrapper.find('.v-select__selection').exists()).toBe(false) // 고른 분류 없음
    expect(wrapper.find('[data-testid="filter-chips"]').exists()).toBe(false) // 칩이 없어 펼친 채로 시작
    await collapsePanel()
    // FR-BID-01.72: 빈 칩 줄 대신 머리 줄에 문구
    expect(wrapper.find('.filter-panel__head').text()).toContain('적용한 조건이 없습니다')
    expect(wrapper.text()).toContain('조건에 맞는 사전규격이 없습니다')
    expect(buttonByText('필터 초기화')).toBeUndefined()
  })
})

describe('FR-BID-02.38 문구 (체크리스트 3·7)', () => {
  it('[3] 사전규격 탭은 「의견 마감일」 칸 · 「의견 마감 지난 사전규격 포함」 토글과 칩 이름을 쓰고, 입찰 공고 탭은 그대로다', async () => {
    await mountAt('/bids?tab=prespec&closeTo=2026-12-10&includeClosed=true')
    expect(wrapper.find('#filter-date-label').text()).toBe('의견 마감일')
    expect(wrapper.find('label[for="filter-include-closed"]').text()).toBe(
      '의견 마감 지난 사전규격 포함',
    )
    expect(field('filter-close-from').attributes('aria-label')).toBe('의견 마감일 시작')
    expect(field('filter-close-to').attributes('aria-label')).toBe('의견 마감일 끝')
    expect(chipsText()).toContain('의견 마감일: ~ 12/10') // 조건이 있으면 접힌 채로 시작한다
    expect(chipsText()).toContain('의견 마감 지난 사전규격 포함')

    await clickTab('입찰 공고')
    expect(wrapper.find('#filter-date-label').text()).toBe('마감일')
    expect(wrapper.find('label[for="filter-include-closed"]').text()).toBe('마감 지난 공고 포함')
    expect(field('filter-close-from').attributes('aria-label')).toBe('마감일 시작')
    expect(chipsText()).toContain('마감일: ~ 12/10')
    expect(chipsText()).toContain('마감 지난 공고 포함')
  })
})

describe('FR-BID-02.38 적용 · 초기화 (체크리스트 4·5)', () => {
  it('[4] 「적용」 · 바로 적용 · 칩 ×가 올리는 값에 분류 · 협상 키가 없고 주소에는 tab=prespec이 남고 쪽은 1이다', async () => {
    await mountAt('/bids?tab=prespec&sort=price&page=3')
    await field('filter-agency').setValue('조달청')
    await buttonByText('적용').trigger('click')
    await settle()
    expect(lastApply()).toEqual({ agency: '조달청', includeClosed: false })
    expect(url()).toBe('/bids?tab=prespec&agency=조달청&sort=price')

    await field('filter-include-closed').setValue(true) // 바로 적용 (02.24)
    await settle()
    expect(lastApply()).toEqual({ agency: '조달청', includeClosed: true })
    expect(url()).toBe('/bids?tab=prespec&agency=조달청&includeClosed=true&sort=price')

    await collapsePanel()
    await wrapper.find('[aria-label="수요기관: 조달청 조건 빼기"]').trigger('click')
    await settle()
    expect(lastApply()).toEqual({ includeClosed: true })
    expect(url()).toBe('/bids?tab=prespec&includeClosed=true&sort=price')
  })

  it('[5] 「초기화」는 패널 키만 지우고 검색어 · 정렬 · tab=prespec은 남긴다', async () => {
    await mountAt('/bids?tab=prespec&keyword=서버&sort=price&agency=조달청&includeClosed=true')
    await buttonByText('초기화').trigger('click')
    await settle()
    expect(lastApply()).toEqual({ includeClosed: false })
    expect(url()).toBe('/bids?tab=prespec&keyword=서버&sort=price')
  })
})

describe('FR-BID-02.38 탭 전환 (체크리스트 6)', () => {
  it('[6] 탭을 바꾸면 적용하지 않은 패널 입력은 버리고 주소 기준으로 다시 채운다', async () => {
    await mountAt('/bids?agency=조달청')
    await field('filter-agency').setValue('서울시')
    expect(field('filter-agency').element.value).toBe('서울시')

    await clickTab('사전규격')
    expect(field('filter-agency').element.value).toBe('조달청')

    await field('filter-agency').setValue('부산시')
    await clickTab('입찰 공고')
    expect(field('filter-agency').element.value).toBe('조달청')
  })
})
