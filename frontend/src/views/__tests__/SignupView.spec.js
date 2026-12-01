import { mount } from '@vue/test-utils'
import { afterEach, describe, expect, it, vi } from 'vitest'

import * as authApi from '@/api/auth'
import SignupView from '@/views/SignupView.vue'

vi.mock('@/api/auth')

const HINT = '비밀번호는 8~64자, 영문과 숫자를 포함해야 해요'
const EMAIL_MESSAGE = '이메일 형식이 올바르지 않아요'
const CONFIRM_MESSAGE = '비밀번호가 서로 달라요'
const NAME_MESSAGE = '이름은 1~50자로 입력해 주세요'

let wrapper

function mountView() {
  wrapper = mount(SignupView, { attachTo: document.body })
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
    await submit()

    expect(document.activeElement).toBe(input().element)
  })

  it('[3] 여러 칸이 틀리면 화면 순서의 첫 칸에 포커스한다 (비밀번호 확인 → 이름)', async () => {
    mountView()
    await fillAll({ confirm: 'x', name: '' })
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

  it('[3] 모두 맞으면 아무 일도 없다 (오류·API 호출 없음)', async () => {
    mountView()
    await fillAll()
    await submit()

    expect(wrapper.findAll('.text-error')).toHaveLength(0)
    expect(wrapper.findAll('[role="alert"]')).toHaveLength(0)
    expect(vi.mocked(authApi.checkEmail)).not.toHaveBeenCalled()
    expect(vi.mocked(authApi.signup)).not.toHaveBeenCalled()
  })

  it('[7] 모든 칸이 맞아도 중복 확인 문구가 나오지 않는다', async () => {
    mountView()
    await fillAll()
    await submit()

    expect(wrapper.text()).not.toContain('이메일 중복 확인을 해 주세요')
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
