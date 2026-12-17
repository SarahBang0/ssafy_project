import { mount } from '@vue/test-utils'
import { describe, expect, it } from 'vitest'
import { createMemoryHistory, createRouter } from 'vue-router'

import HomeIntro from '@/components/home/HomeIntro.vue'

// FR-BID-01.14 홈 서비스 소개 · 가입 띠 (디자인 시안 v2 F1 377:10768)
// FR-BID-01.34 (배포 검수 11 · 23): 세 칸 제목이 「맞춤 공고 · 입찰 준비 · 질문과 리뷰」로, 가입 띠 문구는 없어지고 그림이 그 자리에 와서
// 세 칸 제목 기대값과 「매일 확인해 보십시오」 검사를 새 문구 · 「문구 없음」으로 바꿨다 (링크 · 버튼 검사는 그대로).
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
  it('세 칸(맞춤 공고 · 입찰 준비 · 질문과 리뷰)이 순서대로 있고 각각 이미 있는 화면으로 간다', async () => {
    const w = await mountIntro()

    expect(w.findAll('h3').map((h) => h.text())).toEqual(['맞춤 공고', '입찰 준비', '질문과 리뷰'])
    expect(w.findAll('.home-intro__link').map((a) => [a.text(), a.attributes('href')])).toEqual([
      ['맞춤 공고 바로 가기 →', '/recommended'],
      ['입찰 진행 보드 바로 가기 →', '/plans'],
      ['커뮤니티 바로 가기 →', '/posts'],
    ])
  })

  it('가입 띠에는 문구가 없고(01.34 5번) 버튼은 /signup이다', async () => {
    const w = await mountIntro()

    expect(w.find('.home-intro__cta-title').exists()).toBe(false)
    expect(w.find('.home-intro__cta').text()).not.toContain('매일 확인해 보십시오')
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
// FR-BID-01.53 (요구사항 변경, D-111): 전에는 이 구역에 멈춤 · 마지막 화면 클래스(home-snap · home-intro--last)가 있다고 기대했다. 이제 다른 구역처럼 내용 높이라 둘 다 없다
describe('HomeIntro 한 구역 + 얇은 띠 (FR-BID-01.28)', () => {
  it('[1·2] 로그인 전: 소개 세 칸과 가입 띠가 한 구역(멈춤 · 마지막 화면 높이 없음)이고 띠는 세 칸 뒤에 있다', async () => {
    const w = await mountIntro({ loggedIn: false })

    const sections = w.findAll('section')
    expect(sections).toHaveLength(1)
    expect(sections[0].classes()).toContain('home-intro')
    expect(sections[0].classes()).not.toContain('home-snap')
    expect(sections[0].classes()).not.toContain('home-intro--last')
    const children = sections[0].element.children
    const order = [...children].map((el) => el.className)
    expect(order.indexOf('home-intro__steps')).toBeLessThan(order.indexOf('home-intro__cta'))
    expect(sections[0].find('.home-intro__cta-btn').attributes('href')).toBe('/signup')
  })

  // FR-BID-01.41 5 (요구사항 변경): 로그인 후에도 같은 띠가 있고 버튼만 「맞춤 공고 전체 보기 →」(/recommended)다. 전에는 가입 띠가 없다고 기대했다
  it('[3] 로그인 후: 같은 띠(유리 그림 + 오른쪽 버튼)가 있고 버튼만 「맞춤 공고 전체 보기 →」 /recommended다', async () => {
    const w = await mountIntro({ loggedIn: true })

    const sections = w.findAll('section')
    expect(sections).toHaveLength(1)
    expect(sections[0].classes()).toContain('home-intro')
    expect(sections[0].classes()).not.toContain('home-snap')
    expect(sections[0].classes()).not.toContain('home-intro--last')
    expect(w.find('.home-intro__cta img.home-intro__glass').exists()).toBe(true)
    const btn = w.find('.home-intro__cta-btn')
    expect(btn.text()).toBe('맞춤 공고 전체 보기 →')
    expect(btn.attributes('href')).toBe('/recommended')
  })
})

// FR-BID-01.34 (배포 검수 14 · 15 · 23 · 24 · 11)
describe('HomeIntro 배포 검수 홈 2 (FR-BID-01.34)', () => {
  it('제목은 「중소기업의 공공입찰, 입찰떡이 돕습니다」 한 문장이고 「공공입찰」만 청록, 「입찰떡이 돕습니다」는 한 덩어리다', async () => {
    const w = await mountIntro()
    const title = w.find('h2')

    expect(title.text().replace(/\s+/g, ' ')).toBe('중소기업의 공공입찰, 입찰떡이 돕습니다')
    expect(title.find('.home-intro__accent').text()).toBe('공공입찰')
    expect(title.find('.home-intro__keep').text()).toBe('입찰떡이 돕습니다')
    expect(title.find('br').exists()).toBe(false)
  })

  it('세 칸 설명은 확정 문구이고, 글(번호 · 제목 · 설명 · 링크)이 그림보다 앞에 있다', async () => {
    const w = await mountIntro()

    expect(w.findAll('.home-intro__desc').map((p) => p.text())).toEqual([
      '회사 업종·지역·금액에 맞는 공고만 모아 보여 드립니다',
      '참가 자격을 미리 확인하고, 마감까지 할 일을 보드에서 챙깁니다',
      '공고 내용은 AI에게 묻고, 발주 기관 이야기는 다른 회사 리뷰로 확인합니다',
    ])
    for (const step of w.findAll('.home-intro__step')) {
      const children = step.element.children
      expect(children[0].classList.contains('home-intro__body')).toBe(true)
      expect(children[1].tagName).toBe('IMG')
    }
  })

  it('가입 띠의 그림은 유리 그림 하나다', async () => {
    const w = await mountIntro()

    expect(w.find('.home-intro__cta').findAll('img')).toHaveLength(1)
    expect(w.find('.home-intro__cta img').classes()).toContain('home-intro__glass')
  })
})
