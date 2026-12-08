import { flushPromises, mount } from '@vue/test-utils'
import { createPinia, setActivePinia } from 'pinia'
import { inject } from 'vue'
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest'
import { createMemoryHistory, createRouter } from 'vue-router'

import { getConditions } from '@/api/companies'
import SectionShell from '@/components/layout/SectionShell.vue'
import { useAuthStore } from '@/stores/auth'
import { SECTION_CONDITIONS_KEY } from '@/utils/sectionShell'

vi.mock('@/api/companies')

const originalWidth = window.innerWidth
async function setWidth(width) {
  window.innerWidth = width
  window.dispatchEvent(new Event('resize'))
  await new Promise((resolve) => setTimeout(resolve, 150))
}

const CONDITIONS = {
  includeKeywords: ['챗봇', '민원', '홈페이지'],
  excludeKeywords: ['유지보수'],
  budgetMin: 50000000,
  budgetMax: null,
  categories: ['정보시스템 개발'],
  negotiationOnly: false,
}

let wrapper
async function mountShell({
  section = 'manage',
  path = '/me',
  width = 1280,
  loggedIn = true,
  slot = '<p data-testid="slot">본문</p>',
} = {}) {
  await setWidth(width)
  setActivePinia(createPinia())
  if (loggedIn)
    useAuthStore().setLogin({
      accessToken: 't',
      member: { id: 1, role: 'OWNER', name: '홍길동', companyId: 3, companyName: '한빛소프트' },
    })
  const page = { render: () => null }
  const router = createRouter({
    history: createMemoryHistory(),
    routes: [
      '/bids',
      '/recommended',
      '/me',
      '/me/watches',
      '/plans',
      '/company',
      '/company/conditions',
      '/me/follows',
      '/me/notifications',
      '/me/account',
    ].map((p) => ({ path: p, component: page })),
  })
  router.push(path)
  await router.isReady()
  wrapper = mount(SectionShell, {
    props: { section },
    slots: { default: slot },
    global: { plugins: [router] },
    attachTo: document.body,
  })
  await flushPromises()
  return router
}

beforeEach(() => {
  vi.mocked(getConditions).mockReset()
  vi.mocked(getConditions).mockResolvedValue(CONDITIONS)
})
afterEach(async () => {
  wrapper?.unmount()
  wrapper = undefined
  await setWidth(originalWidth)
})

const lnbLinks = () => wrapper.findAll('nav a')

