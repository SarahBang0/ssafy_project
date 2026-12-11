// FR-USER-07.18 로그인 메인 알약 개인 문구 · 회원 종류를 받기 전 자리 잡기
import { flushPromises, mount } from '@vue/test-utils'
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest'
import { createMemoryHistory, createRouter } from 'vue-router'

import HomeMain from '@/components/home/HomeMain.vue'
import { useAuthStore } from '@/stores/auth'

// 알약만 본다. 맞춤 공고 응답은 기준 시각만 있는 빈 목록이고, 보드는 늘 실패로 둔다.
vi.mock('@/api/plans', () => ({ getBoard: vi.fn(() => Promise.reject(new Error('mock'))) }))
vi.mock('@/api/recommended', () => ({
  getRecommendedBids: vi.fn(() =>
    Promise.resolve({ items: [], totalCount: 0, collectedAt: '2026-12-05T09:00:00+09:00' }),
  ),
}))

let wrapper

beforeEach(async () => {
  const router = createRouter({
    history: createMemoryHistory(),
    routes: [{ path: '/:any(.*)*', component: { template: '<div />' } }],
  })
  await router.push('/')
  await router.isReady()
  useAuthStore().setLogin({
    accessToken: 't',
    member: { id: 1, name: '홍길동', companyName: '(주)한빛소프트' },
  })
  wrapper = mount(HomeMain, { global: { plugins: [router] }, attachTo: document.body })
})

afterEach(() => {
  wrapper?.unmount()
  wrapper = undefined
})

const pill = () => wrapper.find('[data-testid="home-main-pill"]')
const who = () => wrapper.find('[data-testid="home-main-pill-who"]')

describe('HomeMain 알약 개인 문구 (FR-USER-07.18)', () => {
  it('[1] 개인 회원이면 「기준 시각 · 내 맞춤 조건」이다', async () => {
    useAuthStore().memberType = 'PERSONAL'
    await flushPromises()

    expect(pill().text()).toBe('12월 5일 09:00 기준 · 내 맞춤 조건')
    expect(who().classes()).not.toContain('home-main__pill-who--pending')
  })

  it('[1][6] 기업 회원은 그대로 「기준 시각 · {회사 이름} 맞춤 조건」이다', async () => {
    useAuthStore().memberType = 'COMPANY'
    await flushPromises()

    expect(pill().text()).toBe('12월 5일 09:00 기준 · (주)한빛소프트 맞춤 조건')
    expect(who().classes()).not.toContain('home-main__pill-who--pending')
  })

  it('[5] 회원 종류를 받기 전에는 회사 부분만 기업 글자로 가리고 기준 시각은 보이며, 개인으로 받으면 「내 맞춤 조건」이다', async () => {
    await flushPromises()

    expect(pill().text()).toBe('12월 5일 09:00 기준 · (주)한빛소프트 맞춤 조건')
    expect(who().text()).toBe('(주)한빛소프트 맞춤 조건')
    expect(who().classes()).toContain('home-main__pill-who--pending')

    useAuthStore().memberType = 'PERSONAL'
    await flushPromises()
    expect(who().text()).toBe('내 맞춤 조건')
    expect(who().classes()).not.toContain('home-main__pill-who--pending')
  })

  it('[1] 개인 회원은 회사 이름이 없어도 「내 맞춤 조건」이다', async () => {
    useAuthStore().member = { id: 1, name: '홍길동', companyName: null }
    useAuthStore().memberType = 'PERSONAL'
    await flushPromises()

    expect(pill().text()).toBe('12월 5일 09:00 기준 · 내 맞춤 조건')
  })
})
