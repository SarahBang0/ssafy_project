// FR-USER-02.11 (디자인 시안 v2): 계정 화면 문구를 하십시오체로 바꿔(…요 → …습니다, …세요 → …십시오) 기대 글자를 고침. 확인하는 동작은 그대로다.
import { mount } from '@vue/test-utils'
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest'
import { createMemoryHistory, createRouter } from 'vue-router'

import ApiError from '@/api/ApiError'
import * as authApi from '@/api/auth'
import { useAuthStore } from '@/stores/auth'
import {
  COMPANY_NAME_MESSAGE,
  NAME_MESSAGE as SERVER_NAME_MESSAGE,
  PASSWORD_CONFIRM_MESSAGE,
} from '@/utils/signupRules'
import SignupView from '@/views/SignupView.vue'

vi.mock('@/api/auth')

// FR-MYPAGE-01.17: 화면 글이 하십시오체로 바뀌어 기대 글자를 고침. 서버 400 원문(백엔드 MemberInputValidator)은
// 「~해요」 그대로라 아래 SERVER_* 로 따로 둔다 (서버 원문과 비교해 칸을 고르고, 칸에는 화면 글을 보인다)
const HINT = '비밀번호는 8~64자, 영문과 숫자를 포함해야 합니다'
const EMAIL_MESSAGE = '이메일 형식이 올바르지 않습니다'
const SERVER_EMAIL_MESSAGE = '이메일 형식이 올바르지 않아요'
const SERVER_PASSWORD_MESSAGE = '비밀번호는 8~64자, 영문과 숫자를 포함해야 해요'
const CONFIRM_MESSAGE = '비밀번호가 서로 달라요'
const NAME_MESSAGE = '이름은 1~50자로 입력해 주세요'

let wrapper

// 화면이 useRoute·router-link를 쓰므로 라우터를 넣는다
function mountView() {
  const router = createRouter({
    history: createMemoryHistory(),
    routes: [
      { path: '/', component: { render: () => null } },
      { path: '/login', component: { render: () => null } },
    ],
  })
  wrapper = mount(SignupView, { attachTo: document.body, global: { plugins: [router] } })
}

// 라벨 글자로 입력 칸을 찾는다
function field(label) {
  const labelEl = wrapper.findAll('label').find((l) => l.text() === label)
  return wrapper.find(`#${labelEl.attributes('for')}`)
}
const emailInput = () => field('이메일')
const passwordInput = () => field('비밀번호')
const confirmInput = () => field('비밀번호 확인')
const nameInput = () => field('이름')
const companyInput = () => field('회사명')
const submitButton = () => wrapper.find('button[type="submit"]')

async function fillAll(overrides = {}) {
  const v = {
    email: 'a@b.com',
    password: 'abc12345',
    confirm: 'abc12345',
    name: '홍길동',
    company: '가나다건설',
    ...overrides,
  }
  await emailInput().setValue(v.email)
  await passwordInput().setValue(v.password)
  await confirmInput().setValue(v.confirm)
  await nameInput().setValue(v.name)
  await companyInput().setValue(v.company)
}
async function submit() {
  await wrapper.find('form').trigger('submit')
}
// 01.8부터 가입 누름이 중복 확인 상태도 본다. 이메일 아닌 칸을 보는 테스트는 먼저 「사용 가능」으로 만든다
async function markEmailAvailable() {
  vi.mocked(authApi.checkEmail).mockResolvedValueOnce({ available: true })
  await wrapper
    .findAll('button')
    .find((b) => b.text() === '중복 확인')
    .trigger('click')
  await new Promise((resolve) => setTimeout(resolve))
}

afterEach(() => {
  wrapper?.unmount()
  wrapper = undefined
  vi.clearAllMocks()
})

describe('SignupView 칸·안내 (체크리스트 1)', () => {
  it('[1] 칸 5개가 화면 순서대로 라벨·자리표시자·가림 속성과 함께 있다', () => {
    mountView()

    expect(wrapper.findAll('label').map((l) => l.text())).toEqual([
      '이메일',
      '비밀번호',
      '비밀번호 확인',
      '이름',
      '회사명',
    ])
    expect(emailInput().attributes('placeholder')).toBe('name@company.com')
    expect(passwordInput().attributes('placeholder')).toBe('비밀번호')
    expect(passwordInput().attributes('type')).toBe('password')
    expect(confirmInput().attributes('placeholder')).toBe('비밀번호 다시 입력')
    expect(confirmInput().attributes('type')).toBe('password')
    expect(nameInput().attributes('placeholder')).toBe('예: 홍길동')
    expect(companyInput().attributes('placeholder')).toBe('예: ○○소프트')
  })

  it('[1] 비밀번호 칸 아래 안내가 늘 보이고 「가입하기」 submit 버튼이 있다', () => {
    mountView()

    expect(wrapper.text()).toContain(HINT)
    expect(submitButton().text()).toBe('가입하기')
  })
})

describe('SignupView 가입 누름 (체크리스트 3·7)', () => {
  it('[3] 이메일·이름이 틀리면 둘 다 보이고 포커스는 이메일 칸', async () => {
    mountView()
    await fillAll({ email: 'abc', name: '' })
    await submit()

    expect(wrapper.text()).toContain(EMAIL_MESSAGE)
    expect(wrapper.text()).toContain(NAME_MESSAGE)
    expect(document.activeElement).toBe(emailInput().element)
  })

  it.each([
    ['비밀번호', { password: 'abc', confirm: 'abc' }, () => passwordInput()],
    ['비밀번호 확인', { confirm: 'abc12346' }, () => confirmInput()],
    ['이름', { name: '   ' }, () => nameInput()],
    ['회사명', { company: '' }, () => companyInput()],
  ])('[3] %s만 틀리면 그 칸에 포커스한다', async (_label, overrides, input) => {
    mountView()
    await fillAll(overrides)
    await markEmailAvailable()
    await submit()

    expect(document.activeElement).toBe(input().element)
  })

  it('[3] 여러 칸이 틀리면 화면 순서의 첫 칸에 포커스한다 (비밀번호 확인 → 이름)', async () => {
    mountView()
    await fillAll({ confirm: 'x', name: '' })
    await markEmailAvailable()
    await submit()

    expect(document.activeElement).toBe(confirmInput().element)
    expect(wrapper.text()).toContain(CONFIRM_MESSAGE)
    expect(wrapper.text()).toContain(NAME_MESSAGE)
  })

  it('[3] 빈 폼에서 누르면 빈 칸 4개 오류가 모두 보인다 (확인 칸은 비밀번호와 같은 빈 값이라 통과)', async () => {
    mountView()
    await submit()

    expect(wrapper.text()).toContain(EMAIL_MESSAGE)
    expect(wrapper.text()).toContain(HINT)
    expect(wrapper.text()).toContain(NAME_MESSAGE)
    expect(wrapper.text()).toContain('회사명은 1~100자로 입력해 주세요')
    expect(wrapper.text()).not.toContain(CONFIRM_MESSAGE)
    expect(wrapper.findAll('.text-error')).toHaveLength(4)
  })

  it('[3] 다른 칸이 모두 맞으면 중복 확인 문구 하나뿐이다 (다른 오류·API 호출 없음)', async () => {
    mountView()
    await fillAll()
    await submit()

    expect(wrapper.findAll('.text-error')).toHaveLength(1)
    expect(wrapper.findAll('[role="alert"]')).toHaveLength(0)
    expect(vi.mocked(authApi.checkEmail)).not.toHaveBeenCalled()
    expect(vi.mocked(authApi.signup)).not.toHaveBeenCalled()
  })

  it('[7] 모든 칸이 맞아도 중복 확인을 안 했으면 중복 확인 문구가 나온다 (01.8)', async () => {
    mountView()
    await fillAll()
    await submit()

    expect(wrapper.text()).toContain('이메일 중복 확인을 해 주십시오')
  })
})

