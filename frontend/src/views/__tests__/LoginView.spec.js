// FR-USER-02.11 (디자인 시안 v2): 계정 화면 문구를 하십시오체로 바꿔(…요 → …습니다, …세요 → …십시오) 기대 글자를 고침. 확인하는 동작은 그대로다.
import { flushPromises, mount } from '@vue/test-utils'
import { afterEach, beforeEach, describe, it, expect, vi } from 'vitest'
import { createMemoryHistory, createRouter } from 'vue-router'

import ApiError from '@/api/ApiError'
import { login } from '@/api/auth'
import { useAuthStore } from '@/stores/auth'
import LoginView from '@/views/LoginView.vue'

vi.mock('@/api/auth')

const member = {
  id: 1,
  name: '홍길동',
  email: 'a@b.com',
  role: 'OWNER',
  companyId: 10,
  companyName: '테스트(주)',
}
const loginResult = { accessToken: 'tok', member }

const apiError = (code, status) => new ApiError({ code, message: '서버 메시지', status })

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

async function mountAt(path = '/login') {
  const page = { render: () => null }
  const router = createRouter({
    history: createMemoryHistory(),
    routes: [
      { path: '/login', component: LoginView },
      { path: '/signup', component: page },
      { path: '/recommended', component: page },
      { path: '/bids/:bidNo', component: page },
      { path: '/:pathMatch(.*)*', component: page },
    ],
  })
  await router.push(path)
  await router.isReady()
  const replace = vi.spyOn(router, 'replace')
  wrapper = mount(LoginView, { attachTo: document.body, global: { plugins: [router] } })
  return { router, replace }
}

// 라벨 글자로 입력 칸을 찾는다
function field(label) {
  const labelEl = wrapper.findAll('label').find((l) => l.text() === label)
  return wrapper.find(`#${labelEl.attributes('for')}`)
}
const emailInput = () => field('이메일')
const passwordInput = () => field('비밀번호')
const submitButton = () => wrapper.find('button[type="submit"]')
const alerts = () => wrapper.findAll('[role="alert"]')
// 가입 링크 (08.7에서 비밀번호 찾기 링크가 앞에 더해져 첫 a가 아니다)
// FR-USER-02.11 (디자인 시안 v2): 가입 링크 글자가 「회원가입」에서 「회사 등록하고 가입하기」로, 앞 문구가 「회사 대표이십니까?」로 바뀜. 이동 확인은 그대로다
// FR-USER-02.15 (#1586): 가입은 세 갈래라 다시 「아직 회원이 아니신가요?」 + 「회원가입」 링크 하나로 바뀜
const signupLink = () => wrapper.findAll('a').find((a) => a.text() === '회원가입')

async function fill(email, password) {
  await emailInput().setValue(email)
  await passwordInput().setValue(password)
}
async function submit() {
  await wrapper.find('form').trigger('submit')
  await flushPromises()
}

beforeEach(() => {
  vi.mocked(login).mockReset()
})
afterEach(() => {
  wrapper?.unmount()
  wrapper = undefined
})

describe('LoginView 화면 (FR-USER-02.9)', () => {
  it('[1] 제목·안내·라벨·자리표시자·버튼·가입 링크가 와이어프레임대로 있다', async () => {
    await mountAt()

    expect(wrapper.find('h1').text()).toBe('로그인')
    expect(wrapper.text()).toContain('로그인하면 보던 화면으로 돌아갑니다')
    expect(emailInput().attributes('placeholder')).toBe('name@company.com')
    expect(passwordInput().attributes('placeholder')).toBe('비밀번호')
    expect(passwordInput().attributes('type')).toBe('password')
    expect(submitButton().text()).toBe('로그인')
    expect(wrapper.text()).toContain('아직 회원이 아니신가요?')
    expect(signupLink().text()).toBe('회원가입')
  })

  it('[1] (FR-USER-02.15) 가입 줄에는 「회원가입」 링크 하나뿐이고 대표 문구는 없다', async () => {
    await mountAt()

    const line = signupLink().element.closest('p')
    expect(line.textContent.replace(/\s+/g, ' ').trim()).toBe('아직 회원이 아니신가요? 회원가입')
    expect(line.querySelectorAll('a')).toHaveLength(1)
    expect(wrapper.text()).not.toContain('회사 대표이십니까?')
    expect(wrapper.text()).not.toContain('회사 등록하고 가입하기')
  })

  it('[1] 열자마자 오류·다시 로그인 안내는 보이지 않는다', async () => {
    await mountAt()

    expect(alerts()).toHaveLength(0)
    expect(wrapper.text()).not.toContain('다시 로그인해 주십시오')
    expect(login).not.toHaveBeenCalled()
  })
})

