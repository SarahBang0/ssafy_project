// FR-USER-07.18 홈 2구역 제목 · 첫 요약 칸 개인 문구 · 회원 종류를 받기 전 자리 잡기
import { mount } from '@vue/test-utils'
import { afterEach, describe, expect, it, vi } from 'vitest'
import { createMemoryHistory, createRouter } from 'vue-router'

import HomeMatched from '@/components/home/HomeMatched.vue'
import { useAuthStore } from '@/stores/auth'

vi.mock('@/api/watches', () => ({
  watchBid: vi.fn(),
  unwatchBid: vi.fn(),
  watchPreSpec: vi.fn(),
  unwatchPreSpec: vi.fn(),
}))
vi.mock('@/api/recommended', () => ({ getRecommendedBids: vi.fn() }))

let wrapper
afterEach(() => {
  wrapper?.unmount()
  wrapper = undefined
})

function mountMatched(memberType) {
  const auth = useAuthStore()
  auth.setLogin({ accessToken: 't', member: { id: 1, name: '홍길동', companyName: '(주)한빛' } })
  auth.memberType = memberType
  const router = createRouter({
    history: createMemoryHistory(),
    routes: [{ path: '/:pathMatch(.*)*', component: { template: '<div />' } }],
  })
  wrapper = mount(HomeMatched, {
    props: { status: 'ready', companyName: '(주)한빛' },
    global: { plugins: [router] },
  })
  return wrapper
}

const title = () => wrapper.find('[data-testid="home-matched-title"]')
const tabName = () => wrapper.find('[data-testid="home-tab-matched"] .home-matched__tab-name')

describe('HomeMatched 개인 문구 (FR-USER-07.18)', () => {
  it('[2][3] 개인 회원이면 제목이 「내게 맞는 공고」, 첫 칸이 「내 맞춤」이고 다른 칸 · 머리 글자는 그대로다', () => {
    mountMatched('PERSONAL')

    expect(title().text()).toBe('내게 맞는 공고')
    expect(tabName().text()).toBe('내 맞춤')
    expect(wrapper.find('.home-matched__eyebrow').text()).toBe('FOR (주)한빛')
    expect(wrapper.find('[data-testid="home-tab-closing-week"]').text()).toContain('이번 주 마감')
    expect(title().classes()).not.toContain('home-matched__pending')
  })

  it('[6] 기업 회원은 그대로 「우리 회사 맞춤 공고」 · 「우리 회사 맞춤」이다', () => {
    mountMatched('COMPANY')

    expect(title().text()).toBe('우리 회사 맞춤 공고')
    expect(tabName().text()).toBe('우리 회사 맞춤')
    expect(title().classes()).not.toContain('home-matched__pending')
    expect(tabName().classes()).not.toContain('home-matched__pending')
  })

  it('[5] 회원 종류를 받기 전에는 제목 · 첫 칸이 기업 글자로 가려져 있다가, 개인으로 받으면 바뀐다', async () => {
    mountMatched(null)

    expect(title().text()).toBe('우리 회사 맞춤 공고')
    expect(title().classes()).toContain('home-matched__pending')
    expect(tabName().text()).toBe('우리 회사 맞춤')
    expect(tabName().classes()).toContain('home-matched__pending')

    useAuthStore().memberType = 'PERSONAL'
    await wrapper.vm.$nextTick()
    expect(title().text()).toBe('내게 맞는 공고')
    expect(title().classes()).not.toContain('home-matched__pending')
    expect(tabName().text()).toBe('내 맞춤')
  })
})