describe('SignupView 확인 칸·오류 지우기 (체크리스트 4)', () => {
  it('[4] 확인 칸을 떠나면(blur) 확인 칸을 검사한다: 빈 확인 칸 + 비밀번호 있음', async () => {
    mountView()
    await passwordInput().setValue('abc12345')
    await confirmInput().trigger('blur')

    expect(wrapper.text()).toContain(CONFIRM_MESSAGE)
  })

  it('[4] 확인 칸을 떠날 때 같으면 오류가 없다', async () => {
    mountView()
    await passwordInput().setValue('abc12345')
    await confirmInput().setValue('abc12345')
    await confirmInput().trigger('blur')

    expect(wrapper.text()).not.toContain(CONFIRM_MESSAGE)
  })

  it('[4] 칸 값을 고치면 그 칸 오류만 사라진다', async () => {
    mountView()
    await submit()

    await emailInput().setValue('a')
    expect(wrapper.text()).not.toContain(EMAIL_MESSAGE)
    expect(wrapper.text()).toContain(NAME_MESSAGE)

    await nameInput().setValue('홍')
    expect(wrapper.text()).not.toContain(NAME_MESSAGE)
  })

  it('[4] 비밀번호 칸을 고치면 확인 칸 오류도 사라진다', async () => {
    mountView()
    await fillAll({ confirm: 'abc12346' })
    await submit()
    expect(wrapper.text()).toContain(CONFIRM_MESSAGE)

    await passwordInput().setValue('abc12346')
    expect(wrapper.text()).not.toContain(CONFIRM_MESSAGE)
  })
})

describe('SignupView 안내 ↔ 오류 (체크리스트 5)', () => {
  it('[5] 비밀번호 오류가 나면 안내 자리에 오류 문구가 보이고 같은 문장은 하나뿐이다', async () => {
    mountView()
    await fillAll({ password: 'abc', confirm: 'abc' })
    await submit()

    const occurrences = wrapper.text().split(HINT).length - 1
    expect(occurrences).toBe(1)
    expect(wrapper.find('#signup-password-help').classes()).toContain('text-error')
  })

  it('[5] 오류가 지워지면 안내로 돌아간다', async () => {
    mountView()
    await fillAll({ password: 'abc', confirm: 'abc' })
    await submit()
    await passwordInput().setValue('abc12345')

    expect(wrapper.find('#signup-password-help').text()).toBe(HINT)
    expect(wrapper.find('#signup-password-help').classes()).not.toContain('text-error')
  })
})

describe('SignupView 접근성 (체크리스트 6)', () => {
  it('[6] 오류가 있는 칸은 aria-invalid="true"이고 문구 요소가 aria-describedby로 이어진다', async () => {
    mountView()
    await fillAll({ email: 'abc', password: 'abc', confirm: 'x', name: '', company: '' })
    await submit()

    const cases = [
      [emailInput(), EMAIL_MESSAGE],
      [passwordInput(), HINT],
      [confirmInput(), CONFIRM_MESSAGE],
      [nameInput(), NAME_MESSAGE],
      [companyInput(), '회사명은 1~100자로 입력해 주세요'],
    ]
    for (const [input, message] of cases) {
      expect(input.attributes('aria-invalid')).toBe('true')
      const target = wrapper.find(`#${input.attributes('aria-describedby')}`)
      expect(target.text()).toBe(message)
    }
  })

  it('[6] 오류가 없는 칸은 aria-invalid가 true가 아니고 없는 id를 가리키지 않는다', async () => {
    mountView()
    await fillAll({ email: 'abc' })
    await submit()

    for (const input of [confirmInput(), nameInput(), companyInput()]) {
      expect(input.attributes('aria-invalid')).not.toBe('true')
      expect(input.attributes('aria-describedby')).toBeUndefined()
    }
    // 비밀번호 칸은 안내를 늘 가리키고, 그 요소는 실제로 있다
    expect(passwordInput().attributes('aria-invalid')).not.toBe('true')
    expect(wrapper.find(`#${passwordInput().attributes('aria-describedby')}`).text()).toBe(HINT)
  })
})

// ---- FR-USER-01.7 이메일 중복 확인 ----
const AVAILABLE_MESSAGE = '사용할 수 있는 이메일입니다'
const TAKEN_MESSAGE = '이미 가입된 이메일입니다'
const TRY_LATER_MESSAGE = '잠시 후 다시 시도해 주십시오'

const checkButton = () => wrapper.findAll('button').find((b) => b.text() === '중복 확인')
const checkEmailMock = () => vi.mocked(authApi.checkEmail)
const flush = () => new Promise((resolve) => setTimeout(resolve))

// 직접 풀거나 거절할 수 있는 요청을 만든다
function deferred() {
  let resolve
  let reject
  const promise = new Promise((res, rej) => {
    resolve = res
    reject = rej
  })
  return { promise, resolve, reject }
}
function apiError(status, code = 'INVALID_INPUT') {
  return Object.assign(new Error('서버 메시지'), { name: 'ApiError', status, code })
}
async function clickCheck() {
  await checkButton().trigger('click')
}
async function mountWithEmail(email = 'a@b.com') {
  mountView()
  await emailInput().setValue(email)
}
// 응답까지 기다리게 둔 채 한 번 누른다
async function startPending(email = 'a@b.com') {
  const request = deferred()
  checkEmailMock().mockReturnValue(request.promise)
  await mountWithEmail(email)
  await clickCheck()
  return request
}
async function settle(request, how, value) {
  request[how](value)
  await flush()
}
const messageBox = () => wrapper.find('[aria-live="polite"]')

