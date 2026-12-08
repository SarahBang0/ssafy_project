import { flushPromises, mount } from '@vue/test-utils'
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest'
import { createMemoryHistory, createRouter } from 'vue-router'

import HomeMain from '@/components/home/HomeMain.vue'
import { useAuthStore } from '@/stores/auth'

// 할 일 카드의 숫자 API는 이 파일에서 보지 않는다 (FR-BID-01.13 테스트가 본다). 늘 실패로 두어 기본 설명만 나온다.
vi.mock('@/api/plans', () => ({ getBoard: vi.fn(() => Promise.reject(new Error('mock'))) }))
vi.mock('@/api/recommended', () => ({
  getRecommendedBids: vi.fn(() => Promise.reject(new Error('mock'))),
}))
// AI 상자의 찜 목록도 늘 실패로 둔다 (FR-AI-01.14 테스트가 본다).
vi.mock('@/api/watches', async (importOriginal) => ({
  ...(await importOriginal()),
  getWatches: vi.fn(() => Promise.reject(new Error('mock'))),
}))

// FR-BID-01.12 로그인 메인 틀: 인사·제목·검색 (수용 기준 1·2)

let router
let wrapper

beforeEach(async () => {
  router = createRouter({
    history: createMemoryHistory(),
    routes: [
      { path: '/', component: { template: '<div />' } },
      { path: '/bids', component: { template: '<div />' } },
    ],
  })
  await router.push('/')
  await router.isReady()
})

afterEach(() => {
  wrapper?.unmount()
  wrapper = undefined
})

function login(member) {
  useAuthStore().setLogin({ accessToken: 'access-token', member })
}

async function mountMain() {
  wrapper = mount(HomeMain, { global: { plugins: [router] }, attachTo: document.body })
  await flushPromises()
  return wrapper
}

async function search(w, text) {
  await w.find('input').setValue(text)
  await w.find('input').trigger('keydown', { key: 'Enter' })
  await flushPromises()
}

describe('HomeMain (FR-BID-01.12)', () => {
  it('[1] 「{이름} 님, {회사명}」 인사와 숫자 없는 제목, 공고명 검색 칸이 있다', async () => {
    login({ id: 1, name: '홍길동', companyName: '(주)한빛소프트' })
    const w = await mountMain()

    expect(w.find('[data-testid="home-main-greeting"]').text()).toBe('홍길동 님, (주)한빛소프트')
    expect(w.find('h1').text()).toBe('오늘도 우리 회사에 맞는 공고를 찾아 드리겠습니다')
    expect(w.find('input').attributes('aria-label')).toBe('공고명 검색')
  })

  it('[1] 회사명이 없으면 「{이름} 님」만 보인다', async () => {
    login({ id: 1, name: '홍길동', companyName: null })
    const w = await mountMain()

    expect(w.find('[data-testid="home-main-greeting"]').text()).toBe('홍길동 님')
  })

  it('[2] 검색어를 쓰고 Enter를 누르면 앞뒤 공백을 뺀 검색어로 /bids?keyword=에 간다', async () => {
    login({ id: 1, name: '홍길동' })
    const w = await mountMain()

    await search(w, '  시스템 구축 ')

    expect(router.currentRoute.value.path).toBe('/bids')
    expect(router.currentRoute.value.query).toEqual({ keyword: '시스템 구축' })
  })

  it('[2] 검색어가 비어 있으면 「검색」을 눌러 /bids로 간다', async () => {
    login({ id: 1, name: '홍길동' })
    const w = await mountMain()

    await w
      .findAll('button')
      .find((b) => b.text() === '검색')
      .trigger('click')
    await flushPromises()

    expect(router.currentRoute.value.fullPath).toBe('/bids')
  })
})

describe('HomeMain AI 상자 자리 (FR-AI-01.14)', () => {
  it('[6] 찜 목록을 못 불러도 AI 상자 안에만 안내가 있고 인사·검색·할 일 카드는 그대로다', async () => {
    login({ id: 1, name: '홍길동', companyName: '(주)한빛소프트' })
    const w = await mountMain()

    const box = w.find('[data-testid="home-ai"]')
    expect(box.text()).toContain('찜한 사업을 불러오지 못했습니다')
    expect(w.find('[data-testid="home-main-greeting"]').exists()).toBe(true)
    expect(w.find('input[aria-label="공고명 검색"]').exists()).toBe(true)
    expect(w.findAll('[data-testid^="home-task-"]')).toHaveLength(4)
  })
})
