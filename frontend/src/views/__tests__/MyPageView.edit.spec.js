// FR-USER-03.16 (디자인 시안 v2): 우리 회사 · 마이페이지 문구를 하십시오체로 바꿔(…어요 → …습니다, …세요 → …십시오) 기대 글자를 고침. 확인하는 동작은 그대로다.
import { flushPromises, mount } from '@vue/test-utils'
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest'

import { getMe, updateName } from '@/api/members'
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

// 연결되지 않은 form은 jsdom에서 제출되지 않아 문서에 붙여 mount한다
let wrapper
const mountView = () => {
  wrapper = mount(MyPageView, { attachTo: document.body })
  return wrapper
}
const button = (w, text) => w.findAll('button').find((b) => b.text() === text)

describe('MyPageView 이름 수정 (FR-USER-05.9)', () => {
  beforeEach(() => {
    vi.mocked(getMe).mockReset().mockResolvedValue(ME)
    vi.mocked(updateName).mockReset()
  })

  afterEach(() => {
    wrapper?.unmount()
  })

  it('[6] 성공하면 화면 이름이 응답 값으로 바뀌고 스토어 member가 응답으로 바뀐다', async () => {
    const saved = { ...ME, name: '김철수(정규화)' }
    vi.mocked(updateName).mockResolvedValue(saved)
    const auth = useAuthStore()
    const w = mountView()
    await flushPromises()

    await button(w, '정보 수정').trigger('click')
    await w.find('#my-info-name').setValue('  김철수  ')
    await button(w, '저장').trigger('click')
    await flushPromises()

    expect(updateName).toHaveBeenCalledWith('김철수')
    expect(w.find('[data-testid="my-info-row-name"] dd').text()).toBe('김철수(정규화)')
    expect(auth.member).toEqual(saved)
    expect(button(w, '정보 수정').exists()).toBe(true)
    expect(getMe).toHaveBeenCalledTimes(1)
  })

  it('[7] 실패하면 화면 이름과 스토어 member는 바뀌지 않는다', async () => {
    vi.mocked(updateName).mockRejectedValue(new Error('x'))
    const auth = useAuthStore()
    auth.setMember(ME)
    const w = mountView()
    await flushPromises()

    await button(w, '정보 수정').trigger('click')
    await w.find('#my-info-name').setValue('김철수')
    await button(w, '저장').trigger('click')
    await flushPromises()

    expect(w.find('[role="alert"]').text()).toBe('잠시 후 다시 시도해 주십시오')
    expect(auth.member).toEqual(ME)
    expect(w.find('#my-info-name').element.value).toBe('김철수')
  })

  it('[5] 저장 요청 중에도 비밀번호 변경·회원 탈퇴 카드는 그대로 보인다', async () => {
    vi.mocked(updateName).mockReturnValue(new Promise(() => {}))
    const w = mountView()
    await flushPromises()

    await button(w, '정보 수정').trigger('click')
    await w.find('#my-info-name').setValue('김철수')
    await button(w, '저장').trigger('click')

    expect(w.find('[data-testid="mypage-card-password"] h2').text()).toBe('비밀번호 변경')
    expect(w.find('[data-testid="mypage-card-withdraw"] h2').text()).toBe('회원 탈퇴')
  })
})