describe('SignupView 중복 확인 버튼 (체크리스트 7.1)', () => {
  it('[1] 이메일 칸 오른쪽에 테두리 「중복 확인」 button이 있다 (폼을 제출하지 않는다)', () => {
    mountView()

    const button = checkButton()
    expect(button.attributes('type')).toBe('button')
    expect(button.classes()).toContain('v-btn--variant-outlined')
    // FR-USER-02.11 (디자인 시안 v2): 버튼 모서리가 알약에서 4px로 바뀌어 rounded-pill 확인을 뺌
    expect(button.classes()).not.toContain('rounded-pill')
    // 칸과 같은 한 줄 묶음 안에 있고 칸 뒤에 온다
    const row = emailInput().element.closest('.d-flex')
    expect(row.contains(button.element)).toBe(true)
    expect(row.classList.contains('flex-wrap')).toBe(true)
  })

  it('[1] 누르면 01.6 사전 검사 오류(다른 칸)가 뜨지 않는다', async () => {
    await mountWithEmail('a@b.com')
    checkEmailMock().mockResolvedValue({ available: true })
    await clickCheck()
    await flush()

    expect(wrapper.text()).not.toContain('이름은 1~50자로 입력해 주세요')
    expect(wrapper.findAll('.text-error')).toHaveLength(0)
  })

  it('[1] 이메일 칸에서 Enter(submit)는 「가입하기」와 같다: 사전 검사가 돌고 중복 확인은 부르지 않는다', async () => {
    await mountWithEmail('a@b.com')
    await submit()

    expect(wrapper.text()).toContain(NAME_MESSAGE)
    expect(checkEmailMock()).not.toHaveBeenCalled()
  })
})

describe('SignupView 중복 확인 형식 틀림 (체크리스트 7.2)', () => {
  it.each([
    ['빈 값', ''],
    ['공백뿐', '   '],
    ['abc', 'abc'],
    ['a@', 'a@'],
  ])('[2] %s이면 요청 없이 이메일 형식 문구와 이메일 칸 포커스', async (_label, email) => {
    await mountWithEmail(email)
    await clickCheck()

    expect(checkEmailMock()).not.toHaveBeenCalled()
    expect(wrapper.text()).toContain(EMAIL_MESSAGE)
    expect(document.activeElement).toBe(emailInput().element)
  })
})

describe('SignupView 중복 확인 호출 (체크리스트 7.3)', () => {
  it('[3] 앞뒤 공백을 뺀 값으로 정확히 한 번 부른다 (대소문자 그대로)', async () => {
    checkEmailMock().mockResolvedValue({ available: true })
    await mountWithEmail('  A@B.com ')
    await clickCheck()

    expect(checkEmailMock()).toHaveBeenCalledTimes(1)
    expect(checkEmailMock()).toHaveBeenCalledWith('A@B.com')
  })

  it('[3] 응답 전에 두 번 눌러도 한 번만 부른다', async () => {
    const request = await startPending()
    await clickCheck()
    await clickCheck()

    expect(checkEmailMock()).toHaveBeenCalledTimes(1)
    await settle(request, 'resolve', { available: true })
  })
})

describe('SignupView 중복 확인 요청 중 (체크리스트 7.4)', () => {
  it('[4] 요청 중 「중복 확인」은 loading+disabled, 「가입하기」도 disabled다', async () => {
    const request = await startPending()

    expect(checkButton().attributes('disabled')).toBeDefined()
    expect(checkButton().classes()).toContain('v-btn--loading')
    expect(submitButton().attributes('disabled')).toBeDefined()
    await settle(request, 'resolve', { available: true })
  })

  it('[4] 요청 중 submit(Enter)은 사전 검사도 돌리지 않는다', async () => {
    const request = await startPending()
    await submit()

    expect(wrapper.text()).not.toContain(NAME_MESSAGE)
    expect(wrapper.findAll('.text-error')).toHaveLength(0)
    await settle(request, 'resolve', { available: true })
  })

  it.each([
    ['성공', 'resolve', { available: true }],
    ['실패', 'reject', apiError(500, 'INTERNAL_ERROR')],
  ])('[4] 응답(%s)이 오면 막힘이 풀린다', async (_label, how, value) => {
    const request = await startPending()
    await settle(request, how, value)

    expect(checkButton().attributes('disabled')).toBeUndefined()
    expect(checkButton().classes()).not.toContain('v-btn--loading')
    expect(submitButton().attributes('disabled')).toBeUndefined()
  })
})

describe('SignupView 중복 확인 결과 (체크리스트 7.5)', () => {
  it('[5] available: true → 「사용할 수 있는 이메일입니다」, text-success (오류 아님)', async () => {
    checkEmailMock().mockResolvedValue({ available: true })
    await mountWithEmail()
    await clickCheck()
    await flush()

    const message = wrapper.find('#signup-email-message')
    expect(message.text()).toBe(AVAILABLE_MESSAGE)
    expect(message.classes()).toContain('text-success')
    expect(message.classes()).not.toContain('text-error')
  })

  it('[5] available: false → 「이미 가입된 이메일입니다」, text-error (오류)', async () => {
    checkEmailMock().mockResolvedValue({ available: false })
    await mountWithEmail()
    await clickCheck()
    await flush()

    const message = wrapper.find('#signup-email-message')
    expect(message.text()).toBe(TAKEN_MESSAGE)
    expect(message.classes()).toContain('text-error')
  })
})

describe('SignupView 중복 확인 실패 (체크리스트 7.6)', () => {
  it('[6] 400이면 서버 message와 상관없이 「이메일 형식이 올바르지 않습니다」', async () => {
    checkEmailMock().mockRejectedValue(apiError(400))
    await mountWithEmail()
    await clickCheck()
    await flush()

    expect(wrapper.find('#signup-email-message').text()).toBe(EMAIL_MESSAGE)
  })

  it.each([
    ['500', apiError(500, 'INTERNAL_ERROR')],
    ['NETWORK_ERROR', Object.assign(apiError(undefined, 'NETWORK_ERROR'), { status: undefined })],
    ['409 (그 밖)', apiError(409, 'EMAIL_ALREADY_EXISTS')],
    ['UNKNOWN_ERROR', apiError(undefined, 'UNKNOWN_ERROR')],
  ])('[6] %s이면 「잠시 후 다시 시도해 주십시오」', async (_label, error) => {
    checkEmailMock().mockRejectedValue(error)
    await mountWithEmail()
    await clickCheck()
    await flush()

    expect(wrapper.find('#signup-email-message').text()).toBe(TRY_LATER_MESSAGE)
  })

  it('[6] 실패하면 중복 확인 상태가 「확인 안 함」이라, 앞서 본 결과가 남지 않고 칸을 고쳐도 되살아나지 않는다', async () => {
    checkEmailMock().mockResolvedValueOnce({ available: true })
    await mountWithEmail()
    await clickCheck()
    await flush()
    expect(wrapper.text()).toContain(AVAILABLE_MESSAGE)

    checkEmailMock().mockRejectedValueOnce(apiError(500, 'INTERNAL_ERROR'))
    await clickCheck()
    await flush()
    expect(wrapper.text()).toContain(TRY_LATER_MESSAGE)
    expect(wrapper.text()).not.toContain(AVAILABLE_MESSAGE)

    // 칸을 같은 값으로 다시 쳐도 오류만 지워지고 결과는 없다
    await emailInput().setValue('a@b.com ')
    expect(wrapper.find('#signup-email-message').exists()).toBe(false)
  })
})

