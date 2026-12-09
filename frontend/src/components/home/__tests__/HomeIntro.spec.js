import { mount } from '@vue/test-utils'
import { describe, expect, it } from 'vitest'
import { createMemoryHistory, createRouter } from 'vue-router'

import HomeIntro from '@/components/home/HomeIntro.vue'

// FR-BID-01.14 홈 서비스 소개 · 가입 띠 (디자인 시안 v2 F1 377:10768)
async function mountIntro() {
  const page = { render: () => null }
  const router = createRouter({
    history: createMemoryHistory(),
    routes: ['/', '/recommended', '/plans', '/posts', '/signup'].map((path) => ({
      path,
      component: page,
    })),
  })
  router.push('/')
  await router.isReady()
  return mount(HomeIntro, { global: { plugins: [router] } })
}

describe('HomeIntro', () => {
  it('세 칸(찾기 · 준비 · 묻고 나누기)이 순서대로 있고 각각 이미 있는 화면으로 간다', async () => {
    const w = await mountIntro()

    expect(w.findAll('h3').map((h) => h.text())).toEqual(['찾기', '준비', '묻고 나누기'])
    expect(w.findAll('.home-intro__link').map((a) => [a.text(), a.attributes('href')])).toEqual([
      ['맞춤 공고 바로 가기 →', '/recommended'],
      ['입찰 진행 보드 바로 가기 →', '/plans'],
      ['커뮤니티 바로 가기 →', '/posts'],
    ])
  })

  it('가입 띠는 「매일 확인해 보십시오」이고 버튼은 /signup이다', async () => {
    const w = await mountIntro()

    expect(w.find('.home-intro__cta-title').text()).toBe(
      '우리 회사에 맞는 공고,매일 확인해 보십시오',
    )
    const cta = w.find('.home-intro__cta-btn')
    expect(cta.text()).toBe('회원가입하고 맞춤 공고 받기 →')
    expect(cta.attributes('href')).toBe('/signup')
  })

  it('그림은 꾸밈이라 읽기 프로그램에서 감춘다 (alt 빈 값)', async () => {
    const w = await mountIntro()

    for (const img of w.findAll('img')) expect(img.attributes('alt')).toBe('')
  })
})