describe('LoginView 사전 검사 (정한 것·체크리스트 3)', () => {
  it('[3] 이메일 빈 값 → 「이메일을 입력해 주십시오」, 요청 없음, 이메일 칸 포커스', async () => {
    await mountAt()
    await passwordInput().setValue('pw')
    await submit()

    expect(wrapper.text()).toContain('이메일을 입력해 주십시오')
    expect(login).not.toHaveBeenCalled()
    expect(document.activeElement).toBe(emailInput().element)
  })

  it('[3] 오류가 난 칸만 aria-invalid="true"이고 칸 아래 문구와 aria-describedby로 이어진다', async () => {
    await mountAt()
    expect(emailInput().attributes('aria-describedby') ?? '').not.toContain('login-email-error')

    await passwordInput().setValue('pw')
    await submit()

    expect(emailInput().attributes('aria-invalid')).toBe('true')
    const describedBy = emailInput().attributes('aria-describedby')
    expect(wrapper.find(`#${describedBy}`).text()).toBe('이메일을 입력해 주십시오')
    expect(passwordInput().attributes('aria-invalid')).not.toBe('true')
    expect(passwordInput().attributes('aria-describedby') ?? '').not.toContain(
      'login-password-error',
    )
  })

  it('[3] 공백만 있는 이메일도 빈 값으로 본다', async () => {
    await mountAt()
    await fill('   ', 'pw')
    await submit()

    expect(wrapper.text()).toContain('이메일을 입력해 주십시오')
    expect(login).not.toHaveBeenCalled()
  })

  it.each([['abc'], ['a@'], ['@b'], ['a b@c.com'], ['a@b@c']])(
    '[3] 이메일 %j → 「이메일 형식이 올바르지 않습니다」, 요청 없음',
    async (value) => {
      await mountAt()
      await fill(value, 'pw')
      await submit()

      expect(wrapper.text()).toContain('이메일 형식이 올바르지 않습니다')
      expect(login).not.toHaveBeenCalled()
      expect(document.activeElement).toBe(emailInput().element)
    },
  )

  it('[3] 비밀번호 빈 값 → 「비밀번호를 입력해 주십시오」, 비밀번호 칸 포커스', async () => {
    await mountAt()
    await emailInput().setValue('a@b.com')
    await submit()

    expect(wrapper.text()).toContain('비밀번호를 입력해 주십시오')
    expect(login).not.toHaveBeenCalled()
    expect(document.activeElement).toBe(passwordInput().element)
  })

  it('[3] 둘 다 틀리면 둘 다 보이고 이메일 칸에 포커스', async () => {
    await mountAt()
    await submit()

    expect(wrapper.text()).toContain('이메일을 입력해 주십시오')
    expect(wrapper.text()).toContain('비밀번호를 입력해 주십시오')
    expect(document.activeElement).toBe(emailInput().element)
  })

  it('[3] 칸 값을 고치면 그 칸 오류만 사라진다', async () => {
    await mountAt()
    await submit()

    await emailInput().setValue('a')
    expect(wrapper.text()).not.toContain('이메일을 입력해 주십시오')
    expect(wrapper.text()).toContain('비밀번호를 입력해 주십시오')

    await passwordInput().setValue('p')
    expect(wrapper.text()).not.toContain('비밀번호를 입력해 주십시오')
  })

  it('[3] 공백만 있는 비밀번호는 빈 값이 아니라 그대로 보낸다', async () => {
    await mountAt()
    vi.mocked(login).mockResolvedValue(loginResult)
    await fill('a@b.com', '  ')
    await submit()

    expect(login).toHaveBeenCalledWith({ email: 'a@b.com', password: '  ' })
  })
})