describe('SignupView 중복 확인 후 이메일 고침 (체크리스트 7.7)', () => {
  it('[7] a@b.com 확인 뒤 a@c.com으로 고치면 결과 문구가 사라지고 「확인 안 함」이다', async () => {
    checkEmailMock().mockResolvedValue({ available: true })
    await mountWithEmail('a@b.com')
    await clickCheck()
    await flush()
    await emailInput().setValue('a@c.com')

    expect(wrapper.text()).not.toContain(AVAILABLE_MESSAGE)
    // 원래 값으로 되돌려도 결과는 되살아나지 않는다
    await emailInput().setValue('a@b.com')
    expect(wrapper.text()).not.toContain(AVAILABLE_MESSAGE)
  })

  it('[7] 사용 불가 결과도 이메일을 고치면 사라진다', async () => {
    checkEmailMock().mockResolvedValue({ available: false })
    await mountWithEmail('a@b.com')
    await clickCheck()
    await flush()
    await emailInput().setValue('a@c.com')

    expect(wrapper.text()).not.toContain(TAKEN_MESSAGE)
  })

  it('[7] 앞뒤 공백만 바뀌면 결과가 그대로다', async () => {
    checkEmailMock().mockResolvedValue({ available: true })
    await mountWithEmail('a@b.com')
    await clickCheck()
    await flush()
    await emailInput().setValue('a@b.com ')

    expect(wrapper.find('#signup-email-message').text()).toBe(AVAILABLE_MESSAGE)
  })

  it('[7] 칸 값을 고치면 이메일 오류(형식·다시 시도)는 지워진다', async () => {
    checkEmailMock().mockRejectedValue(apiError(500, 'INTERNAL_ERROR'))
    await mountWithEmail('a@b.com')
    await clickCheck()
    await flush()
    expect(wrapper.text()).toContain(TRY_LATER_MESSAGE)

    await emailInput().setValue('a@b.com ')
    expect(wrapper.text()).not.toContain(TRY_LATER_MESSAGE)
  })
})

describe('SignupView 늦은 응답 (체크리스트 7.8)', () => {
  it.each([
    ['성공', 'resolve', { available: true }],
    ['사용 불가', 'resolve', { available: false }],
    ['400', 'reject', apiError(400)],
    ['5xx', 'reject', apiError(500, 'INTERNAL_ERROR')],
  ])(
    '[8] %s 응답이 값을 고친 뒤 오면 문구·상태를 반영하지 않고 막힘만 푼다',
    async (_label, how, value) => {
      const request = await startPending('a@b.com')
      await emailInput().setValue('a@c.com')
      await settle(request, how, value)

      expect(wrapper.find('#signup-email-message').exists()).toBe(false)
      expect(checkButton().attributes('disabled')).toBeUndefined()
      expect(checkButton().classes()).not.toContain('v-btn--loading')
      expect(submitButton().attributes('disabled')).toBeUndefined()
      expect(emailInput().attributes('aria-invalid')).not.toBe('true')
    },
  )

  it('[8] 늦게 온 성공 응답은 이어서 쳐도 「사용 가능」이 되지 않는다 (a@c.com 확인 안 함)', async () => {
    const request = await startPending('a@b.com')
    await emailInput().setValue('a@c.com')
    await settle(request, 'resolve', { available: true })
    await emailInput().setValue('a@b.com')

    expect(wrapper.text()).not.toContain(AVAILABLE_MESSAGE)
  })

  it('[8] 고친 값이 trim 기준 같으면(공백만 추가) 응답을 반영한다', async () => {
    const request = await startPending('a@b.com')
    await emailInput().setValue(' a@b.com ')
    await settle(request, 'resolve', { available: true })

    expect(wrapper.find('#signup-email-message').text()).toBe(AVAILABLE_MESSAGE)
  })

  it('[8] 공백만 추가한 뒤 온 실패 응답도 반영한다', async () => {
    const request = await startPending('a@b.com')
    await emailInput().setValue('a@b.com ')
    await settle(request, 'reject', apiError(500, 'INTERNAL_ERROR'))

    expect(wrapper.find('#signup-email-message').text()).toBe(TRY_LATER_MESSAGE)
  })
})

describe('SignupView 이메일 칸 문구 하나 (체크리스트 7.9)', () => {
  it('[9] 이메일 칸 아래 문구는 늘 하나뿐이다 (사용 가능 → 가입 누름 사전 검사 → 형식 오류)', async () => {
    checkEmailMock().mockResolvedValue({ available: true })
    await mountWithEmail('a@b.com')
    await clickCheck()
    await flush()
    expect(messageBox().findAll('p')).toHaveLength(1)

    // 이메일은 맞지만 다른 칸이 틀린 가입 누름: 이메일 칸 문구는 그대로 하나
    await submit()
    expect(messageBox().findAll('p')).toHaveLength(1)
    expect(messageBox().text()).toBe(AVAILABLE_MESSAGE)
  })

  it('[9] 사용 가능 결과가 있는데 다시 확인이 실패하면 오류만 보인다', async () => {
    checkEmailMock().mockResolvedValueOnce({ available: true })
    await mountWithEmail('a@b.com')
    await clickCheck()
    await flush()
    checkEmailMock().mockRejectedValueOnce(apiError(500, 'INTERNAL_ERROR'))
    await clickCheck()
    await flush()

    expect(messageBox().findAll('p')).toHaveLength(1)
    expect(messageBox().text()).toBe(TRY_LATER_MESSAGE)
  })

  it('[9] 01.6의 가입 누름 사전 검사로 형식 오류가 나면 그 문구가 보인다', async () => {
    await mountWithEmail('abc')
    await submit()

    expect(messageBox().findAll('p')).toHaveLength(1)
    expect(messageBox().text()).toBe(EMAIL_MESSAGE)
  })
})

