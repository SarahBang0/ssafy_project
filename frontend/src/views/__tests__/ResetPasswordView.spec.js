// FR-USER-02.11 (디자인 시안 v2): 계정 화면 문구를 하십시오체로 바꿔(…요 → …습니다, …세요 → …십시오) 기대 글자를 고침. 확인하는 동작은 그대로다.
import { flushPromises, mount } from '@vue/test-utils'
import { afterEach, beforeEach, describe, it, expect, vi } from 'vitest'
import { createMemoryHistory, createRouter } from 'vue-router'

import ApiError from '@/api/ApiError'
import { confirmPasswordReset } from '@/api/auth'
import { useAuthStore } from '@/stores/auth'
import ResetPasswordView from '@/views/ResetPasswordView.vue'

vi.mock('@/api/auth')

const apiError = (code, status, message = '서버 메시지') => new ApiError({ code, message, status })
// FR-MYPAGE-01.17: 화면 글이 하십시오체로 바뀌어 기대 글자를 고침
const RULE = '비밀번호는 8~64자, 영문과 숫자를 포함해야 합니다'
const LINK_INVALID = '링크가 만료되었거나 이미 사용됐습니다'
const member = {
  id: 1,
  name: '홍길동',
  email: 'a@b.com',
  role: 'OWNER',
  companyId: 10,
  companyName: '테스트(주)',
}

function deferred() {
  let resolve
  const promise = new Promise((res) => {
    resolve = res
  })
  return { promise, resolve }
}

let wrapper

async function mountAt(path) {
  const page = { render: () => null }
  const router = createRouter({
    history: createMemoryHistory(),
    routes: [
      { path: '/reset-password', component: ResetPasswordView },
      { path: '/forgot-password', component: page },
      { path: '/login', component: page },
      { path: '/', component: page },
    ],
  })
  await router.push('/')
  await router.push(path)
  await router.isReady()
  const replace = vi.spyOn(router, 'replace')
  wrapper = mount(ResetPasswordView, { attachTo: document.body, global: { plugins: [router] } })
  await flushPromises()
  return { router, replace }
}

const pw = () => wrapper.find('#reset-password')
const confirm = () => wrapper.find('#reset-password-confirm')
const pwHelp = () => wrapper.find('#reset-password-help')
const confirmError = () => wrapper.find('#reset-password-confirm-error')
const submitButton = () => wrapper.find('button[type="submit"]')
const invalidBox = () => wrapper.find('[data-testid="reset-invalid"]')
async function fill(a, b) {
  await pw().setValue(a)
  await confirm().setValue(b)
}
async function submit() {
  await wrapper.find('form').trigger('submit')
  await flushPromises()
}

beforeEach(() => {
  vi.mocked(confirmPasswordReset).mockReset()
})
afterEach(() => {
  wrapper?.unmount()
  wrapper = undefined
})

describe('ResetPasswordView 토큰 (FR-USER-08.8)', () => {
  it('token을 읽자마자 주소에서 token만 지우고(다른 쿼리 · 해시는 남김) 폼을 보인다', async () => {
    const { router } = await mountAt('/reset-password?token=T&utm=mail#top')

    const now = router.currentRoute.value
    expect(now.path).toBe('/reset-password')
    expect(now.query).toEqual({ utm: 'mail' })
    expect(now.hash).toBe('#top')
    expect(wrapper.find('form').exists()).toBe(true)
  })

  it('주소에서 지운 뒤 제출하면 읽어 둔 토큰을 쓴다 ({ token: "T", newPassword })', async () => {
    vi.mocked(confirmPasswordReset).mockResolvedValue(null)
    await mountAt('/reset-password?token=T')
    await fill(' pass1234 ', ' pass1234 ')

    await submit()

    expect(confirmPasswordReset).toHaveBeenCalledTimes(1)
    expect(confirmPasswordReset).toHaveBeenCalledWith({ token: 'T', newPassword: ' pass1234 ' })
  })

  it('뒤로 가기 기록에도 토큰이 남지 않는다 (replace)', async () => {
    const { router } = await mountAt('/reset-password?token=T')

    router.back()
    await flushPromises()

    expect(router.currentRoute.value.fullPath).toBe('/')
  })

  it.each([
    ['없음', '/reset-password'],
    ['빈 값', '/reset-password?token='],
    ['여러 개', '/reset-password?token=a&token=b'],
  ])(
    '토큰 %s → 폼 대신 링크 오류 안내와 「비밀번호 찾기 다시 하기」(/forgot-password), 요청 없음',
    async (_, path) => {
      const { router } = await mountAt(path)

      expect(wrapper.find('form').exists()).toBe(false)
      expect(invalidBox().text()).toContain(LINK_INVALID)
      const retry = invalidBox().find('a')
      expect(retry.text()).toBe('비밀번호 찾기 다시 하기')
      expect(retry.attributes('href')).toBe('/forgot-password')
      expect(router.currentRoute.value.query.token).toBeUndefined()
      expect(confirmPasswordReset).not.toHaveBeenCalled()
    },
  )
})