describe('LoginView 요청·성공 (체크리스트 4·5)', () => {
  it('[4] 이메일은 앞뒤 공백을 빼고, 비밀번호는 그대로 보낸다', async () => {
    await mountAt()
    vi.mocked(login).mockResolvedValue(loginResult)
    await fill(' A@B.com ', ' pw ')
    await submit()

    expect(login).toHaveBeenCalledTimes(1)
    expect(login).toHaveBeenCalledWith({ email: 'A@B.com', password: ' pw ' })
  })

  it('[5] 성공하면 setLogin을 한 번 부르고 스토어에 로그인 상태가 든다', async () => {
    await mountAt()
    const auth = useAuthStore()
    const setLogin = vi.spyOn(auth, 'setLogin')
    vi.mocked(login).mockResolvedValue(loginResult)
    await fill('a@b.com', 'pw')
    await submit()

    expect(setLogin).toHaveBeenCalledTimes(1)
    expect(setLogin).toHaveBeenCalledWith(loginResult)
    expect(auth.isLoggedIn).toBe(true)
    expect(auth.member).toEqual(member)
  })

  it.each([
    ['/bids/R1?tab=2', '/bids/R1?tab=2'],
    ['//evil.com', '/'],
    ['https://evil.com', '/'],
    ['bids', '/'],
    [undefined, '/'],
  ])('[5] redirect=%j 이면 router.replace(%j)로 간다', async (redirect, expected) => {
    const path =
      redirect === undefined ? '/login' : `/login?redirect=${encodeURIComponent(redirect)}`
    const { replace } = await mountAt(path)
    vi.mocked(login).mockResolvedValue(loginResult)
    await fill('a@b.com', 'pw')
    await submit()

    expect(replace).toHaveBeenCalledTimes(1)
    expect(replace).toHaveBeenCalledWith(expected)
  })

  it('[5] redirect가 배열 쿼리(redirect 두 번)면 로그인 메인 /로 간다 (D-93)', async () => {
    const { replace } = await mountAt('/login?redirect=/bids/R1&redirect=/bids/R2')
    vi.mocked(login).mockResolvedValue(loginResult)
    await fill('a@b.com', 'pw')
    await submit()

    expect(replace).toHaveBeenCalledWith('/')
  })
})

describe('LoginView 실패 (체크리스트 6~8)', () => {
  it('[6] 401이면 버튼 위 문구(role=alert), 이메일 유지·비밀번호 비움, 이동·setLogin 없음, redirect 유지', async () => {
    const { router, replace } = await mountAt('/login?redirect=%2Fbids%2FR1')
    const setLogin = vi.spyOn(useAuthStore(), 'setLogin')
    vi.mocked(login).mockRejectedValue(apiError('INVALID_CREDENTIALS', 401))
    await fill('a@b.com', 'wrong')
    await submit()

    expect(alerts()).toHaveLength(1)
    expect(alerts()[0].text()).toBe('이메일 또는 비밀번호가 맞지 않습니다')
    expect(emailInput().element.value).toBe('a@b.com')
    expect(passwordInput().element.value).toBe('')
    expect(replace).not.toHaveBeenCalled()
    expect(setLogin).not.toHaveBeenCalled()
    expect(router.currentRoute.value.fullPath).toBe('/login?redirect=%2Fbids%2FR1')
    // 오류 문구는 로그인 버튼보다 앞(위)에 있다
    const html = wrapper.html()
    expect(html.indexOf('이메일 또는 비밀번호가 맞지 않습니다')).toBeLessThan(
      html.indexOf('type="submit"'),
    )
  })

  it('[7] 서버 400이면 이메일 칸 아래 「이메일 형식이 올바르지 않습니다」, 이메일 포커스, 입력 그대로', async () => {
    await mountAt()
    vi.mocked(login).mockRejectedValue(apiError('INVALID_INPUT', 400))
    await fill('a@b.com', 'pw')
    await submit()

    expect(wrapper.find('#login-email-error').text()).toBe('이메일 형식이 올바르지 않습니다')
    expect(alerts()).toHaveLength(0)
    expect(document.activeElement).toBe(emailInput().element)
    expect(emailInput().element.value).toBe('a@b.com')
    expect(passwordInput().element.value).toBe('pw')
  })

  it.each([
    ['서버 500', apiError('INTERNAL_ERROR', 500)],
    ['네트워크', apiError('NETWORK_ERROR', undefined)],
    ['403', apiError('FORBIDDEN', 403)],
    ['UNKNOWN_ERROR', apiError('UNKNOWN_ERROR', 502)],
    ['ApiError가 아닌 오류', new Error('이상한 오류')],
  ])(
    '[8] %s이면 「잠시 후 다시 시도해 주십시오」(role=alert), 입력 그대로',
    async (_name, error) => {
      await mountAt()
      vi.mocked(login).mockRejectedValue(error)
      await fill('a@b.com', 'pw')
      await submit()

      expect(alerts()).toHaveLength(1)
      expect(alerts()[0].text()).toBe('잠시 후 다시 시도해 주십시오')
      expect(emailInput().element.value).toBe('a@b.com')
      expect(passwordInput().element.value).toBe('pw')
    },
  )
})

