import { mount } from '@vue/test-utils'
import { describe, expect, it } from 'vitest'
import { createMemoryHistory, createRouter } from 'vue-router'

import HomeIntro from '@/components/home/HomeIntro.vue'

// FR-BID-01.14 홈 서비스 소개 · 가입 띠 (디자인 시안 v2 F1 377:10768)
async function mountIntro(props = {}) {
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
  return mount(HomeIntro, { props, global: { plugins: [router] } })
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

    // FR-BID-01.28(지시 16): 얇은 띠라 두 줄(<br>)이 아닌 한 줄 문구로 바뀌어 기대 문자열에 띄어쓰기가 들어간다
    expect(w.find('.home-intro__cta-title').text()).toBe(
      '우리 회사에 맞는 공고, 매일 확인해 보십시오',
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

// FR-BID-01.28 (12/09 예진 지시 16으로 바뀜): 소개 세 칸 + 얇은 가입 띠가 한 구역이고, 푸터와 함께 마지막 화면이다.
// 지시 12의 「두 구역」 테스트([1·2] 다른 구역 · [3])를 새 수용 기준 [1] · [2] · [3]으로 바꿨다 (요구사항이 바뀜)
describe('HomeIntro 한 구역 + 얇은 띠 (FR-BID-01.28)', () => {
  it('[1·2] 로그인 전: 소개 세 칸과 가입 띠가 한 구역(멈춤 · 마지막)이고 띠는 세 칸 뒤에 있다', async () => {
    const w = await mountIntro({ cta: true })

    const sections = w.findAll('section')
    expect(sections).toHaveLength(1)
    expect(sections[0].classes()).toEqual(
      expect.arrayContaining(['home-intro', 'home-snap', 'home-intro--last']),
    )
    const children = sections[0].element.children
    const order = [...children].map((el) => el.className)
    expect(order.indexOf('home-intro__steps')).toBeLessThan(order.indexOf('home-intro__cta'))
    expect(sections[0].find('.home-intro__cta-btn').attributes('href')).toBe('/signup')
  })

  it('[3] 로그인 후: 가입 띠가 없고 소개가 마지막 구역이다', async () => {
    const w = await mountIntro({ cta: false })

    const sections = w.findAll('section')
    expect(sections).toHaveLength(1)
    expect(sections[0].classes()).toEqual(
      expect.arrayContaining(['home-intro', 'home-snap', 'home-intro--last']),
    )
    expect(w.find('.home-intro__cta').exists()).toBe(false)
  })
})
