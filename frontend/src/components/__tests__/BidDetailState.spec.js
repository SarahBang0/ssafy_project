// FR-BID-03.13 (디자인 시안 v2): 상세 화면 문구를 하십시오체로 바꿔(…어요 → …습니다) 기대 글자를 고침. 확인하는 동작은 그대로다.
import { afterEach, beforeEach, describe, expect, it } from 'vitest'
import { flushPromises, mount } from '@vue/test-utils'
import { createMemoryHistory, createRouter } from 'vue-router'

import BidDetailState from '@/components/BidDetailState.vue'

// FR-BID-03.11 공고 상세 상태 화면 (체크리스트 1~7, 8번은 사람이 화면으로 확인)

const LOADING_TEXT = '공고를 불러오는 중입니다'
const NOT_FOUND_TEXT = '찾을 수 없는 공고입니다'
const ERROR_TEXT = '공고를 불러오지 못했습니다'
const RETRY_TEXT = '다시 시도'
const TO_SEARCH_TEXT = '공고 검색으로'

let router
let wrapper

beforeEach(async () => {
  router = createRouter({
    history: createMemoryHistory(),
    routes: [
      { path: '/', component: { template: '<div />' } },
      { path: '/bids', component: { template: '<div />' } },
      { path: '/bids/:bidNo', component: { template: '<div />' } },
    ],
  })
  router.push('/bids/R26BK01736987')
  await router.isReady()
})

afterEach(() => {
  wrapper?.unmount()
  wrapper = undefined
})

function mountState(props) {
  wrapper = mount(BidDetailState, {
    props,
    global: { plugins: [router] },
    attachTo: document.body,
  })
  return wrapper
}

const buttonByText = (w, text) => w.findAll('button, a').find((el) => el.text() === text)