describe('LoginView 요청 중 (체크리스트 9)', () => {
  it('[9] 응답 전에는 버튼이 비활성+로딩이고, 두 번 클릭·submit해도 login은 1번이다', async () => {
    await mountAt()
    const pending = deferred()
    vi.mocked(login).mockReturnValue(pending.promise)
    await fill('a@b.com', 'pw')

    await submitButton().trigger('click')
    await wrapper.find('form').trigger('submit')
    await submitButton().trigger('click')
    await wrapper.find('form').trigger('submit')
    await flushPromises()

    expect(login).toHaveBeenCalledTimes(1)
    expect(submitButton().attributes('disabled')).toBeDefined()
    expect(wrapper.find('.v-btn--loading').exists()).toBe(true)

    pending.resolve(loginResult)
    await flushPromises()
  })

  it('[9] 실패하면 버튼이 다시 켜지고, 다시 누르면 이전 오류를 지우고 다시 요청한다', async () => {
    await mountAt()
    const first = deferred()
    const second = deferred()
    vi.mocked(login).mockReturnValueOnce(first.promise).mockReturnValueOnce(second.promise)
    await fill('a@b.com', 'pw')
    await submit()
    first.reject(apiError('INTERNAL_ERROR', 500))
    await flushPromises()

    expect(alerts()).toHaveLength(1)
    expect(submitButton().attributes('disabled')).toBeUndefined()

    await submit()

    // 두 번째 응답 전: 이전 오류는 이미 지워졌고, 요청은 2번째
    expect(login).toHaveBeenCalledTimes(2)
    expect(alerts()).toHaveLength(0)

    second.reject(apiError('NETWORK_ERROR', undefined))
    await flushPromises()
  })

  it('[9] 다시 누르면 이전 서버 400 안내(이메일 칸 아래)도 먼저 지운다', async () => {
    await mountAt()
    const second = deferred()
    vi.mocked(login)
      .mockRejectedValueOnce(apiError('INVALID_INPUT', 400))
      .mockReturnValueOnce(second.promise)
    await fill('a@b.com', 'pw')
    await submit()
    expect(wrapper.find('#login-email-error').exists()).toBe(true)

    await submit()

    expect(wrapper.find('#login-email-error').exists()).toBe(false)

    second.resolve(loginResult)
    await flushPromises()
  })
})

describe('LoginView 다시 로그인 안내 (체크리스트 10)', () => {
  it('[10] sessionExpired가 true로 열리면 안내가 보이고 스토어 값은 false로 돌아간다', async () => {
    useAuthStore().sessionExpired = true
    await mountAt()

    expect(wrapper.text()).toContain('다시 로그인해 주십시오')
    expect(useAuthStore().sessionExpired).toBe(false)
  })

  it('[10] sessionExpired가 false면 안내가 보이지 않는다', async () => {
    useAuthStore().sessionExpired = false
    await mountAt()

    expect(wrapper.text()).not.toContain('다시 로그인해 주십시오')
  })

  it('[10] 스토어를 되돌려도 안내는 그 화면에 그대로 남는다 (지역 상태)', async () => {
    useAuthStore().sessionExpired = true
    await mountAt()
    await flushPromises()

    expect(wrapper.text()).toContain('다시 로그인해 주십시오')
  })
})

