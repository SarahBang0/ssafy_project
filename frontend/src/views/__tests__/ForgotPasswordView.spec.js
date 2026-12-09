// FR-USER-02.11 (디자인 시안 v2): 계정 화면 문구를 하십시오체로 바꿔(…요 → …습니다, …세요 → …십시오) 기대 글자를 고침. 확인하는 동작은 그대로다.
import { flushPromises, mount } from '@vue/test-utils'
import { afterEach, beforeEach, describe, it, expect, vi } from 'vitest'
import { createMemoryHistory, createRouter } from 'vue-router'

import ApiError from '@/api/ApiError'
import { requestPasswordReset } from '@/api/auth'
import ForgotPasswordView from '@/views/ForgotPasswordView.vue'

vi.mock('@/api/auth')

const apiError = (code, status, message = '서버 메시지') => new ApiError({ code, message, status })

function deferred() {
  let resolve
  let reject
  const promise = new Promise((res, rej) => {
    resolve = res
    reject = rej
  })
  return { promise, resolve, reject }
}

let wrapper

async function mountView() {
  const page = { render: () => null }
  const router = createRouter({
    history: createMemoryHistory(),
    routes: [
      { path: '/forgot-password', component: ForgotPasswordView },
      { path: '/login', component: page },
    ],
  })
  await router.push('/forgot-password')
  await router.isReady()
  wrapper = mount(ForgotPasswordView, { attachTo: document.body, global: { plugins: [router] } })
  return router
}

const emailInput = () => wrapper.find('#forgot-email')
const emailError = () => wrapper.find('#forgot-email-error')
const formAlert = () => wrapper.find('[role="alert"]')
const submitButton = () => wrapper.find('button[type="submit"]')
async function submit() {
  await wrapper.find('form').trigger('submit')
  await flushPromises()
}

beforeEach(() => {
  vi.mocked(requestPasswordReset).mockReset()
})
afterEach(() => {
  wrapper?.unmount()
  wrapper = undefined
})

