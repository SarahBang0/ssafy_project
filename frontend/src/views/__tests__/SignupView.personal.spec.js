// FR-USER-07.13: 가입 화면 개인 갈래 (상호 칸). 번호는 화면 체크리스트 번호다.
import { mount } from '@vue/test-utils'
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest'
import { createMemoryHistory, createRouter } from 'vue-router'

import ApiError from '@/api/ApiError'
import * as authApi from '@/api/auth'
import { useAuthStore } from '@/stores/auth'
import SignupView from '@/views/SignupView.vue'

vi.mock('@/api/auth')

const SERVER_COMPANY_NAME = '회사명은 1~100자로 입력해 주세요'
const TRADE_LENGTH = '상호는 100자까지 입력할 수 있습니다'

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
const tradeInput = () => wrapper.find('#signup-trade-name')
const companyInput = () => wrapper.find('#signup-company-name')
const inviteInput = () => wrapper.find('#signup-invite-code')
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
// 개인 탭에서 공통 칸과 상호를 채우고 중복 확인까지 마친다
async function readyPersonal(trade = '') {
  mountView()
  await tab('personal').trigger('click')
  await fillCommon()
  await tradeInput().setValue(trade)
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

describe('SignupView 개인 갈래 화면 (FR-USER-07.13)', () => {
  it('[1] 탭 순서는 개인 · 기업 대표 · 초대 코드이고 처음 선택은 「기업 대표」다', () => {
    mountView()

    expect(wrapper.findAll('[role="tab"]').map((t) => t.text())).toEqual([
      '개인',
      '기업 대표',
      '초대 코드',
    ])
    expect(tab('owner').attributes('aria-selected')).toBe('true')
    expect(tab('personal').attributes('aria-selected')).toBe('false')
  })

  it('[2] 「개인」 탭: 상호 칸이 있고 회사명·초대 코드 칸은 없으며 부제와 안내 문구가 보인다', async () => {
    mountView()
    await tab('personal').trigger('click')

    expect(tab('personal').attributes('aria-selected')).toBe('true')
    expect(labels()).toEqual(['이메일', '비밀번호', '비밀번호 확인', '이름', '상호 (선택)'])
    expect(tradeInput().exists()).toBe(true)
    expect(tradeInput().attributes('placeholder')).toBe('예: ○○디자인')
    expect(companyInput().exists()).toBe(false)
    expect(inviteInput().exists()).toBe(false)
    expect(wrapper.text()).toContain('회사 없이 개인 회원으로 가입합니다')
    expect(wrapper.text()).not.toContain('새 회사를 등록하고 대표로 가입합니다')
    const help = wrapper.find('#signup-trade-name-help')
    expect(help.text()).toBe('비워 두면 이름이 게시판 글쓴이로 보입니다')
    expect(help.classes()).toContain('text-medium-emphasis')
    expect(tradeInput().attributes('aria-describedby')).toBe('signup-trade-name-help')
  })
})

describe('SignupView 개인 갈래 가입 (FR-USER-07.13)', () => {
  it('[3] 상호를 비우면 본문은 memberType PERSONAL뿐이고 companyName·inviteCode 키가 없다', async () => {
    signupMock().mockResolvedValue({ accessToken: 'tok', member: { id: 1 } })
    await readyPersonal('   ')
    await submit()
    await flush()

    expect(signupMock()).toHaveBeenCalledTimes(1)
    const body = signupMock().mock.calls[0][0]
    expect(body).toEqual({
      email: 'a@b.com',
      password: 'abc12345',
      name: '홍길동',
      memberType: 'PERSONAL',
    })
    expect('companyName' in body).toBe(false)
    expect('inviteCode' in body).toBe(false)
  })

  it('[4] 상호 앞뒤 공백을 빼고 companyName으로 보내며 memberType은 PERSONAL이다', async () => {
    signupMock().mockResolvedValue({ accessToken: 'tok', member: { id: 1 } })
    await readyPersonal('  가나다디자인 ')
    await submit()
    await flush()

    const body = signupMock().mock.calls[0][0]
    expect(body).toEqual({
      email: 'a@b.com',
      password: 'abc12345',
      name: '홍길동',
      memberType: 'PERSONAL',
      companyName: '가나다디자인',
    })
    expect('inviteCode' in body).toBe(false)
  })

  it('[5] 101자 상호는 안내 문구가 오류 문구로 바뀌고 signup을 부르지 않으며 상호 칸에 초점', async () => {
    await readyPersonal('가'.repeat(101))
    await submit()

    expect(signupMock()).not.toHaveBeenCalled()
    const help = wrapper.find('#signup-trade-name-help')
    expect(help.text()).toBe(TRADE_LENGTH)
    expect(help.classes()).toContain('text-error')
    expect(tradeInput().attributes('aria-invalid')).toBe('true')
    expect(document.activeElement).toBe(tradeInput().element)
  })

  it('[5] 앞뒤 공백을 뺀 100자는 통과해 signup을 부른다 (경계)', async () => {
    signupMock().mockResolvedValue({ accessToken: 'tok', member: { id: 1 } })
    await readyPersonal(` ${'가'.repeat(100)} `)
    await submit()
    await flush()

    expect(signupMock()).toHaveBeenCalledTimes(1)
    expect(signupMock().mock.calls[0][0].companyName).toBe('가'.repeat(100))
  })

  it('[5] 첫 오류 칸 초점 순서: 이름이 틀리면 상호보다 이름이 먼저다', async () => {
    mountView()
    await tab('personal').trigger('click')
    await fillCommon()
    await field('이름').setValue('')
    await tradeInput().setValue('가'.repeat(101))
    await markEmailAvailable()
    await submit()

    expect(document.activeElement).toBe(field('이름').element)
    expect(wrapper.find('#signup-trade-name-help').text()).toBe(TRADE_LENGTH)
  })

  it('[6] 성공하면 setLogin 뒤 /company?from=signup으로 replace를 한 번 한다', async () => {
    const result = { accessToken: 'tok', member: { id: 1 } }
    signupMock().mockResolvedValue(result)
    await readyPersonal()
    const setLogin = vi.spyOn(useAuthStore(), 'setLogin')
    await submit()
    await flush()

    expect(setLogin).toHaveBeenCalledWith(result)
    expect(replaceSpy).toHaveBeenCalledTimes(1)
    expect(replaceSpy).toHaveBeenCalledWith('/company?from=signup')
    expect(setLogin.mock.invocationCallOrder[0]).toBeLessThan(
      replaceSpy.mock.invocationCallOrder[0],
    )
  })

  it('[7] 서버 회사명 길이 400은 상호 칸에 상호 문구와 초점으로 보인다', async () => {
    signupMock().mockRejectedValue(serverError(400, 'INVALID_INPUT', SERVER_COMPANY_NAME))
    await readyPersonal('가나다디자인')
    await submit()
    await flush()

    expect(wrapper.find('#signup-trade-name-help').text()).toBe(TRADE_LENGTH)
    expect(document.activeElement).toBe(tradeInput().element)
    expect(replaceSpy).not.toHaveBeenCalled()
  })

  it.each([
    ['INVITE_CODE_INVALID', serverError(400, 'INVITE_CODE_INVALID')],
    [
      '갈래 조합',
      serverError(400, 'INVALID_INPUT', '회사명이나 초대 코드 중 하나만 입력해 주세요'),
    ],
    ['개인 + 코드', serverError(400, 'INVALID_INPUT', '개인 회원은 초대 코드를 쓸 수 없어요')],
  ])('[7] 개인 갈래에는 해당 칸이 없어 서버 오류 %s는 폼 오류로 보인다', async (_name, error) => {
    signupMock().mockRejectedValue(error)
    await readyPersonal('가나다디자인')
    await submit()
    await flush()

    expect(wrapper.find('[role="alert"]').text()).toBe('입력한 내용을 다시 확인해 주십시오')
    expect(wrapper.find('#signup-trade-name-help').text()).toBe(
      '비워 두면 이름이 게시판 글쓴이로 보입니다',
    )
    expect(replaceSpy).not.toHaveBeenCalled()
  })
})

describe('SignupView 개인 갈래 탭 바꿈 (FR-USER-07.13)', () => {
  it('[8] 상호 오류가 있을 때 탭을 바꾸면 지워진다', async () => {
    await readyPersonal('가'.repeat(101))
    await submit()
    expect(wrapper.find('#signup-trade-name-help').text()).toBe(TRADE_LENGTH)

    await tab('owner').trigger('click')
    await tab('personal').trigger('click')

    expect(wrapper.find('#signup-trade-name-help').text()).toBe(
      '비워 두면 이름이 게시판 글쓴이로 보입니다',
    )
  })

  it('[8] 상호 값과 회사명 값은 탭을 오가도 각자 남는다', async () => {
    mountView()
    await companyInput().setValue('가나다건설')
    await tab('personal').trigger('click')
    await tradeInput().setValue('가나다디자인')

    await tab('owner').trigger('click')
    expect(companyInput().element.value).toBe('가나다건설')

    await tab('personal').trigger('click')
    expect(tradeInput().element.value).toBe('가나다디자인')
  })

  it('[8] 보내는 중에는 탭을 바꿀 수 없다', async () => {
    signupMock().mockReturnValue(new Promise(() => {}))
    await readyPersonal()
    await submit()
    await flush()

    await tab('owner').trigger('click')

    expect(tab('personal').attributes('aria-selected')).toBe('true')
    expect(tradeInput().exists()).toBe(true)
  })
})