describe('SignupView 중복 확인 접근성 (체크리스트 7.10)', () => {
  it('[10] 문구가 없으면 aria-describedby가 없고 aria-live 컨테이너는 DOM에 있다', () => {
    mountView()

    expect(messageBox().exists()).toBe(true)
    expect(messageBox().text()).toBe('')
    expect(emailInput().attributes('aria-describedby')).toBeUndefined()
    expect(emailInput().attributes('aria-invalid')).not.toBe('true')
  })

  it.each([
    ['사용 가능', { available: true }, null, AVAILABLE_MESSAGE, false],
    ['사용 불가', { available: false }, null, TAKEN_MESSAGE, true],
    ['400 형식 오류', null, apiError(400), EMAIL_MESSAGE, true],
    ['다시 시도', null, apiError(500, 'INTERNAL_ERROR'), TRY_LATER_MESSAGE, false],
  ])(
    '[10] %s: describedby가 문구 요소(aria-live 안)를 가리키고 aria-invalid가 맞다',
    async (_l, ok, fail, text, invalid) => {
      if (ok) checkEmailMock().mockResolvedValue(ok)
      else checkEmailMock().mockRejectedValue(fail)
      await mountWithEmail()
      await clickCheck()
      await flush()

      const target = wrapper.find(`#${emailInput().attributes('aria-describedby')}`)
      expect(target.text()).toBe(text)
      expect(messageBox().element.contains(target.element)).toBe(true)
      expect(emailInput().attributes('aria-invalid')).toBe(String(invalid))
    },
  )

  it('[10] 형식 오류(중복 확인 누름)는 aria-invalid="true"다', async () => {
    await mountWithEmail('abc')
    await clickCheck()

    expect(emailInput().attributes('aria-invalid')).toBe('true')
    expect(wrapper.find(`#${emailInput().attributes('aria-describedby')}`).text()).toBe(
      EMAIL_MESSAGE,
    )
  })

  it('[10] 문구가 사라지면 없는 id를 가리키지 않는다', async () => {
    checkEmailMock().mockResolvedValue({ available: true })
    await mountWithEmail('a@b.com')
    await clickCheck()
    await flush()
    await emailInput().setValue('a@c.com')

    expect(emailInput().attributes('aria-describedby')).toBeUndefined()
    expect(messageBox().exists()).toBe(true)
  })
})

// ---- FR-USER-01.8 가입 제출 ----
const UNCHECKED_MESSAGE = '이메일 중복 확인을 해 주십시오'
const FORM_INVALID_MESSAGE = '입력한 내용을 다시 확인해 주십시오'
const member = {
  id: 1,
  name: '홍길동',
  email: 'a@b.com',
  role: 'OWNER',
  companyId: 10,
  companyName: '가나다건설',
}
const signupResult = { accessToken: 'tok', member }

const signupMock = () => vi.mocked(authApi.signup)
const alerts = () => wrapper.findAll('[role="alert"]')
const inputsAll = () => [emailInput(), passwordInput(), confirmInput(), nameInput(), companyInput()]
let replaceSpy

const serverError = (status, code, message = '서버 메시지') =>
  new ApiError({ code, message, status })

// 라우터는 만들어 넣고 replace는 목으로 바꿔 인자를 본다
function mountForSubmit() {
  const router = createRouter({
    history: createMemoryHistory(),
    routes: [
      { path: '/', component: { render: () => null } },
      { path: '/login', component: { render: () => null } },
    ],
  })
  replaceSpy = vi.spyOn(router, 'replace').mockResolvedValue(undefined)
  wrapper = mount(SignupView, { attachTo: document.body, global: { plugins: [router] } })
}
// 다섯 칸을 채우고 중복 확인을 「사용 가능」으로 만든 뒤 가입 직전까지 간다
async function readyToSubmit(overrides = {}) {
  mountForSubmit()
  await fillAll(overrides)
  await markEmailAvailable()
}
// 가입 요청을 응답 전에 멈춰 둔 채 한 번 누른다
async function startSignup(overrides) {
  const request = deferred()
  signupMock().mockReturnValue(request.promise)
  await readyToSubmit(overrides)
  await submit()
  return request
}

