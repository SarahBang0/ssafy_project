// FR-USER-03.16 (디자인 시안 v2): 우리 회사 · 마이페이지 문구를 하십시오체로 바꿔(…어요 → …습니다, …세요 → …십시오) 기대 글자를 고침. 확인하는 동작은 그대로다.
import { flushPromises, mount } from '@vue/test-utils'
import { beforeEach, describe, expect, it, vi } from 'vitest'

import ApiError from '@/api/ApiError'
import { getMe } from '@/api/members'
import MyInfoCard from '@/components/mypage/MyInfoCard.vue'
import { useAuthStore } from '@/stores/auth'
import MyPageView from '@/views/MyPageView.vue'

vi.mock('@/api/members')

// 05.7 틀 테스트(MyPageView.spec.js)와 따로, 내 정보 불러오기(05.8)만 본다.
const ME = {
  id: 1,
  name: '홍길동',
  email: 'hong@example.com',
  role: 'OWNER',
  companyId: 10,
  companyName: '새 회사(주)',
}
const STORE_MEMBER = { ...ME, name: '스토어 이름', companyName: '옛 회사(주)' }

function deferred() {
  let resolve
  let reject
  const promise = new Promise((res, rej) => {
    resolve = res
    reject = rej
  })
  return { promise, resolve, reject }
}

const card = (w) => w.findComponent(MyInfoCard)
const retryButton = (w) => w.findAll('button').find((b) => b.text() === '다시 시도')
const editButton = (w) => w.findAll('button').find((b) => b.text() === '정보 수정')

