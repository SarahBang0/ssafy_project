// FR-MATCH-01.26(12/08): 탭 이름 뒤에 받은 건수가 붙어(「입찰 공고 3」) 탭 이름은 건수를 떼고 비교한다 (구조만 고침)
import { flushPromises, mount } from '@vue/test-utils'
import { afterEach, beforeEach, describe, it, expect, vi } from 'vitest'
import { RouterView } from 'vue-router'

import { refresh } from '@/api/auth'
import router from '@/router'

vi.mock('@/api/auth')

const member = {
  id: 1,
  name: '홍길동',
  email: 'a@b.com',
  role: 'OWNER',
  companyId: 10,
  companyName: '테스트(주)',
}

let wrapper

async function mountAt(path) {
  await router.push(path)
  wrapper = mount(RouterView, { attachTo: document.body, global: { plugins: [router] } })
  await flushPromises()
}

// 공고 탭 안의 정렬 바(aria-label="정렬", FR-MATCH-01.14)도 role=tab이라 제외한다
const tabName = (t) =>
  t
    .text()
    .replace(/[\d,]+$/, '')
    .trim()
const tabs = () => wrapper.findAll('[role="tablist"]:not([aria-label="정렬"]) [role="tab"]')
const tab = (title) => tabs().find((t) => tabName(t) === title)

