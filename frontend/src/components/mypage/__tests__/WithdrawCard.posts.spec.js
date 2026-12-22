// FR-USER-03.16 (디자인 시안 v2): 우리 회사 · 마이페이지 문구를 하십시오체로 바꿔(…어요 → …습니다, …세요 → …십시오) 기대 글자를 고침. 확인하는 동작은 그대로다.
import { flushPromises, mount } from '@vue/test-utils'
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest'
import { createMemoryHistory, createRouter } from 'vue-router'

import { getRejoinDate } from '@/api/members'
import WithdrawCard from '@/components/mypage/WithdrawCard.vue'

vi.mock('@/api/members')

// FR-BOARD-01.9 수용 기준 8: 탈퇴 확인 창에 쓴 글 안내 한 줄이 늘 보이고 기존 안내·비밀번호 칸·버튼은 그대로다.
// FR-MYPAGE-01.29: 요구사항 변경으로 창 안내가 짧은 문구의 점 목록이 되어 기대 글자를 고침
const POSTS_NOTICE = '쓴 글과 댓글은 남고, 지울 수 없습니다'

let wrapper

describe('FR-BOARD-01.9 탈퇴 창의 쓴 글 안내', () => {
  beforeEach(() => {
    vi.stubGlobal('visualViewport', {
      width: window.innerWidth,
      height: window.innerHeight,
      offsetLeft: 0,
      offsetTop: 0,
      scale: 1,
      addEventListener() {},
      removeEventListener() {},
    })
    vi.mocked(getRejoinDate).mockReset().mockResolvedValue(null)
  })
  afterEach(() => {
    wrapper?.unmount()
    wrapper = undefined
    document.body.innerHTML = ''
    vi.unstubAllGlobals()
  })

  it('확인 창을 열면 안내 한 줄이 보이고(날짜 조회 전·후 모두), 기존 안내·비밀번호 칸·취소·탈퇴 버튼도 그대로 있다', async () => {
    const router = createRouter({
      history: createMemoryHistory(),
      routes: [{ path: '/', component: { render: () => null } }],
    })
    wrapper = mount(WithdrawCard, {
      attachTo: document.body,
      global: { plugins: [router], stubs: { transition: false } },
    })
    await wrapper
      .findAll('button')
      .find((b) => b.text() === '탈퇴하기')
      .trigger('click')
    await flushPromises()

    const dialog = document.body.querySelector('[role="dialog"]')
    expect(dialog.textContent).toContain(POSTS_NOTICE)
    expect(dialog.textContent).toContain('이 계정으로 다시 로그인할 수 없습니다')
    expect(dialog.textContent).toContain('같은 이메일 재가입: 탈퇴하고 30일 뒤부터')
    expect(dialog.querySelector('#withdraw-password')).not.toBeNull()
    expect([...dialog.querySelectorAll('button')].map((b) => b.textContent.trim())).toEqual(
      expect.arrayContaining(['취소', '탈퇴']),
    )
  })
})
