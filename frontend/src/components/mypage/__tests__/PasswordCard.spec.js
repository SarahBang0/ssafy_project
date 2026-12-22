// FR-USER-03.16 (디자인 시안 v2): 우리 회사 · 마이페이지 문구를 하십시오체로 바꿔(…어요 → …습니다, …세요 → …십시오) 기대 글자를 고침. 확인하는 동작은 그대로다.
import { flushPromises, mount } from '@vue/test-utils'
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest'

import ApiError from '@/api/ApiError'
import { changePassword } from '@/api/members'
import PasswordCard from '@/components/mypage/PasswordCard.vue'
import { useAuthStore } from '@/stores/auth'

vi.mock('@/api/members')

const ME = {
  id: 1,
  name: '홍길동',
  email: 'hong@example.com',
  role: 'OWNER',
  companyId: 10,
  companyName: '테스트(주)',
}
// FR-MYPAGE-01.17: 화면 글이 하십시오체로 바뀌어 기대 글자를 고침
const RULE = '비밀번호는 8~64자, 영문과 숫자를 포함해야 합니다'
const MISMATCH = '비밀번호가 서로 달라요'
const CURRENT_EMPTY = '현재 비밀번호를 입력해 주십시오'
const CURRENT_WRONG = '현재 비밀번호가 맞지 않습니다'
const SAME = '현재 비밀번호와 다른 비밀번호를 입력해 주십시오'
const SUCCESS = '비밀번호를 바꿨습니다. 다른 기기에서는 다시 로그인해야 합니다'
const FORM_INVALID = '입력한 내용을 다시 확인해 주십시오'
const TRY_LATER = '잠시 후 다시 시도해 주십시오'

function deferred() {
  let resolve
  let reject
  const promise = new Promise((res, rej) => {
    resolve = res
    reject = rej
  })
  return { promise, resolve, reject }
}

// 연결되지 않은 form은 jsdom에서 제출되지 않고 포커스도 확인할 수 없어 문서에 붙인다
let wrapper
const mountCard = () => {
  wrapper = mount(PasswordCard, { attachTo: document.body })
  return wrapper
}
const current = (w) => w.find('#password-current')
const next = (w) => w.find('#password-new')
const confirm = (w) => w.find('#password-confirm')
const submit = (w) => w.find('button[type="submit"]')
const fill = async (w, { cur = 'oldpass1', nw = 'newpass12', conf = nw } = {}) => {
  await current(w).setValue(cur)
  await next(w).setValue(nw)
  await confirm(w).setValue(conf)
}
const send = async (w) => {
  await submit(w).trigger('click')
  await flushPromises()
}
const filledSend = async (w, values) => {
  await fill(w, values)
  await send(w)
}
const alertText = (w) => w.find('[role="alert"]')