describe('LoginView 회원가입 링크 (체크리스트 11)', () => {
  it('[11] redirect가 있으면 같은 값을 붙여 /signup으로 간다', async () => {
    const { router } = await mountAt('/login?redirect=%2Fbids%2FR1%3Ftab%3D2')

    const href = signupLink().attributes('href')
    expect(href).toBe(
      router.resolve({ path: '/signup', query: { redirect: '/bids/R1?tab=2' } }).href,
    )
    expect(router.resolve(href).query.redirect).toBe('/bids/R1?tab=2')
  })

  it('[11] redirect가 없으면 /signup 그대로다', async () => {
    await mountAt()

    expect(signupLink().attributes('href')).toBe('/signup')
  })
})

describe('LoginView 배치 (체크리스트 12)', () => {
  it('[12] 카드는 최대 폭만 정하고 고정 width·min-width를 쓰지 않는다', async () => {
    await mountAt()

    const style = wrapper.find('.v-card').attributes('style') ?? ''
    expect(style).toContain('max-width')
    expect(style).not.toMatch(/(^|[;\s])(min-)?width\s*:/)
  })
})

describe('LoginView 비밀번호 찾기 링크 (FR-USER-08.7)', () => {
  it('비밀번호 칸 아래 오른쪽에 「비밀번호를 잊으셨습니까?」 → /forgot-password, redirect는 넘기지 않는다', async () => {
    await mountAt('/login?redirect=/plans')

    const link = wrapper.find('[data-testid="login-forgot"]')
    expect(link.text()).toBe('비밀번호를 잊으셨습니까?')
    expect(link.attributes('href')).toBe('/forgot-password')
    expect(link.element.parentElement.classList).toContain('text-right')
    // 비밀번호 칸과 같은 칸 묶음 안, 칸 뒤에 있다
    const passwordBlock = passwordInput().element.closest('.mb-3')
    expect(passwordBlock.contains(link.element)).toBe(true)
  })
})

describe('LoginView 비밀번호 바꾼 뒤 안내 (FR-USER-08.8)', () => {
  const NOTICE = '비밀번호를 바꿨습니다. 새 비밀번호로 로그인해 주십시오'
  const notice = () => wrapper.find('[data-testid="login-reset-done"]')

  it('reset=1 → 제목 위에 안내(role=status, 오류 색 아님), 주소에서 reset만 지운다', async () => {
    const { router } = await mountAt('/login?reset=1&redirect=/plans')
    await flushPromises()

    expect(notice().text()).toBe(NOTICE)
    expect(notice().attributes('role')).toBe('status')
    expect(notice().classes()).not.toContain('text-error')
    const h1 = wrapper.find('h1').element
    expect(
      notice().element.compareDocumentPosition(h1) & Node.DOCUMENT_POSITION_FOLLOWING,
    ).toBeTruthy()
    expect(router.currentRoute.value.fullPath).toBe('/login?redirect=/plans')
  })

  it.each(['/login?reset=true', '/login?reset=0', '/login?reset=1&reset=1', '/login'])(
    '%s → 안내 없음, 주소 그대로',
    async (path) => {
      const { router, replace } = await mountAt(path)
      await flushPromises()

      expect(notice().exists()).toBe(false)
      expect(replace).not.toHaveBeenCalled()
      expect(router.currentRoute.value.fullPath).toBe(path)
    },
  )

  it('주소에서 지운 뒤에도 안내가 남고, 로그인 실패 · 입력으로 지우지 않는다', async () => {
    vi.mocked(login).mockRejectedValue(apiError('INVALID_CREDENTIALS', 401))
    await mountAt('/login?reset=1')
    await flushPromises()

    await fill('a@b.com', 'wrongpass1')
    await submit()
    await emailInput().setValue('c@d.com')

    expect(notice().text()).toBe(NOTICE)
  })

  it('reset=1 로그인 성공이면 redirect가 먼저다', async () => {
    vi.mocked(login).mockResolvedValue(loginResult)
    const { replace } = await mountAt('/login?reset=1&redirect=/plans')
    await flushPromises()

    await fill('a@b.com', 'pass1234')
    await submit()

    expect(replace).toHaveBeenLastCalledWith('/plans')
  })
})