describe('MyPageView 내 정보 불러오기 (FR-USER-05.8)', () => {
  beforeEach(() => {
    vi.mocked(getMe).mockReset()
  })

  it('[1] 들어오면 getMe를 한 번 부르고, 스토어 member를 먼저 보이지 않는다', async () => {
    useAuthStore().setMember(STORE_MEMBER)
    vi.mocked(getMe).mockReturnValue(deferred().promise)

    const w = mount(MyPageView)
    await flushPromises()

    expect(getMe).toHaveBeenCalledTimes(1)
    expect(card(w).props('status')).toBe('loading')
    expect(w.text()).not.toContain('스토어 이름')
    expect(w.text()).not.toContain('옛 회사(주)')
  })

  it('[2] 부르는 동안 카드 자리에 로딩(role="status")이 있고 「정보 수정」은 없다', async () => {
    vi.mocked(getMe).mockReturnValue(deferred().promise)

    const w = mount(MyPageView)
    await flushPromises()

    expect(card(w).find('[role="status"]').exists()).toBe(true)
    expect(editButton(w)).toBeUndefined()
  })

  it('[3] 성공하면 응답의 이름·이메일·회사·역할이 보이고 「정보 수정」이 있다', async () => {
    vi.mocked(getMe).mockResolvedValue(ME)

    const w = mount(MyPageView)
    await flushPromises()

    expect(card(w).props('status')).toBe('ready')
    const values = w.findAll('dd').map((dd) => dd.text())
    expect(values).toEqual(['홍길동', 'hong@example.com', '새 회사(주)', '대표'])
    expect(editButton(w).exists()).toBe(true)
  })

  it('[4] 성공하면 스토어 member가 응답으로 바뀐다', async () => {
    const auth = useAuthStore()
    auth.setMember(STORE_MEMBER)
    vi.mocked(getMe).mockResolvedValue(ME)

    mount(MyPageView)
    await flushPromises()

    expect(auth.member).toEqual(ME)
  })

  it.each([
    ['500', new ApiError({ code: 'INTERNAL_ERROR', status: 500 })],
    ['NETWORK_ERROR', new ApiError({ code: 'NETWORK_ERROR' })],
  ])(
    '[6] %s로 실패하면 안내와 「다시 시도」가 보이고, 누르면 다시 부르며 그 동안 누를 수 없다',
    async (_label, error) => {
      const auth = useAuthStore()
      auth.setMember(STORE_MEMBER)
      const second = deferred()
      vi.mocked(getMe).mockRejectedValueOnce(error).mockReturnValueOnce(second.promise)

      const w = mount(MyPageView)
      await flushPromises()

      expect(card(w).props('status')).toBe('error')
      expect(w.text()).toContain('내 정보를 불러오지 못했습니다')
      expect(editButton(w)).toBeUndefined()
      expect(auth.member).toEqual(STORE_MEMBER)

      await retryButton(w).trigger('click')
      expect(getMe).toHaveBeenCalledTimes(2)
      expect(retryButton(w).attributes('disabled')).toBeDefined()
      await retryButton(w).trigger('click')
      expect(getMe).toHaveBeenCalledTimes(2)

      second.resolve(ME)
      await flushPromises()
      expect(card(w).props('status')).toBe('ready')
      expect(w.text()).toContain('hong@example.com')
    },
  )

  // 인터셉터가 재발급에 실패하면 스토어를 비우고 로그인으로 보낸 뒤 401을 던진다.
  const rejectAfterClear = (auth) => () => {
    auth.clear()
    return Promise.reject(new ApiError({ code: 'UNAUTHORIZED', status: 401 }))
  }

  it('[7] 401과 함께 스토어가 비워지면(로그인으로 보냄) 화면은 오류 문구를 띄우지 않는다', async () => {
    const auth = useAuthStore()
    auth.setLogin({ accessToken: 'access', member: STORE_MEMBER })
    vi.mocked(getMe).mockImplementation(rejectAfterClear(auth))

    const w = mount(MyPageView)
    await flushPromises()

    expect(auth.isLoggedIn).toBe(false)
    expect(w.text()).not.toContain('불러오지 못했어요')
    expect(retryButton(w)).toBeUndefined()
    expect(card(w).props('status')).toBe('loading')
  })

  it('[7] 재발급 뒤 다시 보낸 요청이 또 401이어서 로그인 상태가 그대로면 일반 실패와 같이 보인다', async () => {
    const auth = useAuthStore()
    auth.setLogin({ accessToken: 'access', member: STORE_MEMBER })
    vi.mocked(getMe).mockRejectedValue(new ApiError({ code: 'UNAUTHORIZED', status: 401 }))

    const w = mount(MyPageView)
    await flushPromises()

    expect(auth.isLoggedIn).toBe(true)
    expect(card(w).props('status')).toBe('error')
    expect(w.text()).toContain('내 정보를 불러오지 못했습니다')
    expect(retryButton(w)).toBeDefined()
  })

  it('[7] 오류 뒤 「다시 시도」에서 스토어가 비워지는 401이 오면 실패 문구와 「다시 시도」가 남지 않는다', async () => {
    const auth = useAuthStore()
    auth.setLogin({ accessToken: 'access', member: STORE_MEMBER })
    vi.mocked(getMe)
      .mockRejectedValueOnce(new ApiError({ code: 'INTERNAL_ERROR', status: 500 }))
      .mockImplementationOnce(rejectAfterClear(auth))

    const w = mount(MyPageView)
    await flushPromises()
    expect(w.text()).toContain('내 정보를 불러오지 못했습니다')

    await retryButton(w).trigger('click')
    await flushPromises()

    expect(getMe).toHaveBeenCalledTimes(2)
    expect(w.text()).not.toContain('불러오지 못했어요')
    expect(retryButton(w)).toBeUndefined()
    expect(card(w).props('status')).toBe('loading')
  })

  it.each([
    ['로딩', () => vi.mocked(getMe).mockReturnValue(deferred().promise)],
    ['실패', () => vi.mocked(getMe).mockRejectedValue(new ApiError({ code: 'X', status: 500 }))],
    ['성공', () => vi.mocked(getMe).mockResolvedValue(ME)],
  ])('[8] 내 정보가 %s여도 비밀번호 변경·회원 탈퇴 카드가 보인다', async (_label, arrange) => {
    arrange()

    const w = mount(MyPageView)
    await flushPromises()

    expect(w.find('[data-testid="mypage-card-password"] h2').text()).toBe('비밀번호 변경')
    expect(w.find('[data-testid="mypage-card-withdraw"] h2').text()).toBe('회원 탈퇴')
  })

  it('[9] 화면에 보이는 값은 응답이다: 스토어 member가 null이어도, 이후 비어도 깨지지 않는다', async () => {
    const auth = useAuthStore()
    expect(auth.member).toBeNull()
    vi.mocked(getMe).mockResolvedValue(ME)

    const w = mount(MyPageView)
    await flushPromises()
    expect(w.text()).toContain('홍길동')

    auth.clear()
    await flushPromises()

    expect(auth.member).toBeNull()
    expect(w.text()).toContain('홍길동')
    expect(w.text()).toContain('새 회사(주)')
  })
})