describe('FR-MYPAGE-01.7 SectionShell', () => {
  it('[3] 머리띠에 묶음 제목 · 한 줄 설명이 있고 본문(slot)을 그린다. 경로 줄은 없다', async () => {
    await mountShell({ section: 'bids', path: '/bids' })

    expect(wrapper.find('.section-shell__title').text()).toBe('공고')
    expect(wrapper.find('.section-shell__desc').text()).toContain('나라장터')
    expect(wrapper.find('[data-testid="slot"]').exists()).toBe(true)
    expect(wrapper.find('[aria-label="경로"]').exists()).toBe(false)
    expect(wrapper.text()).not.toContain('홈 ›')
  })

  it('[1][2] PC: LNB 머리는 묶음 이름, 항목은 시안 순서이고 지금 항목만 aria-current="page"와 선택 표시다', async () => {
    await mountShell({ section: 'manage', path: '/me/watches' })

    expect(wrapper.find('.side-nav__head').text()).toBe('입찰 관리')
    expect(
      lnbLinks().map((a) => [a.text(), a.attributes('href'), a.attributes('aria-current')]),
    ).toEqual([
      ['입찰 현황', '/me', undefined],
      ['찜한 공고', '/me/watches', 'page'],
      ['입찰 진행 보드', '/plans', undefined],
    ])
    const selected = wrapper.findAll('.side-nav__group--selected')
    expect(selected.map((g) => g.text())).toEqual(['찜한 공고'])
    // 하위 메뉴가 없으면 화살표도 없다
    expect(wrapper.find('nav .mdi-chevron-right').exists()).toBe(false)
  })

  it('[2] 항목을 누르면 그 주소로 가고 지금 항목 표시가 따라간다', async () => {
    const router = await mountShell({ section: 'company', path: '/company' })

    await lnbLinks()
      .find((a) => a.text() === '관심 기업')
      .trigger('click')
    await flushPromises()

    expect(router.currentRoute.value.path).toBe('/me/follows')
    expect(
      lnbLinks()
        .find((a) => a.text() === '관심 기업')
        .attributes('aria-current'),
    ).toBe('page')
    expect(
      lnbLinks()
        .find((a) => a.text() === '회사 프로필')
        .attributes('aria-current'),
    ).toBeUndefined()
  })

  it('[4] 입찰 관리: 조건이 있으면 LNB 아래 「맞춤 조건 요약」(개수 · 예산 · 분류)과 바꾸기 링크가 있다', async () => {
    await mountShell({ section: 'manage', path: '/me' })

    const box = wrapper.find('[data-testid="section-conditions"]')
    expect(getConditions).toHaveBeenCalledTimes(1)
    expect(box.text()).toContain('맞춤 조건 요약')
    expect(box.text()).toContain('관심 3 · 제외 1 · 예산')
    expect(box.text()).toContain('분류 정보시스템 개발')
    expect(box.find('a').attributes('href')).toBe('/company/conditions')
  })

  it('[4] 입찰 관리: 조건이 비었거나 못 받으면 상자가 없다', async () => {
    vi.mocked(getConditions).mockResolvedValue({
      includeKeywords: [],
      excludeKeywords: [],
      budgetMin: null,
      budgetMax: null,
      categories: [],
      negotiationOnly: false,
    })
    await mountShell({ section: 'manage', path: '/me' })
    expect(wrapper.find('[data-testid="section-conditions"]').exists()).toBe(false)
    wrapper.unmount()

    vi.mocked(getConditions).mockRejectedValue(new Error('down'))
    await mountShell({ section: 'manage', path: '/me' })
    expect(wrapper.find('[data-testid="section-conditions"]').exists()).toBe(false)
  })

  // 안쪽 화면 자리: 틀이 내려 준 「요약 바꾸기」 함수를 받아 둔다
  let syncConditions
  const Inner = {
    setup() {
      syncConditions = inject(SECTION_CONDITIONS_KEY, null)
      return () => null
    },
  }

  it('[4] 안쪽 화면이 조건을 저장해 넘기면 상자가 다시 부르지 않고 새 조건으로 바뀐다 (#971 리뷰)', async () => {
    await mountShell({ section: 'manage', path: '/me', slot: Inner })
    expect(wrapper.find('[data-testid="section-conditions"]').text()).toContain('관심 3 · 제외 1')

    syncConditions({
      ...CONDITIONS,
      includeKeywords: ['챗봇'],
      excludeKeywords: [],
      categories: [],
    })
    await flushPromises()

    const box = wrapper.find('[data-testid="section-conditions"]')
    expect(box.text()).toContain('관심 1 · 예산')
    expect(box.text()).not.toContain('관심 3')
    expect(box.text()).not.toContain('분류')
    expect(box.text()).not.toContain('제외')
    expect(getConditions).toHaveBeenCalledTimes(1)
  })

  it('[4] 저장한 조건이 비었으면 상자가 사라지고, 처음 조건 응답이 늦게 와도 저장한 값을 덮지 않는다', async () => {
    let resolveFirst
    vi.mocked(getConditions).mockReturnValue(new Promise((resolve) => (resolveFirst = resolve)))
    await mountShell({ section: 'manage', path: '/me', slot: Inner })

    syncConditions({ ...CONDITIONS, includeKeywords: ['챗봇'] })
    await flushPromises()
    resolveFirst(CONDITIONS)
    await flushPromises()
    expect(wrapper.find('[data-testid="section-conditions"]').text()).toContain('관심 1')

    syncConditions({
      includeKeywords: [],
      excludeKeywords: [],
      budgetMin: null,
      budgetMax: null,
      categories: [],
      negotiationOnly: false,
    })
    await flushPromises()
    expect(wrapper.find('[data-testid="section-conditions"]').exists()).toBe(false)
  })

  it('[4] 공고 · 우리 회사 묶음은 조건을 부르지 않고 상자도 없다', async () => {
    await mountShell({ section: 'bids', path: '/bids' })
    expect(wrapper.find('[data-testid="section-conditions"]').exists()).toBe(false)
    wrapper.unmount()
    await mountShell({ section: 'company', path: '/company' })

    expect(getConditions).not.toHaveBeenCalled()
  })

  it('[5] 360px: LNB 대신 위쪽 탭(같은 항목)이고 지금 탭이 aria-current="page"다', async () => {
    await mountShell({ section: 'bids', path: '/recommended', width: 360 })

    expect(wrapper.find('.side-nav').exists()).toBe(false)
    const tabs = wrapper.findAll('.section-shell__tabs a')
    expect(tabs.map((a) => [a.text(), a.attributes('aria-current')])).toEqual([
      ['전체 공고', undefined],
      ['맞춤 공고', 'page'],
    ])
    expect(wrapper.find('[data-testid="slot"]').exists()).toBe(true)
  })

  it('[#978] 360px: 본문은 좌우 여백이 있는 쌓기 칸 안에 있다 (PC는 쌓기 칸이 없다)', async () => {
    await mountShell({ section: 'manage', path: '/me', width: 360 })
    const slot = wrapper.find('[data-testid="slot"]')
    expect(slot.element.parentElement.classList).toContain('section-shell__main--stacked')
    wrapper.unmount()

    await mountShell({ section: 'manage', path: '/me', width: 1280 })
    expect(wrapper.find('[data-testid="section-main-stacked"]').exists()).toBe(false)
    expect(wrapper.find('[data-testid="slot"]').element.parentElement.classList).toContain(
      'section-shell__main',
    )
  })

  // FR-USER-03.16 (디자인 시안 v2 E1, 12/08 예진): 내 정보 · 알림이 마이페이지 묶음 틀에 들어옴
  it('마이페이지: 띠 제목 · LNB(알림 · 내 정보)이고 「내 활동」은 없으며, LNB 아래에 이름 · 역할 · 회사 상자가 있고 조건은 부르지 않는다', async () => {
    await mountShell({ section: 'mypage', path: '/me/notifications' })

    expect(wrapper.find('.section-shell__title').text()).toBe('마이페이지')
    expect(lnbLinks().map((a) => [a.text(), a.attributes('href')])).toEqual([
      ['알림', '/me/notifications'],
      ['내 정보', '/me/account'],
    ])
    expect(wrapper.text()).not.toContain('내 활동')
    expect(wrapper.find('[aria-current="page"]').text()).toBe('알림')
    const box = wrapper.find('[data-testid="section-me"]')
    expect(box.findAll('p').map((p) => p.text())).toEqual(['홍길동 · 대표', '한빛소프트'])
    expect(wrapper.find('[data-testid="section-conditions"]').exists()).toBe(false)
    expect(getConditions).not.toHaveBeenCalled()
  })

  it('우리 회사: LNB 아래에 회사 이름과 「회사 화면에서 보기」(/companies/내 회사) 상자가 있고, 대표가 아니면 「대표만 고칠 수 있습니다」가 붙는다', async () => {
    await mountShell({ section: 'company', path: '/me/follows' })

    let box = wrapper.find('[data-testid="section-company"]')
    expect(box.findAll('p').map((p) => p.text())).toEqual(['한빛소프트'])
    expect(box.find('a').text()).toBe('회사 화면에서 보기 ›')
    expect(box.find('a').attributes('href')).toBe('/companies/3')

    useAuthStore().member.role = 'MEMBER'
    await flushPromises()
    box = wrapper.find('[data-testid="section-company"]')
    expect(box.findAll('p').map((p) => p.text())).toEqual(['한빛소프트', '대표만 고칠 수 있습니다'])
  })
})