describe('ResetPasswordView 폼 (FR-USER-08.8)', () => {
  it('제목 · 두 칸(type=password, autocomplete=new-password) · 규칙 안내 · 「비밀번호 바꾸기」', async () => {
    await mountAt('/reset-password?token=T')

    expect(wrapper.find('h1').text()).toBe('새 비밀번호 정하기')
    expect(wrapper.find('label[for="reset-password"]').text()).toBe('새 비밀번호')
    expect(wrapper.find('label[for="reset-password-confirm"]').text()).toBe('새 비밀번호 확인')
    for (const input of [pw(), confirm()]) {
      expect(input.attributes('type')).toBe('password')
      expect(input.attributes('autocomplete')).toBe('new-password')
    }
    expect(pwHelp().text()).toBe(RULE)
    expect(pwHelp().classes()).not.toContain('text-error')
    expect(submitButton().text()).toBe('비밀번호 바꾸기')
  })

  it.each(['pass123', 'a'.repeat(65) + '1', 'abcdefgh', '12345678', '비밀번호abc123'])(
    '규칙 위반 %j → 안내가 오류로 바뀌고, 요청 없음, 새 비밀번호 칸에 포커스',
    async (value) => {
      await mountAt('/reset-password?token=T')
      await fill(value, value)

      await submit()

      expect(pwHelp().text()).toBe(RULE)
      expect(pwHelp().classes()).toContain('text-error')
      expect(document.activeElement).toBe(pw().element)
      expect(confirmPasswordReset).not.toHaveBeenCalled()
    },
  )

  it('두 칸이 다르면 확인 칸 아래 「비밀번호가 서로 달라요」, 요청 없음, 확인 칸에 포커스', async () => {
    await mountAt('/reset-password?token=T')
    await fill('pass1234', 'pass12345')

    await submit()

    expect(confirmError().text()).toBe('비밀번호가 서로 달라요')
    expect(document.activeElement).toBe(confirm().element)
    expect(confirmPasswordReset).not.toHaveBeenCalled()
  })

  it('확인 칸은 벗어날 때도 본다. 새 비밀번호를 고치면 확인 칸 오류가 사라진다', async () => {
    await mountAt('/reset-password?token=T')
    await fill('pass1234', 'other1234')

    await confirm().trigger('blur')
    expect(confirmError().text()).toBe('비밀번호가 서로 달라요')

    await pw().setValue('pass12345')
    expect(confirmError().exists()).toBe(false)
  })

  it('새 비밀번호 규칙은 제출할 때만 본다 (입력 중에는 안내 그대로)', async () => {
    await mountAt('/reset-password?token=T')

    await pw().setValue('a')
    await confirm().trigger('blur')

    expect(pwHelp().classes()).not.toContain('text-error')
  })

  it('보내는 동안 버튼이 로딩 · 막힘이고 여러 번 보내도 요청은 한 번이다', async () => {
    const pending = deferred()
    vi.mocked(confirmPasswordReset).mockReturnValue(pending.promise)
    await mountAt('/reset-password?token=T')
    await fill('pass1234', 'pass1234')

    await wrapper.find('form').trigger('submit')
    await wrapper.find('form').trigger('submit')
    await flushPromises()

    expect(confirmPasswordReset).toHaveBeenCalledTimes(1)
    expect(submitButton().attributes('disabled')).toBeDefined()
    expect(submitButton().classes()).toContain('v-btn--loading')
    pending.resolve(null)
    await flushPromises()
  })
})