describe('FR-MATCH-01.12 맞춤 공고 라우트·탭 틀', () => {
  // 이동마다 앱 시작 복구가 불리므로 기본은 비로그인(쿠키 없음)으로 둔다
  beforeEach(() => {
    vi.mocked(refresh).mockRejectedValue(new Error('쿠키 없음'))
  })
  afterEach(async () => {
    wrapper?.unmount()
    wrapper = undefined
    await router.replace('/')
  })

  it('[1] 로그인 상태로 두 주소를 열면 이름·requiresAuth가 맞다 (실제 라우터)', async () => {
    vi.mocked(refresh).mockResolvedValue({ accessToken: 'a', member })

    await router.push('/recommended')
    const bids = router.currentRoute.value
    await router.push('/recommended/pre-specs')
    const preSpecs = router.currentRoute.value

    expect([bids.path, bids.name, bids.meta.requiresAuth]).toEqual([
      '/recommended',
      'recommended',
      true,
    ])
    expect([preSpecs.path, preSpecs.name, preSpecs.meta.requiresAuth]).toEqual([
      '/recommended/pre-specs',
      'recommended-pre-specs',
      true,
    ])
  })

  it('[2] 비로그인으로 /recommended?sort=closeAt를 열면 쿼리까지 담아 /login으로 간다', async () => {
    await router.push('/recommended?sort=closeAt')

    const route = router.currentRoute.value
    expect(route.path).toBe('/login')
    expect(route.query.redirect).toBe('/recommended?sort=closeAt')
  })

  it('[2] 비로그인으로 /recommended/pre-specs를 열면 /login?redirect=/recommended/pre-specs로 간다', async () => {
    await router.push('/recommended/pre-specs')

    const route = router.currentRoute.value
    expect(route.path).toBe('/login')
    expect(route.query.redirect).toBe('/recommended/pre-specs')
  })

  it('[3] 제목 줄: h1 「맞춤 공고」 하나와 그 아래 맞춤 조건 줄이 있고, 「조건 바꾸기」 링크(/company/conditions)는 없다', async () => {
    vi.mocked(refresh).mockResolvedValue({ accessToken: 'a', member })

    await mountAt('/recommended')

    expect(wrapper.findAll('h1').map((h) => h.text())).toEqual(['맞춤 공고'])
    // FR-BID-02.23: 제목 글자 크기가 Vuetify text-h5에서 tokens.css 변수(recommended__title)로 바뀌어 고침
    expect(wrapper.find('h1').classes()).toContain('recommended__title')
    expect(wrapper.find('h1').element.nextElementSibling).toBe(
      wrapper.find('[data-testid="conditions-bar"]').element,
    )
    expect(wrapper.find('a[href="/company/conditions"]').exists()).toBe(false)
  })

  it('[4] 탭: 「입찰 공고」·「사전규격」 둘이고 /recommended에서는 「입찰 공고」만 선택된다', async () => {
    vi.mocked(refresh).mockResolvedValue({ accessToken: 'a', member })

    await mountAt('/recommended')

    expect(tabs().map(tabName)).toEqual(['입찰 공고', '사전규격'])
    expect(tabs().map((t) => t.attributes('aria-selected'))).toEqual(['true', 'false'])
  })

  it('[4] 탭: /recommended/pre-specs에서는 「사전규격」만 선택된다 (「입찰 공고」는 exact)', async () => {
    vi.mocked(refresh).mockResolvedValue({ accessToken: 'a', member })

    await mountAt('/recommended/pre-specs')

    expect(tabs().map((t) => t.attributes('aria-selected'))).toEqual(['false', 'true'])
  })

  it('[4] 탭: /recommended/pre-specs?page=2에서 「입찰 공고」를 누르면 쿼리 없이 /recommended로 간다', async () => {
    vi.mocked(refresh).mockResolvedValue({ accessToken: 'a', member })
    await mountAt('/recommended/pre-specs?page=2')

    await tab('입찰 공고').trigger('click')
    await flushPromises()

    await vi.waitFor(() => expect(router.currentRoute.value.fullPath).toBe('/recommended'))
    expect(tabs().map((t) => t.attributes('aria-selected'))).toEqual(['true', 'false'])
  })

  it('[4] 탭: 「사전규격」을 누르면 /recommended/pre-specs로 간다', async () => {
    vi.mocked(refresh).mockResolvedValue({ accessToken: 'a', member })
    await mountAt('/recommended')

    await tab('사전규격').trigger('click')
    await flushPromises()

    await vi.waitFor(() =>
      expect(router.currentRoute.value.fullPath).toBe('/recommended/pre-specs'),
    )
  })

  // #476 리뷰: Vuetify `exact`는 쿼리까지 같은지 봐서, 쿼리가 있는 공고 주소로 돌아오면 「사전규격」 선택이 남았다
  it('[4] 탭: /recommended?sort=closeAt에서 「사전규격」을 누른 뒤 뒤로 가면 「입찰 공고」만 선택된다', async () => {
    vi.mocked(refresh).mockResolvedValue({ accessToken: 'a', member })
    await mountAt('/recommended?sort=closeAt')
    await tab('사전규격').trigger('click')
    await vi.waitFor(() =>
      expect(router.currentRoute.value.fullPath).toBe('/recommended/pre-specs'),
    )

    router.back()
    await vi.waitFor(() =>
      expect(router.currentRoute.value.fullPath).toBe('/recommended?sort=closeAt'),
    )
    await flushPromises()

    expect(tabs().map((t) => t.attributes('aria-selected'))).toEqual(['true', 'false'])
  })

  it('[5] 탭 내용: 「입찰 공고」 탭은 h2 「맞춤 공고 목록」, 「사전규격」 탭은 h2 「맞춤 사전규격 목록」이다', async () => {
    vi.mocked(refresh).mockResolvedValue({ accessToken: 'a', member })

    await mountAt('/recommended')
    const bidsH2 = wrapper.findAll('h2').map((h) => h.text())
    await router.push('/recommended/pre-specs')
    await flushPromises()
    const preSpecsH2 = wrapper.findAll('h2').map((h) => h.text())

    // 앞의 「맞춤 조건」은 틀의 맞춤 조건 줄 제목이다 (01.24)
    expect(bidsH2).toEqual(['맞춤 조건', '맞춤 공고 목록'])
    expect(preSpecsH2).toEqual(['맞춤 조건', '맞춤 사전규격 목록'])
  })
})
