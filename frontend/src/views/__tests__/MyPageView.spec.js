import { mount } from '@vue/test-utils'
import { describe, expect, it, vi } from 'vitest'

import MyPageView from '@/views/MyPageView.vue'

// getMe는 끝나지 않는 Promise로 막아, 이 파일이 실제 네트워크 차단에 기대지 않게 한다 (05.8 검증은 MyPageView.profile.spec.js)
vi.mock('@/api/members', () => ({ getMe: () => new Promise(() => {}) }))

// FR-USER-05.7 마이페이지 틀. 카드 안 내용은 05.8·05.10·05.11이 채운다.
describe('MyPageView (FR-USER-05.7)', () => {
  it('[1] 제목 h1 「마이페이지」가 보인다', () => {
    const wrapper = mount(MyPageView)

    const h1 = wrapper.findAll('h1')
    expect(h1).toHaveLength(1)
    expect(h1[0].text()).toBe('마이페이지')
  })

  it('[2] 카드 세 칸의 제목이 「내 정보」·「비밀번호 변경」·「회원 탈퇴」 순서로 h2로 보인다', () => {
    const wrapper = mount(MyPageView)

    const titles = wrapper.findAll('h2').map((h) => h.text())
    expect(titles).toEqual(['내 정보', '비밀번호 변경', '회원 탈퇴'])
  })

  // FR-USER-05.8로 내 정보 카드에는 내용이 생겼다. 제목만 있는 칸은 비밀번호 변경·회원 탈퇴 둘이다.
  it('[2] 비밀번호 변경·회원 탈퇴 카드 안에는 제목 말고 다른 글자가 없다', () => {
    const wrapper = mount(MyPageView)

    const cards = wrapper.findAll('.v-card')
    expect(cards).toHaveLength(3)
    ;['mypage-card-password', 'mypage-card-withdraw'].forEach((testid) => {
      const card = wrapper.find(`[data-testid="${testid}"]`)
      expect(card.text()).toBe(card.find('h2').text())
    })
  })
})