describe('BidDetailState', () => {
  it('[1] 로딩: 머리·4칸·표 자리에 스켈레톤이 있고 다른 문구·버튼은 없다', () => {
    const w = mountState({ status: 'loading' })

    expect(w.find('.bid-detail-state__header').exists()).toBe(true)
    expect(w.findAll('.bid-detail-state__cell')).toHaveLength(4)
    expect(w.find('.bid-detail-state__table').exists()).toBe(true)
    expect(w.findAll('.v-skeleton-loader').length).toBeGreaterThan(0)
    expect(w.find('.bid-detail-state__table').findAll('.v-skeleton-loader')).toHaveLength(7)

    const text = w.text()
    expect(text).not.toContain(NOT_FOUND_TEXT)
    expect(text).not.toContain(ERROR_TEXT)
    expect(text).not.toContain(RETRY_TEXT)
    expect(text).not.toContain(TO_SEARCH_TEXT)
    expect(w.find('h1').exists()).toBe(false)
  })

  it('[2] 로딩 알림: role="status" 요소 하나에 눈에 안 보이는 글자가 있고 스켈레톤 묶음은 aria-hidden이다', () => {
    const w = mountState({ status: 'loading' })

    const statuses = w.findAll('[role="status"]')
    expect(statuses).toHaveLength(1)
    // aria-busy="true"면 화면 읽기 프로그램이 알림을 미룬다. 이 요소는 로딩이 끝나면 사라져 busy가 풀릴 일이 없어서 붙이지 않는다 (리뷰 반영)
    expect(statuses[0].attributes('aria-busy')).toBeUndefined()
    expect(statuses[0].text()).toContain(LOADING_TEXT)

    const srOnly = statuses[0].find('.d-sr-only')
    expect(srOnly.exists()).toBe(true)
    expect(srOnly.text()).toBe(LOADING_TEXT)

    const skeleton = w.find('.bid-detail-state__skeleton')
    expect(skeleton.attributes('aria-hidden')).toBe('true')
    // 스켈레톤 조각마다 알림(role="alert"·aria-live)이 나가지 않는다
    expect(w.findAll('[role="alert"]')).toHaveLength(0)
    expect(w.findAll('[aria-live]')).toHaveLength(0)
    // 안내 글자 자신은 감춰지지 않는다
    expect(srOnly.element.closest('[aria-hidden="true"]')).toBeNull()
  })

  it('[3] 찾을 수 없음: 제목 h1과 /bids로 가는 「공고 검색으로」 링크가 있다', async () => {
    const w = mountState({ status: 'not-found' })

    const h1 = w.findAll('h1')
    expect(h1).toHaveLength(1)
    expect(h1[0].text()).toBe(NOT_FOUND_TEXT)

    const link = buttonByText(w, TO_SEARCH_TEXT)
    expect(link.element.tagName).toBe('A')
    expect(link.attributes('href')).toBe('/bids')

    expect(w.find('.v-skeleton-loader').exists()).toBe(false)
    expect(w.text()).not.toContain(RETRY_TEXT)
    expect(w.text()).not.toContain(ERROR_TEXT)

    await link.trigger('click')
    await flushPromises()
    expect(router.currentRoute.value.path).toBe('/bids')
  })

  it('[4] 오류: 제목 h1과 「다시 시도」 버튼이 있고 문구는 role="alert" 안에 있다', () => {
    const w = mountState({ status: 'error' })

    const h1 = w.findAll('h1')
    expect(h1).toHaveLength(1)
    expect(h1[0].text()).toBe(ERROR_TEXT)

    const alerts = w.findAll('[role="alert"]')
    expect(alerts).toHaveLength(1)
    expect(alerts[0].text()).toContain(ERROR_TEXT)

    const retry = buttonByText(w, RETRY_TEXT)
    expect(retry.element.tagName).toBe('BUTTON')

    expect(w.find('.v-skeleton-loader').exists()).toBe(false)
    expect(w.text()).not.toContain(TO_SEARCH_TEXT)
    expect(w.text()).not.toContain(NOT_FOUND_TEXT)
  })

  it('[5] 다시 시도: 한 번 누르면 retry 이벤트가 정확히 한 번 올라온다', async () => {
    const w = mountState({ status: 'error' })

    await buttonByText(w, RETRY_TEXT).trigger('click')

    expect(w.emitted('retry')).toHaveLength(1)
    expect(w.emitted('retry')[0]).toEqual([])
  })

  it('[6] 다시 부르는 중: 문구는 그대로이고 「다시 시도」는 비활성이며 눌러도 retry가 없다', async () => {
    const w = mountState({ status: 'error', retrying: true })

    expect(w.find('h1').text()).toBe(ERROR_TEXT)
    expect(w.find('[role="alert"]').text()).toContain(ERROR_TEXT)

    const retry = buttonByText(w, RETRY_TEXT)
    expect(retry.attributes('disabled')).toBeDefined()

    await retry.trigger('click')
    expect(w.emitted('retry')).toBeUndefined()
  })

  it('[6] 다시 부르기가 끝나(retrying=false) 오류가 남으면 다시 누를 수 있다', async () => {
    const w = mountState({ status: 'error', retrying: true })
    await w.setProps({ retrying: false })

    const retry = buttonByText(w, RETRY_TEXT)
    expect(retry.attributes('disabled')).toBeUndefined()
    await retry.trigger('click')
    expect(w.emitted('retry')).toHaveLength(1)
  })

  it.each(['loading', 'not-found', 'error'])('[7] %s: 토스트(.v-snackbar)가 없다', (status) => {
    const w = mountState({ status })

    expect(w.find('.v-snackbar').exists()).toBe(false)
    expect(document.body.querySelector('.v-snackbar')).toBeNull()
  })
})

// BUG-1309: 응답이 빨리 오면 뼈대 화면이 번쩍이지 않게, 뼈대 묶음은 처음 잠깐 투명했다가 나타나는 공통 클래스를 단다
describe('BidDetailState 뼈대 늦게 보이기 (BUG-1309)', () => {
  it('로딩 뼈대 묶음에 ui-skeleton-delay가 있고, 읽기 프로그램 알림(role=status)은 그 밖에 있다', () => {
    const w = mount(BidDetailState, {
      props: { status: 'loading' },
      global: { stubs: { RouterLink: true } },
    })
    const skeleton = w.find('.bid-detail-state__skeleton')
    expect(skeleton.classes()).toContain('ui-skeleton-delay')
    expect(skeleton.find('[role="status"]').exists()).toBe(false)
    expect(w.find('[role="status"]').text()).toContain('공고를 불러오는 중입니다')
  })
})