describe('PasswordCard 비밀번호 변경 폼 (FR-USER-05.10)', () => {
  beforeEach(() => {
    vi.mocked(changePassword).mockReset()
  })
  afterEach(() => {
    wrapper?.unmount()
  })

  it('[1] 제목·칸 3개(모두 password)·「변경」 버튼이 보이고 칸은 보이는 라벨과 연결되며 autocomplete가 정해진 값이다', () => {
    const w = mountCard()

    expect(w.find('h2').text()).toBe('비밀번호 변경')
    const inputs = w.findAll('input')
    expect(inputs).toHaveLength(3)
    inputs.forEach((i) => expect(i.attributes('type')).toBe('password'))
    expect(w.find('label[for="password-current"]').text()).toBe('현재 비밀번호')
    expect(w.find('label[for="password-new"]').text()).toBe('새 비밀번호')
    expect(w.find('label[for="password-confirm"]').text()).toBe('새 비밀번호 확인')
    expect(current(w).attributes('autocomplete')).toBe('current-password')
    expect(next(w).attributes('autocomplete')).toBe('new-password')
    expect(confirm(w).attributes('autocomplete')).toBe('new-password')
    expect(submit(w).text()).toBe('변경')
  })

  it('[1] 새 비밀번호 칸 아래에 규칙 안내가 늘 보이고 aria-describedby로 연결된다 (오류 전)', () => {
    const w = mountCard()

    const hint = w.find('#password-new-message')
    expect(hint.text()).toBe(RULE)
    expect(next(w).attributes('aria-describedby')).toBe('password-new-message')
    expect(next(w).attributes('aria-invalid')).toBe('false')
    // 다른 두 칸 아래에는 문구 자리가 없다
    expect(w.find('#password-current-message').exists()).toBe(false)
    expect(w.find('#password-confirm-message').exists()).toBe(false)
  })

  it('[2] 모두 비운 채 「변경」: 세 칸 모두 칸 아래 오류, 현재 칸 포커스, aria-invalid, 요청 없음', async () => {
    const w = mountCard()

    await send(w)

    expect(changePassword).not.toHaveBeenCalled()
    expect(w.find('#password-current-message').text()).toBe(CURRENT_EMPTY)
    // 새 칸은 안내 자리를 오류가 대신한다 (같은 문장이지만 오류 색)
    expect(w.find('#password-new-message').text()).toBe(RULE)
    expect(w.find('#password-new-message').classes()).toContain('text-error')
    // 새 비밀번호가 비어 있고 확인도 비어 있으면 서로 같다
    expect(w.find('#password-confirm-message').exists()).toBe(false)
    expect(current(w).attributes('aria-invalid')).toBe('true')
    expect(current(w).attributes('aria-describedby')).toBe('password-current-message')
    expect(next(w).attributes('aria-invalid')).toBe('true')
    expect(document.activeElement).toBe(current(w).element)
  })

  it('[2] 오류 칸이 여럿이면 화면 순서(현재 → 새 → 확인)로 첫 오류 칸에 포커스한다', async () => {
    const w = mountCard()
    await fill(w, { cur: 'oldpass1', nw: 'short', conf: 'other' })

    await send(w)

    expect(w.find('#password-new-message').classes()).toContain('text-error')
    expect(w.find('#password-confirm-message').text()).toBe(MISMATCH)
    expect(document.activeElement).toBe(next(w).element)

    await fill(w, { cur: 'oldpass1', nw: 'newpass12', conf: 'other' })
    await send(w)
    expect(document.activeElement).toBe(confirm(w).element)
    expect(changePassword).not.toHaveBeenCalled()
  })

  it('[3] 현재 비밀번호가 비면 「현재 비밀번호를 입력해 주십시오」, 규칙 밖 값(짧은 값)이어도 규칙 문구가 아니다', async () => {
    const w = mountCard()
    await next(w).setValue('newpass12')
    await confirm(w).setValue('newpass12')
    await send(w)
    expect(w.find('#password-current-message').text()).toBe(CURRENT_EMPTY)
    expect(changePassword).not.toHaveBeenCalled()

    // 현재 칸은 규칙을 검사하지 않는다: 3자여도 요청이 간다
    vi.mocked(changePassword).mockResolvedValue(null)
    await current(w).setValue('abc')
    await send(w)
    expect(w.find('#password-current-message').exists()).toBe(false)
    expect(changePassword).toHaveBeenCalledTimes(1)
  })

  it.each([
    ['7자', 'abcde12'],
    ['65자', `${'a'.repeat(64)}1`],
    ['영문 없음', '12345678'],
    ['숫자 없음', 'abcdefgh'],
    ['ASCII 밖(한글)', 'abcd123가'],
  ])('[4] 새 비밀번호 %s → 규칙 문구, 요청 없음', async (_label, value) => {
    vi.mocked(changePassword).mockResolvedValue(null)
    const w = mountCard()

    await filledSend(w, { cur: 'oldpass1', nw: value })

    expect(changePassword).not.toHaveBeenCalled()
    const hint = w.find('#password-new-message')
    expect(hint.text()).toBe(RULE)
    expect(hint.classes()).toContain('text-error')
    expect(next(w).attributes('aria-invalid')).toBe('true')
    expect(document.activeElement).toBe(next(w).element)
  })

  it.each([
    ['8자(경계, 통과)', 'abcdefg1'],
    ['64자(경계, 통과)', `${'a'.repeat(63)}1`],
  ])('[4] 새 비밀번호 %s → 요청 감', async (_label, value) => {
    vi.mocked(changePassword).mockResolvedValue(null)
    const w = mountCard()

    await filledSend(w, { cur: 'oldpass1', nw: value })

    expect(changePassword).toHaveBeenCalledTimes(1)
    expect(next(w).attributes('aria-invalid')).toBe('false')
  })

  it.each([
    ['글자가 다름', 'newpass12', 'newpass13'],
    ['뒤에 공백이 붙음(그대로 비교)', 'newpass12', 'newpass12 '],
    ['앞에 공백이 붙음', 'newpass12', ' newpass12'],
    ['확인이 빔', 'newpass12', ''],
  ])(
    '[5] 확인 칸이 %s → 「비밀번호가 서로 달라요」, 요청 없음, 확인 칸 포커스',
    async (_l, nw, conf) => {
      const w = mountCard()

      await filledSend(w, { nw, conf })

      expect(changePassword).not.toHaveBeenCalled()
      expect(w.find('#password-confirm-message').text()).toBe(MISMATCH)
      expect(confirm(w).attributes('aria-invalid')).toBe('true')
      expect(confirm(w).attributes('aria-describedby')).toBe('password-confirm-message')
      expect(document.activeElement).toBe(confirm(w).element)
    },
  )

  it('[5] 확인 칸을 떠날 때도 검사하고, 새 비밀번호를 고치면 확인 칸 오류를 지운다', async () => {
    const w = mountCard()
    await next(w).setValue('newpass12')
    await confirm(w).setValue('newpass1')
    await confirm(w).trigger('blur')
    expect(w.find('#password-confirm-message').text()).toBe(MISMATCH)

    await next(w).setValue('newpass1')
    expect(w.find('#password-confirm-message').exists()).toBe(false)
    expect(confirm(w).attributes('aria-invalid')).toBe('false')

    // 같아지면 떠나도 오류가 없다
    await confirm(w).trigger('blur')
    expect(w.find('#password-confirm-message').exists()).toBe(false)
  })

  it('[6] 새 비밀번호가 현재와 글자 그대로 같으면 요청 없이 새 칸 아래 「현재 비밀번호와 다른 …」', async () => {
    const w = mountCard()

    await filledSend(w, { cur: 'samepass1', nw: 'samepass1' })

    expect(changePassword).not.toHaveBeenCalled()
    expect(w.find('#password-new-message').text()).toBe(SAME)
    expect(w.find('#password-new-message').classes()).toContain('text-error')
    expect(next(w).attributes('aria-invalid')).toBe('true')
    expect(document.activeElement).toBe(next(w).element)
  })

  it('[6] 대소문자·공백이 다르면 같은 비밀번호로 보지 않는다', async () => {
    vi.mocked(changePassword).mockResolvedValue(null)
    const w = mountCard()

    await filledSend(w, { cur: 'samepass1', nw: 'Samepass1' })

    expect(changePassword).toHaveBeenCalledTimes(1)
  })

  it('[7] 통과하면 changePassword({ currentPassword, newPassword })를 한 번 부르고 가공하지 않으며 확인은 보내지 않는다', async () => {
    vi.mocked(changePassword).mockResolvedValue(null)
    const w = mountCard()

    // 앞뒤 공백이 있는 비밀번호도 그대로 보낸다
    await filledSend(w, { cur: ' old pass1 ', nw: ' new pass12 ' })

    expect(changePassword).toHaveBeenCalledTimes(1)
    expect(changePassword).toHaveBeenCalledWith({
      currentPassword: ' old pass1 ',
      newPassword: ' new pass12 ',
    })
  })

  it('[7] 요청 중에는 「변경」에 로딩과 막힘, 세 칸 읽기 전용이고 연타해도 요청은 한 번이다', async () => {
    const d = deferred()
    vi.mocked(changePassword).mockReturnValue(d.promise)
    const w = mountCard()
    await fill(w)

    await submit(w).trigger('click')
    await submit(w).trigger('click')
    await w.find('form').trigger('submit')
    await flushPromises()

    expect(changePassword).toHaveBeenCalledTimes(1)
    expect(submit(w).classes()).toContain('v-btn--loading')
    expect(submit(w).attributes('disabled')).toBeDefined()
    ;[current, next, confirm].forEach((get) => expect(get(w).attributes('readonly')).toBeDefined())

    d.resolve(null)
    await flushPromises()
    expect(submit(w).classes()).not.toContain('v-btn--loading')
    expect(submit(w).attributes('disabled')).toBeUndefined()
    ;[current, next, confirm].forEach((get) =>
      expect(get(w).attributes('readonly')).toBeUndefined(),
    )
  })

  it('[8] 성공하면 세 칸이 비고 오류가 사라지며 role="status" 성공 문구가 카드 안에 보이고 스토어는 그대로다', async () => {
    vi.mocked(changePassword).mockResolvedValue(null)
    const auth = useAuthStore()
    auth.setLogin({ accessToken: 'access', member: ME })
    const w = mountCard()
    // 먼저 실패해서 오류와 폼 오류를 만들어 둔다
    await filledSend(w, { cur: 'oldpass1', nw: 'short' })
    expect(w.find('#password-new-message').classes()).toContain('text-error')
    vi.mocked(changePassword).mockRejectedValueOnce(new Error('x'))
    await filledSend(w)
    expect(alertText(w).text()).toBe(TRY_LATER)

    await filledSend(w)

    expect([current, next, confirm].map((get) => get(w).element.value)).toEqual(['', '', ''])
    expect(alertText(w).exists()).toBe(false)
    expect(w.find('#password-new-message').classes()).not.toContain('text-error')
    expect(w.findAll('[aria-invalid="true"]')).toHaveLength(0)
    expect(w.find('[role="status"]').text()).toBe(SUCCESS)
    expect(auth.member).toEqual(ME)
    expect(auth.accessToken).toBe('access')
  })

  it('[8] 성공 문구는 다음 입력이 시작되면 사라진다', async () => {
    vi.mocked(changePassword).mockResolvedValue(null)
    const w = mountCard()
    await filledSend(w)
    expect(w.find('[role="status"]').exists()).toBe(true)

    await current(w).setValue('a')

    expect(w.find('[role="status"]').exists()).toBe(false)
  })

  it('[9] 400 INVALID_CURRENT_PASSWORD → 현재 칸 아래 「현재 비밀번호가 맞지 않습니다」, 현재 칸 비움·포커스, 새·확인 유지, 폼 오류 아님', async () => {
    vi.mocked(changePassword).mockRejectedValue(
      new ApiError({
        code: 'INVALID_CURRENT_PASSWORD',
        status: 400,
        message: '서버가 보낸 아무 문구',
      }),
    )
    const w = mountCard()

    await filledSend(w, { cur: 'wrongpass1', nw: 'newpass12' })

    expect(w.find('#password-current-message').text()).toBe(CURRENT_WRONG)
    expect(current(w).attributes('aria-invalid')).toBe('true')
    expect(current(w).attributes('aria-describedby')).toBe('password-current-message')
    expect(current(w).element.value).toBe('')
    expect(document.activeElement).toBe(current(w).element)
    expect(next(w).element.value).toBe('newpass12')
    expect(confirm(w).element.value).toBe('newpass12')
    expect(alertText(w).exists()).toBe(false)
    expect(w.find('[role="status"]').exists()).toBe(false)
    // 현재 칸을 고치면 그 칸 오류가 지워진다
    await current(w).setValue('x')
    expect(w.find('#password-current-message').exists()).toBe(false)
  })

  it('[10] 400 INVALID_INPUT → 서버 message와 상관없이 role="alert" 「입력한 내용을 다시 확인해 주십시오」, 입력 유지', async () => {
    vi.mocked(changePassword).mockRejectedValue(
      new ApiError({ code: 'INVALID_INPUT', status: 400, message: RULE }),
    )
    const w = mountCard()

    await filledSend(w)

    expect(alertText(w).text()).toBe(FORM_INVALID)
    expect(w.findAll('[aria-invalid="true"]')).toHaveLength(0)
    expect([current, next, confirm].map((get) => get(w).element.value)).toEqual([
      'oldpass1',
      'newpass12',
      'newpass12',
    ])
    expect(submit(w).attributes('disabled')).toBeUndefined()
  })

  it.each([
    ['500', new ApiError({ code: 'INTERNAL_ERROR', status: 500 })],
    ['NETWORK_ERROR', new ApiError({ code: 'NETWORK_ERROR', status: 0 })],
    ['UNKNOWN_ERROR', new ApiError({ code: 'UNKNOWN_ERROR', status: 502 })],
    ['400인데 모르는 코드', new ApiError({ code: 'SOMETHING', status: 400 })],
    ['Error 객체', new Error('x')],
  ])(
    '[10] %s → role="alert" 「잠시 후 다시 시도해 주십시오」, 입력 유지, 다시 누를 수 있다',
    async (_l, error) => {
      vi.mocked(changePassword).mockRejectedValueOnce(error).mockResolvedValue(null)
      const w = mountCard()

      await filledSend(w)

      expect(alertText(w).text()).toBe(TRY_LATER)
      expect([current, next, confirm].map((get) => get(w).element.value)).toEqual([
        'oldpass1',
        'newpass12',
        'newpass12',
      ])
      await send(w)
      expect(changePassword).toHaveBeenCalledTimes(2)
      expect(alertText(w).exists()).toBe(false)
    },
  )

  it('[10] 401인데 로그인 상태가 그대로면(재발급 뒤 다시 401) role="alert" 「잠시 후 다시 시도해 주십시오」, 입력 유지', async () => {
    const auth = useAuthStore()
    auth.setLogin({ accessToken: 'access', member: ME })
    vi.mocked(changePassword).mockRejectedValue(new ApiError({ code: 'UNAUTHORIZED', status: 401 }))
    const w = mountCard()

    await filledSend(w)

    expect(alertText(w).text()).toBe(TRY_LATER)
    expect(current(w).element.value).toBe('oldpass1')
    expect(next(w).element.value).toBe('newpass12')
  })

  it('[10] 401과 함께 로그인 상태가 비면(로그인으로 보냄) 문구를 띄우지 않는다', async () => {
    const auth = useAuthStore()
    auth.setLogin({ accessToken: 'access', member: ME })
    vi.mocked(changePassword).mockImplementation(() => {
      // 인터셉터가 재발급에 실패하면 스토어를 비우고 로그인으로 보낸 뒤 401을 던진다
      auth.clear()
      return Promise.reject(new ApiError({ code: 'UNAUTHORIZED', status: 401 }))
    })
    const w = mountCard()

    await filledSend(w)

    expect(alertText(w).exists()).toBe(false)
    expect(w.find('[role="status"]').exists()).toBe(false)
    expect(w.findAll('[aria-invalid="true"]')).toHaveLength(0)
    expect(submit(w).attributes('disabled')).toBeUndefined()
  })

  it('[11] 칸을 고치면 그 칸의 오류만 지워지고 다른 칸 오류는 남는다', async () => {
    const w = mountCard()
    await send(w)
    expect(w.find('#password-current-message').exists()).toBe(true)
    expect(w.find('#password-new-message').classes()).toContain('text-error')

    await current(w).setValue('o')

    expect(w.find('#password-current-message').exists()).toBe(false)
    expect(current(w).attributes('aria-invalid')).toBe('false')
    expect(w.find('#password-new-message').classes()).toContain('text-error')

    await next(w).setValue('n')
    // FR-MYPAGE-01.29: 조건 오류는 아직 안 맞는 동안 남고, 맞게 고치면 사라진다
    expect(w.find('#password-new-message').classes()).toContain('text-error')
    await next(w).setValue('newpass12')
    expect(w.find('#password-new-message').classes()).not.toContain('text-error')
    expect(w.find('#password-new-message').text()).toBe(RULE)
  })
})