describe('SignupView 가입 제출 (FR-USER-01.8)', () => {
  beforeEach(() => {
    vi.mocked(authApi.checkEmail).mockReset()
    signupMock().mockReset()
  })

  describe('[1] 시작 정리', () => {
    it('[1] 앞선 폼 오류는 다시 누르면 요청이 끝나기 전에 지워진다', async () => {
      signupMock().mockRejectedValueOnce(serverError(500, 'INTERNAL_ERROR'))
      await readyToSubmit()
      await submit()
      await flush()
      expect(alerts()).toHaveLength(1)

      signupMock().mockReturnValue(deferred().promise)
      await submit()

      expect(alerts()).toHaveLength(0)
    })

    it('[1] 서버 응답으로 뜬 칸 오류도 다시 누르면 지워진다', async () => {
      signupMock().mockRejectedValueOnce(serverError(400, 'INVALID_INPUT', SERVER_NAME_MESSAGE))
      await readyToSubmit()
      await submit()
      await flush()
      expect(wrapper.text()).toContain(NAME_MESSAGE)

      signupMock().mockReturnValue(deferred().promise)
      await submit()

      expect(wrapper.text()).not.toContain(NAME_MESSAGE)
      expect(nameInput().attributes('aria-invalid')).not.toBe('true')
    })

    it('[1] 앞선 이메일 칸 서버 오류(400)도 다시 누르면 지워진다', async () => {
      signupMock().mockRejectedValueOnce(serverError(400, 'INVALID_INPUT', SERVER_EMAIL_MESSAGE))
      await readyToSubmit()
      await submit()
      await flush()
      expect(wrapper.text()).toContain(EMAIL_MESSAGE)

      signupMock().mockReturnValue(deferred().promise)
      await submit()

      expect(wrapper.text()).not.toContain(EMAIL_MESSAGE)
    })
  })

  describe('[2] 중복 확인 관문', () => {
    it('[2] 확인 안 함 → 요청 없이 이메일 칸 「이메일 중복 확인을 해 주십시오」, 이메일 칸 포커스', async () => {
      mountForSubmit()
      await fillAll()
      await submit()

      expect(signupMock()).not.toHaveBeenCalled()
      expect(wrapper.find('#signup-email-message').text()).toBe(UNCHECKED_MESSAGE)
      expect(emailInput().attributes('aria-invalid')).toBe('true')
      expect(document.activeElement).toBe(emailInput().element)
    })

    it('[2] 사용 불가 → 요청 없이 이메일 칸 「이미 가입된 이메일입니다」, 이메일 칸 포커스', async () => {
      mountForSubmit()
      await fillAll()
      vi.mocked(authApi.checkEmail).mockResolvedValueOnce({ available: false })
      await checkButton().trigger('click')
      await flush()
      await submit()

      expect(signupMock()).not.toHaveBeenCalled()
      expect(wrapper.find('#signup-email-message').text()).toBe(TAKEN_MESSAGE)
      expect(document.activeElement).toBe(emailInput().element)
    })

    it('[2] 이메일 형식이 틀리면 중복 확인 문구보다 형식 문구가 먼저다', async () => {
      mountForSubmit()
      await fillAll({ email: 'abc' })
      await submit()

      expect(signupMock()).not.toHaveBeenCalled()
      expect(messageBox().findAll('p')).toHaveLength(1)
      expect(messageBox().text()).toBe(EMAIL_MESSAGE)
    })

    it('[2] 이름이 틀리고 확인 안 함이면 이메일·이름 둘 다 보이고 포커스는 이메일', async () => {
      mountForSubmit()
      await fillAll({ name: '' })
      await submit()

      expect(messageBox().text()).toBe(UNCHECKED_MESSAGE)
      expect(wrapper.text()).toContain(NAME_MESSAGE)
      expect(signupMock()).not.toHaveBeenCalled()
      expect(document.activeElement).toBe(emailInput().element)
    })

    it('[2] 사전 검사가 틀리면 사용 가능이어도 요청하지 않고 첫 오류 칸(이름)에 포커스한다', async () => {
      await readyToSubmit({ name: '' })
      await submit()

      expect(signupMock()).not.toHaveBeenCalled()
      expect(document.activeElement).toBe(nameInput().element)
    })

    it('[2] 사전 검사를 통과하고 「사용 가능」이면 signup을 정확히 한 번 부른다', async () => {
      signupMock().mockResolvedValue(signupResult)
      await readyToSubmit()
      await submit()

      expect(signupMock()).toHaveBeenCalledTimes(1)
    })

    it('[2] 이메일을 고치면 확인 상태가 지워져 다시 「이메일 중복 확인을 해 주십시오」다', async () => {
      await readyToSubmit()
      await emailInput().setValue('a@c.com')
      await submit()

      expect(signupMock()).not.toHaveBeenCalled()
      expect(messageBox().text()).toBe(UNCHECKED_MESSAGE)
    })
  })

  describe('[3] 본문', () => {
    it('[3] 이메일·이름·회사명은 trim, 비밀번호는 그대로, 확인 칸은 보내지 않는다. 칸의 글자는 그대로다', async () => {
      signupMock().mockResolvedValue(signupResult)
      await readyToSubmit({
        email: ' A@B.com ',
        password: ' abc1234 ',
        confirm: ' abc1234 ',
        name: '\u3000홍길동 ',
        company: ' 가나다건설 ',
      })
      await submit()

      expect(vi.mocked(authApi.checkEmail)).toHaveBeenCalledWith('A@B.com')
      expect(signupMock()).toHaveBeenCalledWith({
        email: 'A@B.com',
        password: ' abc1234 ',
        name: '홍길동',
        companyName: '가나다건설',
      })
      expect(inputsAll().map((i) => i.element.value)).toEqual([
        ' A@B.com ',
        ' abc1234 ',
        ' abc1234 ',
        '\u3000홍길동 ',
        ' 가나다건설 ',
      ])
    })
  })

  describe('[4] 한 번만·막힘', () => {
    it('[4] 응답 전에 「가입하기」를 두 번 누르거나 Enter를 쳐도 요청은 한 번이다', async () => {
      const request = await startSignup()
      await submitButton().trigger('click')
      await submit()
      await submit()

      expect(signupMock()).toHaveBeenCalledTimes(1)
      request.resolve(signupResult)
      await flush()
    })

    it('[4] 요청 중 「가입하기」는 loading, 두 버튼 disabled, 다섯 칸 모두 readonly', async () => {
      const request = await startSignup()

      expect(submitButton().classes()).toContain('v-btn--loading')
      expect(submitButton().attributes('disabled')).toBeDefined()
      expect(checkButton().attributes('disabled')).toBeDefined()
      expect(checkButton().classes()).not.toContain('v-btn--loading')
      for (const input of inputsAll()) expect(input.attributes('readonly')).toBeDefined()
      request.resolve(signupResult)
      await flush()
    })

    it('[4] 요청 중 「중복 확인」을 눌러도 checkEmail을 다시 부르지 않는다', async () => {
      const request = await startSignup()
      vi.mocked(authApi.checkEmail).mockClear()
      await checkButton().trigger('click')

      expect(vi.mocked(authApi.checkEmail)).not.toHaveBeenCalled()
      request.resolve(signupResult)
      await flush()
    })

    it('[4] 요청 전에는 칸이 읽기 전용이 아니고 버튼도 막히지 않았다', async () => {
      await readyToSubmit()

      for (const input of inputsAll()) expect(input.attributes('readonly')).toBeUndefined()
      expect(submitButton().attributes('disabled')).toBeUndefined()
      expect(checkButton().attributes('disabled')).toBeUndefined()
    })
  })

  describe('[5] 성공', () => {
    it('[5] 201 → setLogin(응답) 정확히 한 번 → router.replace(/company?from=signup) 한 번 (이 순서)', async () => {
      signupMock().mockResolvedValue(signupResult)
      await readyToSubmit()
      const setLogin = vi.spyOn(useAuthStore(), 'setLogin')
      await submit()
      await flush()

      expect(setLogin).toHaveBeenCalledTimes(1)
      expect(setLogin).toHaveBeenCalledWith(signupResult)
      expect(replaceSpy).toHaveBeenCalledTimes(1)
      expect(replaceSpy).toHaveBeenCalledWith('/company?from=signup')
      expect(setLogin.mock.invocationCallOrder[0]).toBeLessThan(
        replaceSpy.mock.invocationCallOrder[0],
      )
      expect(useAuthStore().isLoggedIn).toBe(true)
      expect(alerts()).toHaveLength(0)
    })

    it('[5] 성공하면 이동이 끝나도 막힘을 풀지 않는다 (이동하는 동안·뒤 모두)', async () => {
      signupMock().mockResolvedValue(signupResult)
      const navigation = deferred()
      await readyToSubmit()
      replaceSpy.mockReturnValue(navigation.promise)
      await submit()
      await flush()

      expect(submitButton().attributes('disabled')).toBeDefined()
      expect(inputsAll()[0].attributes('readonly')).toBeDefined()
      navigation.resolve()
      await flush()
      expect(submitButton().attributes('disabled')).toBeDefined()
      expect(checkButton().attributes('disabled')).toBeDefined()
      expect(submitButton().classes()).toContain('v-btn--loading')
    })
  })

  describe('[6] 400 칸 문구', () => {
    it.each([
      [
        '이메일',
        SERVER_EMAIL_MESSAGE,
        EMAIL_MESSAGE,
        () => emailInput(),
        () => wrapper.find('#signup-email-message'),
      ],
      [
        '비밀번호',
        SERVER_PASSWORD_MESSAGE,
        HINT,
        () => passwordInput(),
        () => wrapper.find('#signup-password-help'),
      ],
      [
        '이름',
        SERVER_NAME_MESSAGE,
        SERVER_NAME_MESSAGE,
        () => nameInput(),
        () => wrapper.find('#signup-name-error'),
      ],
      [
        '회사명',
        COMPANY_NAME_MESSAGE,
        COMPANY_NAME_MESSAGE,
        () => companyInput(),
        () => wrapper.find('#signup-company-name-error'),
      ],
    ])(
      '[6] %s 문구 400이면 그 칸 아래에 화면 문구와 포커스',
      async (_l, message, shown, input, target) => {
        signupMock().mockRejectedValue(serverError(400, 'INVALID_INPUT', message))
        await readyToSubmit()
        await submit()
        await flush()

        expect(target().text()).toBe(shown)
        expect(input().attributes('aria-invalid')).toBe('true')
        expect(document.activeElement).toBe(input().element)
        expect(alerts()).toHaveLength(0)
      },
    )

    it('[6] 비밀번호 문구 400은 안내 자리를 대신하고 같은 문장은 하나뿐이다', async () => {
      signupMock().mockRejectedValue(serverError(400, 'INVALID_INPUT', SERVER_PASSWORD_MESSAGE))
      await readyToSubmit()
      await submit()
      await flush()

      expect(wrapper.text().split(HINT).length - 1).toBe(1)
      expect(wrapper.text()).not.toContain(SERVER_PASSWORD_MESSAGE)
      expect(wrapper.find('#signup-password-help').classes()).toContain('text-error')
    })
  })

  describe('[7] 그 밖의 400·409', () => {
    it.each([
      ['4개와 다른 message의 400', serverError(400, 'INVALID_INPUT', '이상한 문구')],
      [
        '01.1 문구가 아닌 확인 칸 문구의 400',
        serverError(400, 'INVALID_INPUT', PASSWORD_CONFIRM_MESSAGE),
      ],
      ['INVALID_INPUT이 아닌 400', serverError(400, 'BAD_REQUEST', SERVER_NAME_MESSAGE)],
      ['EMAIL_ALREADY_EXISTS가 아닌 409', serverError(409, 'CONFLICT')],
    ])('[7] %s → 폼 오류 「입력한 내용을 다시 확인해 주십시오」(role=alert)', async (_l, error) => {
      signupMock().mockRejectedValue(error)
      await readyToSubmit()
      await submit()
      await flush()

      expect(alerts()).toHaveLength(1)
      expect(alerts()[0].text()).toBe(FORM_INVALID_MESSAGE)
      // 폼 오류에는 포커스를 옮기지 않고, 칸 오류도 없다
      expect(document.activeElement).not.toBe(emailInput().element)
      expect(wrapper.findAll('.text-error')).toHaveLength(1)
    })

    it('[7] 폼 오류는 「가입하기」 버튼 바로 위에 있다', async () => {
      signupMock().mockRejectedValue(serverError(409, 'CONFLICT'))
      await readyToSubmit()
      await submit()
      await flush()

      expect(alerts()[0].element.nextElementSibling).toBe(submitButton().element)
    })
  })

  describe('[8] 409 이미 가입', () => {
    async function failWithTaken() {
      signupMock().mockRejectedValue(serverError(409, 'EMAIL_ALREADY_EXISTS'))
      await readyToSubmit({ email: ' a@b.com ' })
      await submit()
      await flush()
    }

    it('[8] 이메일 칸 아래 「이미 가입된 이메일입니다」, 이메일 칸 포커스, 다른 칸 입력은 그대로', async () => {
      await failWithTaken()

      expect(wrapper.find('#signup-email-message').text()).toBe(TAKEN_MESSAGE)
      expect(emailInput().attributes('aria-invalid')).toBe('true')
      expect(document.activeElement).toBe(emailInput().element)
      expect(inputsAll().map((i) => i.element.value)).toEqual([
        ' a@b.com ',
        'abc12345',
        'abc12345',
        '홍길동',
        '가나다건설',
      ])
      expect(alerts()).toHaveLength(0)
    })

    it('[8] 중복 확인 상태는 「사용 불가」다: 다시 가입을 눌러도 요청하지 않는다', async () => {
      await failWithTaken()
      await submit()

      expect(signupMock()).toHaveBeenCalledTimes(1)
      expect(wrapper.find('#signup-email-message').text()).toBe(TAKEN_MESSAGE)
    })

    it('[8] 앞뒤 공백만 바꾸면 그대로, 이메일을 고치면 01.7대로 문구가 지워진다', async () => {
      await failWithTaken()
      await emailInput().setValue('a@b.com')
      expect(wrapper.find('#signup-email-message').text()).toBe(TAKEN_MESSAGE)

      await emailInput().setValue('a@c.com')
      expect(wrapper.find('#signup-email-message').exists()).toBe(false)
    })
  })

  describe('[9] 5xx·네트워크·그 밖', () => {
    it.each([
      ['500', serverError(500, 'INTERNAL_ERROR')],
      ['NETWORK_ERROR', serverError(undefined, 'NETWORK_ERROR')],
      ['UNKNOWN_ERROR', serverError(undefined, 'UNKNOWN_ERROR')],
      ['다른 상태(403)', serverError(403, 'FORBIDDEN')],
      ['ApiError가 아닌 예외', new TypeError('boom')],
    ])(
      '[9] %s → 폼 오류 「잠시 후 다시 시도해 주십시오」(role=alert), 입력은 그대로',
      async (_l, error) => {
        signupMock().mockRejectedValue(error)
        await readyToSubmit()
        await submit()
        await flush()

        expect(alerts()).toHaveLength(1)
        expect(alerts()[0].text()).toBe(TRY_LATER_MESSAGE)
        expect(inputsAll().map((i) => i.element.value)).toEqual([
          'a@b.com',
          'abc12345',
          'abc12345',
          '홍길동',
          '가나다건설',
        ])
        expect(messageBox().text()).toBe(AVAILABLE_MESSAGE)
        expect(document.activeElement).not.toBe(emailInput().element)
      },
    )
  })

  describe('[10] 실패 공통', () => {
    it.each([
      ['400 칸 문구', serverError(400, 'INVALID_INPUT', SERVER_NAME_MESSAGE)],
      ['400 그 밖', serverError(400, 'INVALID_INPUT', '이상한 문구')],
      ['409 이미 가입', serverError(409, 'EMAIL_ALREADY_EXISTS')],
      ['409 그 밖', serverError(409, 'CONFLICT')],
      ['500', serverError(500, 'INTERNAL_ERROR')],
      ['네트워크', serverError(undefined, 'NETWORK_ERROR')],
    ])('[10] %s: setLogin·이동 없음, 막힘이 풀린다', async (_l, error) => {
      signupMock().mockRejectedValue(error)
      await readyToSubmit()
      const setLogin = vi.spyOn(useAuthStore(), 'setLogin')
      await submit()
      await flush()

      expect(setLogin).not.toHaveBeenCalled()
      expect(replaceSpy).not.toHaveBeenCalled()
      expect(submitButton().attributes('disabled')).toBeUndefined()
      expect(submitButton().classes()).not.toContain('v-btn--loading')
      expect(checkButton().attributes('disabled')).toBeUndefined()
      for (const input of inputsAll()) expect(input.attributes('readonly')).toBeUndefined()
    })
  })
})

