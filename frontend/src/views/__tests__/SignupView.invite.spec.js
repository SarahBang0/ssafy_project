// FR-USER-07.12: 가입 화면 두 갈래 (기업 대표 · 초대 코드). 번호는 화면 체크리스트 번호다.
import { mount } from '@vue/test-utils'
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest'
import { createMemoryHistory, createRouter } from 'vue-router'

import ApiError from '@/api/ApiError'
import * as authApi from '@/api/auth'
import { useAuthStore } from '@/stores/auth'
import SignupView from '@/views/SignupView.vue'

vi.mock('@/api/auth')

const SERVER_COMBO = '회사명이나 초대 코드 중 하나만 입력해 주세요'
const SERVER_PERSONAL = '개인 회원은 초대 코드를 쓸 수 없어요'

let wrapper
let replaceSpy

function mountView() {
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

const labels = () => wrapper.findAll('label').map((l) => l.text())
function field(label) {
  const labelEl = wrapper.findAll('label').find((l) => l.text() === label)
  return wrapper.find(`#${labelEl.attributes('for')}`)
}
const tab = (key) => wrapper.find(`[data-tab="${key}"]`)
const inviteInput = () => wrapper.find('#signup-invite-code')
const companyInput = () => wrapper.find('#signup-company-name')
const signupMock = () => vi.mocked(authApi.signup)
const serverError = (status, code, message = '서버 메시지') =>
  new ApiError({ code, message, status })

async function fillCommon() {
  await field('이메일').setValue('a@b.com')
  await field('비밀번호').setValue('abc12345')
  await field('비밀번호 확인').setValue('abc12345')
  await field('이름').setValue('홍길동')
}
async function markEmailAvailable() {
  vi.mocked(authApi.checkEmail).mockResolvedValueOnce({ available: true })
  await wrapper
    .findAll('button')
    .find((b) => b.text() === '중복 확인')
    .trigger('click')
  await new Promise((resolve) => setTimeout(resolve))
}
// 초대 코드 탭에서 공통 칸과 코드를 채우고 중복 확인까지 마친다
async function readyInvite(code = ' K7MX4QPA ') {
  mountView()
  await tab('invite').trigger('click')
  await fillCommon()
  await inviteInput().setValue(code)
  await markEmailAvailable()
}
const submit = () => wrapper.find('form').trigger('submit')
const flush = () => new Promise((resolve) => setTimeout(resolve))

beforeEach(() => {
  vi.stubEnv('VITE_GOOGLE_CLIENT_ID', '')
  vi.stubEnv('VITE_NAVER_CLIENT_ID', '')
  vi.mocked(authApi.checkEmail).mockReset()
  signupMock().mockReset()
})
afterEach(() => {
  wrapper?.unmount()
  wrapper = undefined
  vi.unstubAllEnvs()
  vi.clearAllMocks()
})

describe('SignupView 두 갈래 탭 (FR-USER-07.12)', () => {
  it('[1] 「가입 방법」 탭이 「개인」·「기업 대표」·「초대 코드」이고 처음 선택은 「기업 대표」다 (07.13에서 「개인」 추가)', () => {
    mountView()

    const list = wrapper.find('[role="tablist"]')
    expect(list.attributes('aria-label')).toBe('가입 방법')
    expect(wrapper.findAll('[role="tab"]').map((t) => t.text())).toEqual([
      '개인',
      '기업 대표',
      '초대 코드',
    ])
    expect(tab('owner').attributes('aria-selected')).toBe('true')
    expect(tab('invite').attributes('aria-selected')).toBe('false')
  })

  it('[3] 「초대 코드」 탭: 회사명 칸이 없고 초대 코드 칸이 있으며 부제와 칸 속성이 바뀐다', async () => {
    mountView()
    expect(wrapper.text()).toContain('새 회사를 등록하고 대표로 가입합니다')

    await tab('invite').trigger('click')

    expect(labels()).toEqual(['이메일', '비밀번호', '비밀번호 확인', '이름', '초대 코드'])
    expect(companyInput().exists()).toBe(false)
    expect(wrapper.text()).toContain('초대 코드로 회사에 구성원으로 가입합니다')
    expect(wrapper.text()).not.toContain('새 회사를 등록하고 대표로 가입합니다')
    expect(inviteInput().attributes('placeholder')).toBe('대표에게 받은 8자리 코드')
    expect(inviteInput().attributes('autocomplete')).toBe('off')
    expect(inviteInput().attributes('autocapitalize')).toBe('characters')
    expect(inviteInput().attributes('spellcheck')).toBe('false')
  })

  it('[3] 다시 「기업 대표」로 돌아오면 회사명 값이 남아 있고, 초대 코드 값도 각자 남는다', async () => {
    mountView()
    await companyInput().setValue('가나다건설')
    await tab('invite').trigger('click')
    await inviteInput().setValue('K7MX4QPA')

    await tab('owner').trigger('click')
    expect(companyInput().element.value).toBe('가나다건설')

    await tab('invite').trigger('click')
    expect(inviteInput().element.value).toBe('K7MX4QPA')
  })

  it('[8] 초대 코드 칸 오류·폼 오류가 있을 때 탭을 바꾸면 지워진다', async () => {
    await readyInvite('')
    await submit()
    expect(wrapper.text()).toContain('초대 코드를 입력해 주십시오')

    await tab('owner').trigger('click')
    await tab('invite').trigger('click')

    expect(wrapper.text()).not.toContain('초대 코드를 입력해 주십시오')
  })

  it('[8] 보내는 중에는 탭을 바꿀 수 없다', async () => {
    signupMock().mockReturnValue(new Promise(() => {}))
    await readyInvite()
    await submit()
    await flush()

    await tab('owner').trigger('click')

    expect(tab('invite').attributes('aria-selected')).toBe('true')
    expect(inviteInput().exists()).toBe(true)
  })
})

describe('SignupView 초대 코드 가입 (FR-USER-07.12)', () => {
  it('[4] 공백뿐인 코드는 「초대 코드를 입력해 주십시오」, signup을 부르지 않고 코드 칸에 초점', async () => {
    await readyInvite('   ')
    await submit()

    expect(wrapper.text()).toContain('초대 코드를 입력해 주십시오')
    expect(signupMock()).not.toHaveBeenCalled()
    expect(document.activeElement).toBe(inviteInput().element)
  })

  it('[4] 첫 오류 칸 초점 순서: 이름이 틀리면 코드보다 이름이 먼저다', async () => {
    mountView()
    await tab('invite').trigger('click')
    await fillCommon()
    await field('이름').setValue('')
    await markEmailAvailable()
    await submit()

    expect(document.activeElement).toBe(field('이름').element)
    expect(wrapper.text()).toContain('초대 코드를 입력해 주십시오')
  })

  it('[5] signup에 앞뒤 공백을 뺀 코드와 memberType COMPANY를 보내고 companyName 키는 없다', async () => {
    signupMock().mockResolvedValue({ accessToken: 'tok', member: { id: 1 } })
    await readyInvite(' K7MX4QPA ')
    await submit()
    await flush()

    expect(signupMock()).toHaveBeenCalledTimes(1)
    const body = signupMock().mock.calls[0][0]
    expect(body).toEqual({
      email: 'a@b.com',
      password: 'abc12345',
      name: '홍길동',
      memberType: 'COMPANY',
      inviteCode: 'K7MX4QPA',
    })
    expect('companyName' in body).toBe(false)
  })

  it('[6] 성공하면 setLogin 뒤 /company로 replace를 한 번 한다', async () => {
    const result = { accessToken: 'tok', member: { id: 1 } }
    signupMock().mockResolvedValue(result)
    await readyInvite()
    const setLogin = vi.spyOn(useAuthStore(), 'setLogin')
    await submit()
    await flush()

    expect(setLogin).toHaveBeenCalledWith(result)
    expect(replaceSpy).toHaveBeenCalledTimes(1)
    expect(replaceSpy).toHaveBeenCalledWith('/company')
    expect(setLogin.mock.invocationCallOrder[0]).toBeLessThan(
      replaceSpy.mock.invocationCallOrder[0],
    )
  })

  it.each([
    [
      'INVITE_CODE_INVALID',
      serverError(400, 'INVITE_CODE_INVALID'),
      '초대 코드가 올바르지 않습니다',
    ],
    [
      '갈래 조합',
      serverError(400, 'INVALID_INPUT', SERVER_COMBO),
      '회사명이나 초대 코드 중 하나만 입력해 주십시오',
    ],
    [
      '개인 + 코드',
      serverError(400, 'INVALID_INPUT', SERVER_PERSONAL),
      '개인 회원은 초대 코드를 쓸 수 없습니다',
    ],
  ])('[7] 초대 코드 갈래 서버 오류 %s는 코드 칸에 문구와 초점', async (_name, error, text) => {
    signupMock().mockRejectedValue(error)
    await readyInvite()
    await submit()
    await flush()

    expect(wrapper.find('#signup-invite-code-error').text()).toBe(text)
    expect(document.activeElement).toBe(inviteInput().element)
    expect(replaceSpy).not.toHaveBeenCalled()
  })
})

describe('SignupView 기업 대표 갈래 조합 오류 (FR-USER-07.12)', () => {
  it('[7] 대표 갈래에서 조합 400이면 회사명 칸에 문구와 초점', async () => {
    signupMock().mockRejectedValue(serverError(400, 'INVALID_INPUT', SERVER_COMBO))
    mountView()
    await fillCommon()
    await companyInput().setValue('가나다건설')
    await markEmailAvailable()
    await submit()
    await flush()

    expect(wrapper.find('#signup-company-name-error').text()).toBe(
      '회사명이나 초대 코드 중 하나만 입력해 주십시오',
    )
    expect(document.activeElement).toBe(companyInput().element)
  })

  it('[7] 대표 갈래에는 초대 코드 칸이 없어 INVITE_CODE_INVALID는 폼 오류로 보인다', async () => {
    signupMock().mockRejectedValue(serverError(400, 'INVITE_CODE_INVALID'))
    mountView()
    await fillCommon()
    await companyInput().setValue('가나다건설')
    await markEmailAvailable()
    await submit()
    await flush()

    expect(inviteInput().exists()).toBe(false)
    expect(wrapper.find('[role="alert"]').text()).toBe('입력한 내용을 다시 확인해 주십시오')
  })
})

// FR-USER-07.27: 초대 코드 갈래에는 회사명 칸이 없어, 서버 회사명 400은 공통 오류 자리에 보인다
describe('SignupView 초대 코드 갈래 회사명 400 (FR-USER-07.27)', () => {
  it('[1] 서버 「회사명은 1~100자로…」 400이면 공통 오류 자리에 「입력한 내용을 다시 확인해 주십시오」', async () => {
    signupMock().mockRejectedValue(
      serverError(400, 'INVALID_INPUT', '회사명은 1~100자로 입력해 주세요'),
    )
    await readyInvite()
    await submit()
    await flush()

    expect(companyInput().exists()).toBe(false)
    expect(wrapper.find('[role="alert"]').text()).toBe('입력한 내용을 다시 확인해 주십시오')
    expect(wrapper.find('#signup-invite-code-error').exists()).toBe(false)
    expect(replaceSpy).not.toHaveBeenCalled()
  })

  it('[3] 기업 대표 갈래에서는 지금처럼 회사명 칸 문구다', async () => {
    signupMock().mockRejectedValue(
      serverError(400, 'INVALID_INPUT', '회사명은 1~100자로 입력해 주세요'),
    )
    mountView()
    await fillCommon()
    await companyInput().setValue('가나다건설')
    await markEmailAvailable()
    await submit()
    await flush()

    expect(wrapper.find('#signup-company-name-error').text()).toBe(
      '회사명은 1~100자로 입력해 주세요',
    )
    expect(wrapper.find('[role="alert"]').exists()).toBe(false)
  })
})
