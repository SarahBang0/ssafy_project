// FR-USER-07.16 로그인 메인 제목 개인 문구 · 회원 종류를 받기 전 자리 잡기
import { flushPromises, mount } from '@vue/test-utils'
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest'
import { createMemoryHistory, createRouter } from 'vue-router'

import HomeMain from '@/components/home/HomeMain.vue'
import { useAuthStore } from '@/stores/auth'

// 제목만 본다. 할 일 카드 · 맞춤 공고 API는 늘 실패로 둔다 (HomeMain.spec.js와 같다).
vi.mock('@/api/plans', () => ({ getBoard: vi.fn(() => Promise.reject(new Error('mock'))) }))
vi.mock('@/api/recommended', () => ({
  getRecommendedBids: vi.fn(() => Promise.reject(new Error('mock'))),
}))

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

async function mountMain(memberType) {
  const auth = useAuthStore()
  auth.setLogin({
    accessToken: 't',
    member: { id: 1, name: '홍길동', companyName: '(주)한빛소프트' },
  })
  auth.memberType = memberType
  wrapper = mount(HomeMain, { global: { plugins: [router] }, attachTo: document.body })
  await flushPromises()
  return wrapper
}

const middle = () => wrapper.find('[data-testid="home-main-company"]')

describe('HomeMain 제목 개인 문구 (FR-USER-07.16)', () => {
  it('[1] 개인 회원이면 제목이 「오늘도 / 내게 맞는 공고를 / 찾아 드리겠습니다」다', async () => {
    await mountMain('PERSONAL')

    expect(wrapper.find('h1').text()).toBe('오늘도 내게 맞는 공고를 찾아 드리겠습니다')
    expect(middle().classes()).not.toContain('home-main__line--pending')
  })

  it('[2] 기업 회원은 그대로 「{회사 이름}에 맞는 공고를」이다', async () => {
    await mountMain('COMPANY')

    expect(wrapper.find('h1').text()).toBe('오늘도 (주)한빛소프트에 맞는 공고를 찾아 드리겠습니다')
    expect(middle().classes()).not.toContain('home-main__line--pending')
  })

  it('[2] 회원 종류를 받기 전에는 기업 문구로 자리만 잡고 가렸다가, 개인으로 받으면 「내게」로 보인다', async () => {
    await mountMain(null)

    expect(middle().text()).toBe('(주)한빛소프트에 맞는 공고를')
    expect(middle().classes()).toContain('home-main__line--pending')

    useAuthStore().memberType = 'PERSONAL'
    await flushPromises()
    expect(middle().text()).toBe('내게 맞는 공고를')
    expect(middle().classes()).not.toContain('home-main__line--pending')
  })
})