describe('ResetPasswordView 결과 (FR-USER-08.8)', () => {
  it('200 → auth.clear() 뒤 /login?reset=1로 replace (로그인한 채였어도 로그아웃 상태)', async () => {
    vi.mocked(confirmPasswordReset).mockResolvedValue(null)
    const auth = useAuthStore()
    auth.setLogin({ accessToken: 'a', member })
    const { replace } = await mountAt('/reset-password?token=T')
    await fill('pass1234', 'pass1234')

    await submit()

    expect(auth.accessToken).toBeNull()
    expect(auth.member).toBeNull()
    expect(replace).toHaveBeenLastCalledWith('/login?reset=1')
  })

  it('400 INVALID_RESET_TOKEN → 폼 대신 링크 오류 안내', async () => {
    vi.mocked(confirmPasswordReset).mockRejectedValue(apiError('INVALID_RESET_TOKEN', 400))
    await mountAt('/reset-password?token=T')
    await fill('pass1234', 'pass1234')

    await submit()

    expect(wrapper.find('form').exists()).toBe(false)
    expect(invalidBox().text()).toContain(LINK_INVALID)
  })

  it('400 INVALID_INPUT → 서버 message를 새 비밀번호 칸 아래에(규칙 안내 대신), 입력은 남고 칸에 입력하면 규칙 안내로', async () => {
    vi.mocked(confirmPasswordReset).mockRejectedValue(
      apiError('INVALID_INPUT', 400, '이전과 다른 비밀번호를 입력해 주십시오'),
    )
    await mountAt('/reset-password?token=T')
    await fill('pass1234', 'pass1234')

    await submit()

    expect(pwHelp().text()).toBe('이전과 다른 비밀번호를 입력해 주십시오')
    expect(pwHelp().classes()).toContain('text-error')
    expect(pw().element.value).toBe('pass1234')

    await pw().setValue('pass12345')
    expect(pwHelp().text()).toBe(RULE)
    expect(pwHelp().classes()).not.toContain('text-error')
  })

  it('400 INVALID_INPUT 뒤 같은 화면에서 다른 비밀번호로 다시 보내면 같은 토큰으로 간다', async () => {
    vi.mocked(confirmPasswordReset)
      .mockRejectedValueOnce(apiError('INVALID_INPUT', 400, 'X'))
      .mockResolvedValueOnce(null)
    await mountAt('/reset-password?token=T')
    await fill('pass1234', 'pass1234')
    await submit()

    await fill('next1234', 'next1234')
    await submit()

    expect(confirmPasswordReset).toHaveBeenLastCalledWith({ token: 'T', newPassword: 'next1234' })
  })

  it('400 INVALID_INPUT인데 message가 비면 「잠시 후 다시 시도해 주십시오」를 칸 아래에', async () => {
    vi.mocked(confirmPasswordReset).mockRejectedValue(apiError('INVALID_INPUT', 400, ''))
    await mountAt('/reset-password?token=T')
    await fill('pass1234', 'pass1234')

    await submit()

    expect(pwHelp().text()).toBe('잠시 후 다시 시도해 주십시오')
  })

  it.each([
    ['500', apiError('INTERNAL_ERROR', 500)],
    ['네트워크', apiError('NETWORK_ERROR', undefined)],
    ['401', apiError('UNAUTHORIZED', 401)],
  ])('%s → 폼 오류 줄 「잠시 후 다시 시도해 주십시오」, 입력은 남는다', async (_, error) => {
    vi.mocked(confirmPasswordReset).mockRejectedValue(error)
    await mountAt('/reset-password?token=T')
    await fill('pass1234', 'pass1234')

    await submit()

    expect(wrapper.find('[role="alert"]').text()).toBe('잠시 후 다시 시도해 주십시오')
    expect(pw().element.value).toBe('pass1234')
    expect(confirm().element.value).toBe('pass1234')
  })
})

describe('ResetPasswordView 비밀번호 조건 바로 알림 (FR-MYPAGE-01.29)', () => {
  it('빈 칸으로 나오면 표시가 없고, 안 맞는 채 나오면 오류, 고치는 중 안 맞으면 유지, 맞으면 사라진다', async () => {
    await mountAt('/reset-password?token=T')
    const isError = () =>
      pw().attributes('aria-invalid') === 'true' && pwHelp().classes().includes('text-error')

    await pw().trigger('blur')
    expect(isError()).toBe(false)

    await pw().setValue('abc')
    expect(isError()).toBe(false)
    await pw().trigger('blur')
    expect(isError()).toBe(true)

    await pw().setValue('abc1')
    expect(isError()).toBe(true)
    await pw().setValue('abcd1234')
    expect(isError()).toBe(false)
  })
})