// FR-USER-05.12 (디자이너 검수 2차, 시안 377:8813): 내 정보와 같은 표 모양 — 줄마다 왼쪽 이름 칸(label) + 오른쪽 입력 칸
describe('FR-USER-05.12 비밀번호 변경 표 모양', () => {
  afterEach(() => {
    wrapper?.unmount()
    wrapper = undefined
  })

  it('세 칸이 표 줄이고, 줄마다 이름 칸(label for=입력 id)과 입력 칸 · 안내가 한 줄에 있다', () => {
    const w = mountCard()

    const rows = w.findAll('.password-field--row')
    expect(rows).toHaveLength(3)
    expect(rows.map((r) => r.find('.password-field__name').text())).toEqual([
      '현재 비밀번호',
      '새 비밀번호',
      '새 비밀번호 확인',
    ])
    expect(rows.map((r) => r.find('label').attributes('for'))).toEqual([
      'password-current',
      'password-new',
      'password-confirm',
    ])
    expect(rows[1].find('.password-field__value').text()).toContain(RULE)
    // 「변경」 버튼은 표 밖 아래
    expect(rows.some((r) => r.find('button[type="submit"]').exists())).toBe(false)
  })
})

describe('PasswordCard 비밀번호 조건 바로 알림 (FR-MYPAGE-01.29)', () => {
  beforeEach(() => {
    vi.mocked(changePassword).mockReset()
  })
  afterEach(() => {
    wrapper?.unmount()
    wrapper = undefined
  })

  const message = (w) => w.find('#password-new-message')
  const isError = (w) =>
    next(w).attributes('aria-invalid') === 'true' && message(w).classes().includes('text-error')

  it('빈 칸으로 나오면 표시가 없고, 안 맞는 채 나오면 오류, 고치는 중 안 맞으면 유지, 맞거나 비우면 사라진다', async () => {
    const w = mountCard()

    await next(w).trigger('blur')
    expect(isError(w)).toBe(false)

    await next(w).setValue('abc')
    expect(isError(w)).toBe(false)
    await next(w).trigger('blur')
    expect(isError(w)).toBe(true)
    expect(message(w).text()).toBe(RULE)

    await next(w).setValue('abc1')
    expect(isError(w)).toBe(true)
    await next(w).setValue('abcd1234')
    expect(isError(w)).toBe(false)

    await next(w).setValue('abc')
    await next(w).trigger('blur')
    await next(w).setValue('')
    expect(isError(w)).toBe(false)
  })

  it('「현재 비밀번호와 다른…」 오류는 칸에서 나와도 남고, 고치기 시작하면 사라진다', async () => {
    const w = mountCard()
    await filledSend(w, { cur: 'oldpass1', nw: 'oldpass1' })
    expect(message(w).text()).toBe(SAME)

    await next(w).trigger('blur')
    expect(message(w).text()).toBe(SAME)

    await next(w).setValue('old')
    expect(isError(w)).toBe(false)
  })
})
