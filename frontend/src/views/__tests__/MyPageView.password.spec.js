import { flushPromises, mount } from '@vue/test-utils'
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest'

import { changePassword, getMe } from '@/api/members'
import { useAuthStore } from '@/stores/auth'
import MyPageView from '@/views/MyPageView.vue'

vi.mock('@/api/members')

const ME = {
  id: 1,
  name: '홍길동',
  email: 'hong@example.com',
  role: 'OWNER',
  companyId: 10,
  companyName: '테스트(주)',
}

let wrapper
const mountView = () => {
  wrapper = mount(MyPageView, { attachTo: document.body })
  return wrapper
}
const button = (w, text) => w.findAll('button').find((b) => b.text() === text)

describe('MyPageView 비밀번호 변경 카드 (FR-USER-05.10)', () => {
  beforeEach(() => {
    vi.mocked(getMe).mockReset().mockResolvedValue(ME)
    vi.mocked(changePassword).mockReset()
  })
  afterEach(() => {
    wrapper?.unmount()
  })

  it('[1] 「비밀번호 변경」 자리에 카드가 붙어 칸 3개와 「변경」이 있고 「회원 탈퇴」 카드는 제목만 있다', async () => {
    const w = mountView()
    await flushPromises()

    const card = w.find('[data-testid="mypage-card-password"]')
    expect(card.find('h2').text()).toBe('비밀번호 변경')
    expect(card.findAll('input[type="password"]')).toHaveLength(3)
    expect(card.find('button[type="submit"]').text()).toBe('변경')
    const withdraw = w.find('[data-testid="mypage-card-withdraw"]')
    expect(withdraw.text()).toBe(withdraw.find('h2').text())
  })

  it('[7] 요청 중에는 비밀번호 카드만 막히고 내 정보 카드의 「정보 수정」은 막히지 않는다', async () => {
    vi.mocked(changePassword).mockReturnValue(new Promise(() => {}))
    const w = mountView()
    await flushPromises()

    await w.find('#password-current').setValue('oldpass1')
    await w.find('#password-new').setValue('newpass12')
    await w.find('#password-confirm').setValue('newpass12')
    await w.find('button[type="submit"]').trigger('click')
    await flushPromises()

    expect(w.find('#password-current').attributes('readonly')).toBeDefined()
    expect(button(w, '정보 수정').attributes('disabled')).toBeUndefined()
    await button(w, '정보 수정').trigger('click')
    expect(w.find('#my-info-name').exists()).toBe(true)
    expect(w.find('#my-info-name').attributes('readonly')).toBeUndefined()
  })

  it('[8] 성공해도 getMe를 다시 부르지 않고 화면 내 정보와 스토어 member는 그대로다', async () => {
    vi.mocked(changePassword).mockResolvedValue(null)
    const auth = useAuthStore()
    auth.setLogin({ accessToken: 'access', member: ME })
    const w = mountView()
    await flushPromises()
    const stored = auth.member

    await w.find('#password-current').setValue('oldpass1')
    await w.find('#password-new').setValue('newpass12')
    await w.find('#password-confirm').setValue('newpass12')
    await w.find('button[type="submit"]').trigger('click')
    await flushPromises()

    expect(changePassword).toHaveBeenCalledTimes(1)
    expect(w.find('[role="status"]').exists()).toBe(true)
    expect(getMe).toHaveBeenCalledTimes(1)
    expect(auth.member).toEqual(stored)
    expect(auth.accessToken).toBe('access')
    expect(w.find('[data-testid="my-info-row-name"] dd').text()).toBe('홍길동')
  })

  it('[10] 내 정보를 못 불러와도 비밀번호 변경 카드는 쓸 수 있다', async () => {
    vi.mocked(getMe).mockRejectedValue(new Error('x'))
    vi.mocked(changePassword).mockResolvedValue(null)
    const w = mountView()
    await flushPromises()

    await w.find('#password-current').setValue('oldpass1')
    await w.find('#password-new').setValue('newpass12')
    await w.find('#password-confirm').setValue('newpass12')
    await w.find('button[type="submit"]').trigger('click')
    await flushPromises()

    expect(changePassword).toHaveBeenCalledTimes(1)
  })
})