describe('SignupView 조립 (FR-USER-01.9)', () => {
  const page = { render: () => null }

  // 실제 router-link가 쓰는 라우터. 시작 주소를 열어 둔 채 마운트한다
  async function mountAt(path = '/signup') {
    const router = createRouter({
      history: createMemoryHistory(),
      routes: [
        { path: '/signup', component: SignupView },
        { path: '/login', component: page },
        { path: '/recommended', component: page },
        { path: '/company', component: page },
        { path: '/bids/:bidNo', component: page },
        { path: '/:pathMatch(.*)*', component: page },
      ],
    })
    await router.push(path)
    await router.isReady()
    replaceSpy = vi.spyOn(router, 'replace')
    wrapper = mount(SignupView, { attachTo: document.body, global: { plugins: [router] } })
    return router
  }
  const loginLink = () => wrapper.find('a')

  beforeEach(() => {
    vi.mocked(authApi.checkEmail).mockReset()
    signupMock().mockReset()
  })

  it('[4] 폼 위에 제목 「회원가입」과 안내 한 줄이 있다 (로그인 화면과 같은 클래스)', async () => {
    await mountAt()

    const h1 = wrapper.find('h1')
    const form = wrapper.find('form')
    const hint = h1.element.nextElementSibling
    expect(h1.text()).toBe('회원가입')
    // FR-USER-02.11 (디자인 시안 v2): 제목 크기를 tokens 변수로 그리는 공용 클래스(ui-auth__title)로 바뀜. 로그인 화면과 같은 클래스인지는 그대로 본다
    expect(h1.classes()).toEqual(['ui-auth__title', 'mb-2'])
    expect(hint.tagName).toBe('P')
    expect(hint.textContent.trim()).toBe('새 회사를 등록하고 대표로 가입합니다')
    expect(hint.classList.contains('text-body-2')).toBe(true)
    expect(hint.classList.contains('text-medium-emphasis')).toBe(true)
    expect(hint.classList.contains('mb-4')).toBe(true)
    expect(hint.nextElementSibling).toBe(form.element)
  })

  it('[5] 카드 안 폼 아래에 「이미 계정이 있으십니까?」와 「로그인」 링크가 있다', async () => {
    await mountAt()

    const link = loginLink()
    const form = wrapper.find('form').element
    const note = link.element.parentElement
    expect(link.text()).toBe('로그인')
    expect(link.classes()).toEqual(
      expect.arrayContaining(['font-weight-bold', 'text-high-emphasis']),
    )
    expect(note.textContent).toContain('이미 계정이 있으십니까?')
    expect(form.nextElementSibling).toBe(note)
    expect(wrapper.find('.v-card').element.contains(note)).toBe(true)
  })

  it('[5] redirect가 없으면 링크는 /login 그대로다', async () => {
    await mountAt()

    expect(loginLink().attributes('href')).toBe('/login')
  })

  it.each([
    ['/signup?redirect=/bids/R1', '/bids/R1'],
    ['/signup?redirect=%2Fbids%2FR1', '/bids/R1'],
    ['/signup?redirect=%2Fbids%2FR1%3Ftab%3D2', '/bids/R1?tab=2'],
    ['/signup?redirect=https%3A%2F%2Fx.com', 'https://x.com'],
  ])('[6] %s → 로그인 링크가 redirect %s를 그대로 붙인다', async (start, expected) => {
    const router = await mountAt(start)

    const href = loginLink().attributes('href')
    expect(href.startsWith('/login?redirect=')).toBe(true)
    expect(router.resolve(href).path).toBe('/login')
    expect(router.resolve(href).query.redirect).toBe(expected)
  })

  it.each([
    ['빈 값', '/signup?redirect='],
    ['배열', '/signup?redirect=/a&redirect=/b'],
  ])('[7] redirect가 %s이면 없는 것으로 보고 /login이다', async (_label, start) => {
    await mountAt(start)

    expect(loginLink().attributes('href')).toBe('/login')
  })

  it('[8] redirect가 있어도 가입 성공은 /company?from=signup으로 한 번만 replace한다', async () => {
    signupMock().mockResolvedValue(signupResult)
    await mountAt('/signup?redirect=/bids/R1')
    await fillAll()
    await markEmailAvailable()
    await submit()
    await flush()

    expect(replaceSpy).toHaveBeenCalledTimes(1)
    expect(replaceSpy).toHaveBeenCalledWith('/company?from=signup')
  })
})

describe('SignupView 비밀번호 조건 바로 알림 (FR-MYPAGE-01.29)', () => {
  it('빈 칸으로 나오면 표시가 없고, 안 맞는 채 나오면 오류, 고치는 중 안 맞으면 유지, 맞으면 사라진다', async () => {
    mountView()
    const isError = () =>
      passwordInput().attributes('aria-invalid') === 'true' &&
      wrapper.find('#signup-password-help').classes().includes('text-error')

    await passwordInput().trigger('blur')
    expect(isError()).toBe(false)

    await passwordInput().setValue('abc')
    expect(isError()).toBe(false)
    await passwordInput().trigger('blur')
    expect(isError()).toBe(true)

    await passwordInput().setValue('abc1')
    expect(isError()).toBe(true)
    await passwordInput().setValue('abcd1234')
    expect(isError()).toBe(false)
  })
})