describe('ForgotPasswordView (FR-USER-08.7)', () => {
  it('제목 · 안내 · 이메일 칸 하나 · 「재설정 링크 받기」 버튼 · 「로그인으로」 링크가 있다', async () => {
    await mountView()

    expect(wrapper.find('h1').text()).toBe('비밀번호 찾기')
    expect(wrapper.text()).toContain('가입한 이메일로 비밀번호를 다시 정하는 링크를 보내 드립니다')
    expect(wrapper.findAll('input')).toHaveLength(1)
    expect(wrapper.find('label[for="forgot-email"]').text()).toBe('이메일')
    expect(submitButton().text()).toBe('재설정 링크 받기')
    const back = wrapper.findAll('a').find((a) => a.text() === '로그인으로')
    expect(back.attributes('href')).toBe('/login')
  })

  it.each([
    ['', '이메일을 입력해 주십시오'],
    ['   ', '이메일을 입력해 주십시오'],
    ['abc', '이메일 형식이 올바르지 않습니다'],
    ['a@b@c', '이메일 형식이 올바르지 않습니다'],
  ])('이메일 %j → 칸 아래 「%s」, 요청 없음, 칸에 포커스', async (value, message) => {
    await mountView()
    await emailInput().setValue(value)

    await submit()

    expect(emailError().text()).toBe(message)
    expect(emailInput().attributes('aria-invalid')).toBe('true')
    expect(document.activeElement).toBe(emailInput().element)
    expect(requestPasswordReset).not.toHaveBeenCalled()
  })

  it('칸에 다시 입력하면 칸 아래 문구가 사라진다', async () => {
    await mountView()
    await submit()
    expect(emailError().exists()).toBe(true)

    await emailInput().setValue('a')

    expect(emailError().exists()).toBe(false)
  })

  it('앞뒤 공백만 빼고 보낸다 (" A@B.com " → "A@B.com")', async () => {
    vi.mocked(requestPasswordReset).mockResolvedValue(null)
    await mountView()
    await emailInput().setValue(' A@B.com ')

    await submit()

    expect(requestPasswordReset).toHaveBeenCalledTimes(1)
    expect(requestPasswordReset).toHaveBeenCalledWith('A@B.com')
  })

  it('보내는 동안 버튼이 로딩·막힘이고, 여러 번 보내도 요청은 한 번이다', async () => {
    const pending = deferred()
    vi.mocked(requestPasswordReset).mockReturnValue(pending.promise)
    await mountView()
    await emailInput().setValue('a@b.com')

    await wrapper.find('form').trigger('submit')
    await wrapper.find('form').trigger('submit')
    await flushPromises()

    expect(requestPasswordReset).toHaveBeenCalledTimes(1)
    expect(submitButton().attributes('disabled')).toBeDefined()
    expect(submitButton().classes()).toContain('v-btn--loading')
    pending.resolve(null)
    await flushPromises()
  })

  it('200 → 완료 상태: 안내(role=status) · 보낸 이메일 · 30분 · 「로그인으로」, 칸 · 버튼은 사라진다', async () => {
    vi.mocked(requestPasswordReset).mockResolvedValue(null)
    await mountView()
    await emailInput().setValue('  a@b.com ')

    await submit()

    const sent = wrapper.find('[data-testid="forgot-sent"]')
    expect(sent.find('[role="status"]').text()).toBe(
      '메일을 보냈습니다. 받은 메일의 안내를 확인해 주십시오',
    )
    expect(wrapper.find('[data-testid="forgot-sent-email"]').text()).toBe('a@b.com')
    expect(sent.text()).toContain('재설정 링크는 30분 동안 쓸 수 있습니다')
    expect(sent.find('a').attributes('href')).toBe('/login')
    expect(wrapper.find('input').exists()).toBe(false)
    expect(wrapper.find('button').exists()).toBe(false)
  })

  it('404 EMAIL_NOT_REGISTERED → 칸 아래 「가입되지 않은 이메일입니다」 (code로 가른다), 입력은 남는다', async () => {
    vi.mocked(requestPasswordReset).mockRejectedValue(
      apiError('EMAIL_NOT_REGISTERED', 404, '다른 서버 문구'),
    )
    await mountView()
    await emailInput().setValue('x@y.com')

    await submit()

    expect(emailError().text()).toBe('가입되지 않은 이메일입니다')
    expect(formAlert().exists()).toBe(false)
    expect(emailInput().element.value).toBe('x@y.com')
  })

  it.each([
    ['TOO_MANY_REQUESTS', 429, '잠시 후 다시 요청해 주세요'],
    ['MAIL_SEND_FAILED', 503, '메일을 보내지 못했어요. 잠시 후 다시 시도해 주십시오'],
    ['INVALID_INPUT', 400, '이메일 형식이 올바르지 않아요'],
  ])('%s(%i) → 서버 message를 폼 오류 줄(role=alert)에 그대로', async (code, status, message) => {
    vi.mocked(requestPasswordReset).mockRejectedValue(apiError(code, status, message))
    await mountView()
    await emailInput().setValue('a@b.com')

    await submit()

    expect(formAlert().text()).toBe(message)
    expect(emailInput().element.value).toBe('a@b.com')
  })

  it.each([
    ['500', apiError('INTERNAL_ERROR', 500)],
    ['네트워크', apiError('NETWORK_ERROR', undefined)],
    ['message가 빈 503', apiError('MAIL_SEND_FAILED', 503, '')],
    ['UNKNOWN_ERROR 429 (프록시)', apiError('UNKNOWN_ERROR', 429, '알 수 없는 오류가 발생했어요.')],
  ])('%s → 폼 오류 줄에 「잠시 후 다시 시도해 주십시오」', async (_, error) => {
    vi.mocked(requestPasswordReset).mockRejectedValue(error)
    await mountView()
    await emailInput().setValue('a@b.com')

    await submit()

    expect(formAlert().text()).toBe('잠시 후 다시 시도해 주십시오')
  })

  it('실패 뒤 다시 보낼 수 있고, 다시 보내기 시작하면 이전 폼 오류를 지운다', async () => {
    const pending = deferred()
    vi.mocked(requestPasswordReset)
      .mockRejectedValueOnce(apiError('INTERNAL_ERROR', 500))
      .mockReturnValueOnce(pending.promise)
    await mountView()
    await emailInput().setValue('a@b.com')
    await submit()
    expect(formAlert().exists()).toBe(true)

    await wrapper.find('form').trigger('submit')
    await flushPromises()

    expect(formAlert().exists()).toBe(false)
    expect(requestPasswordReset).toHaveBeenCalledTimes(2)
    pending.resolve(null)
    await flushPromises()
    expect(wrapper.find('[data-testid="forgot-sent"]').exists()).toBe(true)
  })
})
