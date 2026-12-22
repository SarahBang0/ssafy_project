// FR-USER-03.16 (디자인 시안 v2): 우리 회사 · 마이페이지 문구를 하십시오체로 바꿔(…어요 → …습니다, …세요 → …십시오) 기대 글자를 고침. 확인하는 동작은 그대로다.
import { flushPromises, mount } from '@vue/test-utils'
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest'
import { createMemoryHistory, createRouter } from 'vue-router'

import ApiError from '@/api/ApiError'
import { logout } from '@/api/auth'
import { getRejoinDate, withdraw, withdrawWithEmail } from '@/api/members'
import WithdrawCard from '@/components/mypage/WithdrawCard.vue'
import { useAuthStore } from '@/stores/auth'

vi.mock('@/api/members')
vi.mock('@/api/auth')

const ME = {
  id: 1,
  name: '홍길동',
  email: 'hong@example.com',
  role: 'OWNER',
  companyId: 10,
  companyName: '테스트(주)',
}
const CARD_NOTICE = '탈퇴하면 이 계정으로 다시 로그인할 수 없습니다'
// FR-MYPAGE-01.29: 요구사항 변경으로 창 안내가 문단 세 개에서 짧은 문구의 점 목록이 되어 기대 글자 · 선택자를 고침
const DIALOG_NOTICE_1 = '이 계정으로 다시 로그인할 수 없습니다'
const DIALOG_NOTICE_2 = '같은 이메일 재가입: 탈퇴하고 30일 뒤부터'
const DIALOG_NOTICE_3 = '쓴 글과 댓글은 남고, 지울 수 없습니다'
const EMPTY = '비밀번호를 입력해 주십시오'
const WRONG = '현재 비밀번호가 맞지 않습니다'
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

// v-dialog는 body 쪽 오버레이로 옮겨 그려지므로 카드는 문서에 붙이고, 창 안은 document.body에서 찾는다
let wrapper
let router
const mountCard = () => {
  router = createRouter({
    history: createMemoryHistory(),
    routes: [
      { path: '/', component: { render: () => null } },
      { path: '/me', component: { render: () => null } },
    ],
  })
  wrapper = mount(WithdrawCard, {
    attachTo: document.body,
    global: { plugins: [router], stubs: { transition: false } },
  })
  return wrapper
}
const dialog = () => document.body.querySelector('[role="dialog"]')
// jsdom에서는 전환이 꾸며진 것이라 닫혀도 요소가 문서에 남는다. 열려 있는지는 Vuetify의 활성 표시로 본다.
const isOpen = () => Boolean(dialog()?.classList.contains('v-overlay--active'))
const inDialog = (selector) => dialog()?.querySelector(selector)
const field = () => document.body.querySelector('#withdraw-password')
const dialogButton = (text) =>
  [...(dialog()?.querySelectorAll('button') ?? [])].find((b) => b.textContent.trim() === text)
const alertEl = () => inDialog('[role="alert"]')
const openButton = () => wrapper.findAll('button').find((b) => b.text() === '탈퇴하기')

// 전환(transition)은 꾸미지 않고 실제로 돌린다 (꾸미면 Vuetify가 어두운 바탕을 알아보지 못한다).
// 열림 뒤 after-enter에서 칸에 포커스하므로 그 이벤트까지 기다린다.
const open = async () => {
  const entered = () =>
    wrapper.findComponent({ name: 'VDialog' }).emitted('afterEnter')?.length ?? 0
  const before = entered()
  await openButton().trigger('click')
  await vi.waitFor(() => expect(entered()).toBeGreaterThan(before))
  await flushPromises()
}
const type = async (value) => {
  const input = field()
  input.value = value
  input.dispatchEvent(new Event('input', { bubbles: true }))
  await flushPromises()
}
const press = async (text) => {
  dialogButton(text).click()
  await flushPromises()
}
const submitWith = async (value) => {
  await type(value)
  await press('탈퇴')
}
const pressEscape = async () => {
  inDialog('.v-overlay__content').dispatchEvent(
    new KeyboardEvent('keydown', { key: 'Escape', bubbles: true }),
  )
  await flushPromises()
}
const clickScrim = async () => {
  const scrim = document.body.querySelector('.v-overlay__scrim')
  scrim.dispatchEvent(new MouseEvent('mousedown', { bubbles: true }))
  scrim.dispatchEvent(new MouseEvent('mouseup', { bubbles: true }))
  scrim.dispatchEvent(new MouseEvent('click', { bubbles: true }))
  // Vuetify는 창 밖 클릭 처리를 setTimeout 0으로 미룬다
  await new Promise((resolve) => setTimeout(resolve, 0))
  await flushPromises()
}

describe('WithdrawCard 탈퇴 (FR-USER-05.11)', () => {
  beforeEach(() => {
    // jsdom에는 visualViewport가 없다. v-dialog가 열릴 때 위치를 계산하며 쓰므로 빈 구현으로 채운다.
    vi.stubGlobal('visualViewport', {
      width: window.innerWidth,
      height: window.innerHeight,
      offsetLeft: 0,
      offsetTop: 0,
      scale: 1,
      addEventListener() {},
      removeEventListener() {},
    })
    vi.mocked(withdraw).mockReset().mockResolvedValue(null)
    vi.mocked(getRejoinDate).mockReset().mockResolvedValue(null)
    vi.mocked(logout).mockReset().mockResolvedValue(null)
  })
  afterEach(() => {
    wrapper?.unmount()
    wrapper = undefined
    vi.unstubAllGlobals()
  })

  // FR-MYPAGE-01.29: 요구사항 변경(「회색으로 바꾸기」)으로 빨간 테두리 기대를 회색 보조 버튼으로 고침
  it('[1] 카드에 제목·안내 한 줄·회색 보조 버튼 「탈퇴하기」가 있고 창은 닫혀 있으며 요청이 없다', () => {
    const w = mountCard()

    expect(w.find('h2').text()).toBe('회원 탈퇴')
    expect(w.find('p').text()).toBe(CARD_NOTICE)
    const button = openButton()
    expect(button.classes()).toContain('v-btn--variant-outlined')
    expect(button.classes()).toContain('text-grey-darken-4')
    expect(dialog()).toBeNull()
    expect(withdraw).not.toHaveBeenCalled()
  })

  it('[FR-MYPAGE-01.29] 「탈퇴하기」는 빨간색이 아니고, 확인 창의 「탈퇴」는 빨간 채움 그대로다', async () => {
    mountCard()
    expect(openButton().classes()).not.toContain('text-error')

    await open()

    expect([...dialogButton('탈퇴').classList]).toEqual(
      expect.arrayContaining(['bg-error', 'v-btn--variant-flat']),
    )
  })

  it('[1] 「탈퇴하기」를 누르면 확인 창이 열리지만 요청은 없다', async () => {
    mountCard()

    await open()

    expect(isOpen()).toBe(true)
    expect(dialog().getAttribute('aria-modal')).toBe('true')
    expect(withdraw).not.toHaveBeenCalled()
  })

  it('[2] 창에 제목·안내 세 줄·password 칸(라벨·autocomplete)·「취소」·「탈퇴」가 있고 제목이 창 이름이다', async () => {
    mountCard()

    await open()

    const title = inDialog('h2')
    expect(title.textContent).toBe('회원 탈퇴')
    expect(dialog().getAttribute('aria-labelledby')).toBe(title.id)
    const lines = [...dialog().querySelectorAll('form li')].map((li) => li.textContent)
    // FR-BOARD-01.9 수용 기준 8번으로 글 안내 한 줄이 늘었다 (기준 변경)
    expect(lines).toEqual([DIALOG_NOTICE_1, DIALOG_NOTICE_2, DIALOG_NOTICE_3])
    expect(dialog().querySelectorAll('input')).toHaveLength(1)
    expect(field().getAttribute('type')).toBe('password')
    expect(field().getAttribute('autocomplete')).toBe('current-password')
    expect(inDialog('label[for="withdraw-password"]').textContent).toBe('비밀번호')
    expect(dialogButton('취소')).toBeTruthy()
    expect(dialogButton('탈퇴').getAttribute('type')).toBe('submit')
  })

  it('[2] 창이 열리면 비밀번호 칸에 포커스한다', async () => {
    mountCard()

    await open()

    expect(document.activeElement).toBe(field())
  })

  it('[3] 「취소」는 창을 닫고 요청이 없으며, 다시 열면 칸이 비어 있고 오류도 없다', async () => {
    mountCard()
    await open()
    await press('탈퇴') // 빈 값 오류를 만들어 두고
    await type('typed1')

    await press('취소')

    expect(isOpen()).toBe(false)
    expect(withdraw).not.toHaveBeenCalled()
    await open()
    expect(field().value).toBe('')
    expect(inDialog('#withdraw-password-message')).toBeNull()
  })

  it('[3] Esc는 창을 닫고 칸을 비우며 요청이 없다', async () => {
    mountCard()
    await open()
    await type('typed1')

    await pressEscape()

    expect(isOpen()).toBe(false)
    expect(withdraw).not.toHaveBeenCalled()
    await open()
    expect(field().value).toBe('')
  })

  it('[3] 창 밖(어두운 바탕) 클릭은 창을 닫고 칸을 비우며 요청이 없다', async () => {
    mountCard()
    await open()
    await type('typed1')

    await clickScrim()

    expect(isOpen()).toBe(false)
    expect(withdraw).not.toHaveBeenCalled()
    await open()
    expect(field().value).toBe('')
  })

  it('[4] 비밀번호가 비면 요청 없이 칸 아래 안내, aria-invalid·aria-describedby 연결, 칸에 포커스한다', async () => {
    mountCard()
    await open()
    inDialog('.v-overlay__content').focus()

    await press('탈퇴')

    expect(withdraw).not.toHaveBeenCalled()
    const message = inDialog('#withdraw-password-message')
    expect(message.textContent).toBe(EMPTY)
    expect(field().getAttribute('aria-invalid')).toBe('true')
    expect(field().getAttribute('aria-describedby')).toBe('withdraw-password-message')
    expect(document.activeElement).toBe(field())
  })

  it('[4] 칸에 다시 입력하면 칸 아래 안내가 사라진다', async () => {
    mountCard()
    await open()
    await press('탈퇴')

    await type('a')

    expect(inDialog('#withdraw-password-message')).toBeNull()
    expect(field().getAttribute('aria-invalid')).toBe('false')
  })

  it('[5] 「탈퇴」는 withdraw를 한 번, 비밀번호를 가공하지 않고(앞뒤 공백·규칙 위반 그대로) 부른다', async () => {
    mountCard()
    await open()

    await submitWith('  a 1  ')

    expect(withdraw).toHaveBeenCalledTimes(1)
    expect(withdraw).toHaveBeenCalledWith('  a 1  ')
  })

  it('[5] 요청 중에는 「탈퇴」 로딩·막힘, 칸 읽기 전용, 「취소」 막힘이고 창은 닫히지 않는다', async () => {
    const pending = deferred()
    vi.mocked(withdraw).mockReturnValue(pending.promise)
    mountCard()
    await open()

    await submitWith('secret12')

    expect(dialogButton('탈퇴').classList.contains('v-btn--loading')).toBe(true)
    expect(dialogButton('탈퇴').disabled).toBe(true)
    expect(dialogButton('취소').disabled).toBe(true)
    expect(field().hasAttribute('readonly')).toBe(true)
    await pressEscape()
    expect(isOpen()).toBe(true)
    await clickScrim()
    expect(isOpen()).toBe(true)
    expect(field().value).toBe('secret12')
    pending.resolve(null)
    await flushPromises()
  })

  it('[5] 요청 중 Enter·버튼을 여러 번 눌러도 요청은 한 번이다', async () => {
    const pending = deferred()
    vi.mocked(withdraw).mockReturnValue(pending.promise)
    mountCard()
    await open()
    await type('secret12')

    const form = inDialog('form')
    form.dispatchEvent(new Event('submit', { bubbles: true, cancelable: true }))
    form.dispatchEvent(new Event('submit', { bubbles: true, cancelable: true }))
    dialogButton('탈퇴').click()
    await flushPromises()

    expect(withdraw).toHaveBeenCalledTimes(1)
    pending.resolve(null)
    await flushPromises()
  })

  it('[6] 400 INVALID_CURRENT_PASSWORD(서버 문구가 달라도 code로): 창 유지, 칸 아래 안내, 칸을 비우고 포커스, 로그인 유지', async () => {
    const auth = useAuthStore()
    auth.setLogin({ accessToken: 'access', member: ME })
    vi.mocked(withdraw).mockRejectedValue(
      new ApiError({ code: 'INVALID_CURRENT_PASSWORD', message: '다른 서버 문구', status: 400 }),
    )
    mountCard()
    await open()
    inDialog('.v-overlay__content').focus()

    await submitWith('wrongpass1')

    expect(isOpen()).toBe(true)
    const message = inDialog('#withdraw-password-message')
    expect(message.textContent).toBe(WRONG)
    expect(message.classList.contains('text-error')).toBe(true)
    expect(field().getAttribute('aria-invalid')).toBe('true')
    expect(field().getAttribute('aria-describedby')).toBe('withdraw-password-message')
    expect(field().value).toBe('')
    expect(document.activeElement).toBe(field())
    expect(alertEl()).toBeNull()
    expect(auth.isLoggedIn).toBe(true)
    expect(auth.member).toEqual(ME)
    expect(logout).not.toHaveBeenCalled()
    // 로딩은 풀려 다시 시도할 수 있다
    expect(dialogButton('탈퇴').disabled).toBe(false)
    expect(field().hasAttribute('readonly')).toBe(false)
  })

  it('[6] 400 INVALID_INPUT은 「잠시 후」가 아니라 폼 오류 「입력한 내용을 다시 확인해 주십시오」로 보인다', async () => {
    vi.mocked(withdraw).mockRejectedValue(new ApiError({ code: 'INVALID_INPUT', status: 400 }))
    mountCard()
    await open()

    await submitWith('secret12')

    expect(alertEl().textContent.trim()).toBe(FORM_INVALID)
    expect(isOpen()).toBe(true)
  })

  it.each([
    ['500', new ApiError({ code: 'INTERNAL_SERVER_ERROR', status: 500 })],
    ['네트워크', new ApiError({ code: 'NETWORK_ERROR', message: '네트워크' })],
    ['UNKNOWN_ERROR', new ApiError({ code: 'UNKNOWN_ERROR', status: 500 })],
  ])('[7] %s 실패는 창 안 폼 오류(role=alert), 창·로그인 유지', async (_label, error) => {
    const auth = useAuthStore()
    auth.setLogin({ accessToken: 'access', member: ME })
    vi.mocked(withdraw).mockRejectedValue(error)
    mountCard()
    await open()

    await submitWith('secret12')

    expect(alertEl().textContent.trim()).toBe(TRY_LATER)
    expect(isOpen()).toBe(true)
    expect(auth.isLoggedIn).toBe(true)
    expect(inDialog('#withdraw-password-message')).toBeNull()
    expect(logout).not.toHaveBeenCalled()
  })

  it('[7] 다시 누르면 이전 폼 오류는 지워지고 다시 요청한다', async () => {
    vi.mocked(withdraw).mockRejectedValueOnce(new ApiError({ code: 'X', status: 500 }))
    mountCard()
    await open()
    await submitWith('secret12')
    expect(alertEl()).not.toBeNull()
    const pending = deferred()
    vi.mocked(withdraw).mockReturnValue(pending.promise)

    await press('탈퇴')

    expect(alertEl()).toBeNull()
    expect(withdraw).toHaveBeenCalledTimes(2)
    pending.resolve(null)
    await flushPromises()
  })

  it('[7] 로그인 상태가 그대로인 401(재발급 뒤 다시 401)은 「잠시 후」로 보인다', async () => {
    const auth = useAuthStore()
    auth.setLogin({ accessToken: 'access', member: ME })
    vi.mocked(withdraw).mockRejectedValue(new ApiError({ code: 'UNAUTHORIZED', status: 401 }))
    mountCard()
    await open()

    await submitWith('secret12')

    expect(alertEl().textContent.trim()).toBe(TRY_LATER)
    expect(isOpen()).toBe(true)
  })

  it('[7] 로그인 상태가 빈 401(인터셉터가 로그인으로 보냄)은 문구를 띄우지 않는다', async () => {
    const auth = useAuthStore()
    expect(auth.isLoggedIn).toBe(false)
    vi.mocked(withdraw).mockRejectedValue(new ApiError({ code: 'UNAUTHORIZED', status: 401 }))
    mountCard()
    await open()

    await submitWith('secret12')

    expect(alertEl()).toBeNull()
    expect(inDialog('#withdraw-password-message')).toBeNull()
  })

  it('[8] 성공하면 스토어가 비로그인(Access·member 비움)이 되고 logout API는 부르지 않는다', async () => {
    const auth = useAuthStore()
    auth.setLogin({ accessToken: 'access', member: ME })
    mountCard()
    await open()

    await submitWith('secret12')

    expect(withdraw).toHaveBeenCalledTimes(1)
    expect(auth.accessToken).toBeNull()
    expect(auth.member).toBeNull()
    expect(auth.isLoggedIn).toBe(false)
    expect(logout).not.toHaveBeenCalled()
  })

  it('[9] 성공하면 창이 「탈퇴했습니다」(role=status)와 「홈으로」로 바뀌고 칸·「취소」·「탈퇴」는 사라지며 포커스가 「홈으로」로 간다', async () => {
    mountCard()
    await open()

    await submitWith('secret12')

    expect(isOpen()).toBe(true)
    const status = inDialog('[role="status"]')
    expect(status.textContent.trim()).toBe('탈퇴했습니다')
    expect(dialog().getAttribute('aria-labelledby')).toBe(status.id)
    expect(dialogButton('홈으로')).toBeTruthy()
    expect(field()).toBeNull()
    expect(dialogButton('취소')).toBeUndefined()
    expect(dialogButton('탈퇴')).toBeUndefined()
    expect(document.activeElement).toBe(dialogButton('홈으로'))
  })

  it('[9] 완료 상태에서는 Esc·창 밖 클릭으로 닫히지 않는다', async () => {
    mountCard()
    await open()
    await submitWith('secret12')

    await pressEscape()
    await clickScrim()

    expect(isOpen()).toBe(true)
    expect(dialogButton('홈으로')).toBeTruthy()
  })

  it("[9] 「홈으로」는 router.replace('/')로 홈으로 가고 뒤로 가기 기록에 /me를 남기지 않는다", async () => {
    mountCard()
    await router.push('/me')
    const replace = vi.spyOn(router, 'replace')
    await open()
    await submitWith('secret12')

    await press('홈으로')

    expect(replace).toHaveBeenCalledTimes(1)
    expect(replace).toHaveBeenCalledWith('/')
    await vi.waitFor(() => expect(router.currentRoute.value.path).toBe('/'))
  })
})

// FR-USER-09.7 탈퇴 창과 완료 화면의 다시 가입할 수 있는 날짜 안내
const dateNotice = (text) => `같은 이메일 재가입: ${text}부터`
const THIRTY_DAYS = DIALOG_NOTICE_2
// 창 안내의 두 번째 줄 / 완료 상태의 안내 줄
const noticeLine = () => dialog()?.querySelectorAll('form li')[1]?.textContent
const doneNotice = () => inDialog('[role="status"] + p')?.textContent

describe('WithdrawCard 다시 가입할 수 있는 날짜 (FR-USER-09.7)', () => {
  beforeEach(() => {
    vi.stubGlobal('visualViewport', {
      width: window.innerWidth,
      height: window.innerHeight,
      offsetLeft: 0,
      offsetTop: 0,
      scale: 1,
      addEventListener() {},
      removeEventListener() {},
    })
    vi.mocked(withdraw).mockReset().mockResolvedValue(null)
    vi.mocked(getRejoinDate).mockReset().mockResolvedValue(null)
    vi.mocked(logout).mockReset().mockResolvedValue(null)
  })
  afterEach(() => {
    wrapper?.unmount()
    wrapper = undefined
    vi.unstubAllGlobals()
  })

  it.each([
    ['2027-01-02', '2027년 1월 2일'],
    ['2027-10-09', '2027년 10월 9일'],
    ['2028-02-29', '2028년 2월 29일'],
  ])(
    '[10] 창을 열면 getRejoinDate를 한 번 부르고 %s → 「%s부터 …」 안내가 된다',
    async (value, text) => {
      vi.mocked(getRejoinDate).mockResolvedValue(value)
      mountCard()

      await open()

      expect(getRejoinDate).toHaveBeenCalledTimes(1)
      expect(noticeLine()).toBe(dateNotice(text))
      expect(withdraw).not.toHaveBeenCalled()
    },
  )

  it('[11] 카드를 그리거나 화면에 들어올 때는 조회하지 않고 카드 본문은 그대로다', () => {
    const w = mountCard()

    expect(getRejoinDate).not.toHaveBeenCalled()
    expect(w.find('p').text()).toBe(CARD_NOTICE)
  })

  it('[12] 응답 전에는 「30일 뒤」 안내이고, 조회 중에도 「탈퇴」를 누르면 탈퇴한다', async () => {
    const pending = deferred()
    vi.mocked(getRejoinDate).mockReturnValue(pending.promise)
    mountCard()

    await open()

    expect(noticeLine()).toBe(THIRTY_DAYS)
    expect(alertEl()).toBeNull()
    expect(field().hasAttribute('readonly')).toBe(false)
    expect(dialogButton('탈퇴').disabled).toBe(false)
    await submitWith('secret12')
    expect(withdraw).toHaveBeenCalledTimes(1)
    expect(withdraw).toHaveBeenCalledWith('secret12')
    pending.resolve('2027-01-02')
    await flushPromises()
  })

  it.each([
    ['500', new ApiError({ code: 'INTERNAL_SERVER_ERROR', status: 500 })],
    ['네트워크', new ApiError({ code: 'NETWORK_ERROR', message: '네트워크' })],
  ])(
    '[13] 조회가 %s로 실패하면 「30일 뒤」 안내이고 오류 문구 없이 탈퇴할 수 있다',
    async (_label, error) => {
      vi.mocked(getRejoinDate).mockRejectedValue(error)
      mountCard()

      await open()

      expect(noticeLine()).toBe(THIRTY_DAYS)
      expect(alertEl()).toBeNull()
      expect(inDialog('#withdraw-password-message')).toBeNull()
      await submitWith('secret12')
      expect(withdraw).toHaveBeenCalledTimes(1)
    },
  )

  it.each([
    ['null', null],
    ['undefined', undefined],
    ['빈 글자', ''],
    ['0이 빠진 날짜', '2027-1-2'],
    ['앞 공백', ' 2027-01-02'],
    ['월이 13', '2027-13-40'],
    ['월이 00', '2027-00-10'],
    ['숫자', 20270102],
    ['객체', { rejoinableOn: '2027-01-02' }],
  ])('[14] 날짜가 아닌 값(%s)이 오면 「30일 뒤」 안내다', async (_label, value) => {
    vi.mocked(getRejoinDate).mockResolvedValue(value)
    mountCard()

    await open()

    expect(noticeLine()).toBe(THIRTY_DAYS)
    expect(alertEl()).toBeNull()
  })

  it('[15] 조회가 401이고 로그인 상태가 비면(인터셉터가 로그인으로 보냄) 아무 문구도 띄우지 않는다', async () => {
    const auth = useAuthStore()
    expect(auth.isLoggedIn).toBe(false)
    vi.mocked(getRejoinDate).mockRejectedValue(new ApiError({ code: 'UNAUTHORIZED', status: 401 }))
    mountCard()

    await open()

    expect(noticeLine()).toBe(THIRTY_DAYS)
    expect(alertEl()).toBeNull()
    expect(inDialog('#withdraw-password-message')).toBeNull()
  })

  it('[15] 조회가 401이고 로그인 상태가 그대로여도 일반 실패와 같이 「30일 뒤」 안내이고 오류 문구는 없다', async () => {
    const auth = useAuthStore()
    auth.setLogin({ accessToken: 'access', member: ME })
    vi.mocked(getRejoinDate).mockRejectedValue(new ApiError({ code: 'UNAUTHORIZED', status: 401 }))
    mountCard()

    await open()

    expect(noticeLine()).toBe(THIRTY_DAYS)
    expect(alertEl()).toBeNull()
    expect(auth.isLoggedIn).toBe(true)
  })

  it('[16] 창을 닫았다 다시 열 때마다 다시 조회하고 새 날짜로 바뀐다', async () => {
    vi.mocked(getRejoinDate).mockResolvedValueOnce('2027-01-02').mockResolvedValueOnce('2027-01-03')
    mountCard()
    await open()
    expect(noticeLine()).toBe(dateNotice('2027년 1월 2일'))
    await press('취소')

    await open()

    expect(getRejoinDate).toHaveBeenCalledTimes(2)
    expect(noticeLine()).toBe(dateNotice('2027년 1월 3일'))
  })

  it('[16] 다시 열면 앞 조회 결과는 지워져 새 응답 전에는 「30일 뒤」 안내다', async () => {
    vi.mocked(getRejoinDate).mockResolvedValueOnce('2027-01-02')
    mountCard()
    await open()
    await press('취소')
    vi.mocked(getRejoinDate).mockReturnValue(deferred().promise)

    await open()

    expect(noticeLine()).toBe(THIRTY_DAYS)
  })

  it('[17] 창을 닫은 뒤 늦게 온 응답은 창의 안내를 바꾸지 않는다', async () => {
    const first = deferred()
    vi.mocked(getRejoinDate).mockReturnValue(first.promise)
    mountCard()
    await open()
    await press('취소')

    first.resolve('2027-01-02')
    await flushPromises()

    expect(noticeLine()).toBe(THIRTY_DAYS)
  })

  it('[17] 다시 연 창에는 앞에서 연 창의 늦은 응답이 아니라 새 조회의 응답만 쓴다', async () => {
    const first = deferred()
    const second = deferred()
    vi.mocked(getRejoinDate).mockReturnValueOnce(first.promise).mockReturnValueOnce(second.promise)
    mountCard()
    await open()
    await press('취소')
    await open()

    first.resolve('2027-01-02')
    await flushPromises()
    expect(noticeLine()).toBe(THIRTY_DAYS)
    second.resolve('2027-01-03')
    await flushPromises()

    expect(noticeLine()).toBe(dateNotice('2027년 1월 3일'))
  })

  it('[17] 완료 상태가 된 뒤 늦게 온 조회 응답은 완료 안내를 바꾸지 않는다', async () => {
    const lookup = deferred()
    vi.mocked(getRejoinDate).mockReturnValue(lookup.promise)
    vi.mocked(withdraw).mockResolvedValue('2027-01-02')
    mountCard()
    await open()
    await submitWith('secret12')
    expect(doneNotice()).toBe(dateNotice('2027년 1월 2일'))

    lookup.resolve('2030-05-06')
    await flushPromises()

    expect(doneNotice()).toBe(dateNotice('2027년 1월 2일'))
  })

  it('[18] 탈퇴하면 「탈퇴했습니다」 아래에 탈퇴 응답의 날짜로 안내한다 (창을 열 때 조회한 날짜가 아니다)', async () => {
    vi.mocked(getRejoinDate).mockResolvedValue('2027-01-02')
    vi.mocked(withdraw).mockResolvedValue('2027-01-03')
    mountCard()
    await open()

    await submitWith('secret12')

    expect(inDialog('[role="status"]').textContent.trim()).toBe('탈퇴했습니다')
    expect(doneNotice()).toBe(dateNotice('2027년 1월 3일'))
    expect(inDialog('[aria-live]')).toBeNull()
  })

  it.each([
    ['null', null],
    ['undefined', undefined],
    ['0이 빠진 날짜', '2027-1-2'],
  ])(
    '[18] 탈퇴 응답의 날짜가 %s이면 조회한 날짜가 있어도 완료 안내는 「30일 뒤」다',
    async (_label, value) => {
      vi.mocked(getRejoinDate).mockResolvedValue('2027-01-02')
      vi.mocked(withdraw).mockResolvedValue(value)
      mountCard()
      await open()

      await submitWith('secret12')

      expect(doneNotice()).toBe(THIRTY_DAYS)
    },
  )

  it('[19] 안내 줄에 aria-live를 두지 않는다 (날짜로 바뀌어도 따로 알리지 않음)', async () => {
    vi.mocked(getRejoinDate).mockResolvedValue('2027-01-02')
    mountCard()

    await open()

    expect(noticeLine().length).toBeGreaterThan(0)
    expect(dialog().querySelector('form li:nth-of-type(2)').closest('[aria-live]')).toBeNull()
    expect(dialog().querySelector('[aria-live]')).toBeNull()
  })

  // 정한 것 17번 (#578 리뷰): 늦은 조회가 401 → 재발급 실패로 완료 화면에서 로그인으로 보내지 않게 한다
  const lookupSignal = () => vi.mocked(getRejoinDate).mock.calls[0]?.[0]?.signal

  it('[20] 조회 중에 「탈퇴」를 누르면 탈퇴 요청을 보내기 전에 그 조회를 취소한다', async () => {
    vi.mocked(getRejoinDate).mockReturnValue(deferred().promise)
    let abortedAtWithdraw
    vi.mocked(withdraw).mockImplementation(async () => {
      abortedAtWithdraw = lookupSignal()?.aborted
      return '2027-01-02'
    })
    mountCard()
    await open()
    expect(lookupSignal()).toBeInstanceOf(AbortSignal)
    expect(lookupSignal().aborted).toBe(false)

    await submitWith('secret12')

    expect(withdraw).toHaveBeenCalledTimes(1)
    expect(abortedAtWithdraw).toBe(true)
  })

  it('[20] 조회 중에 닫았다 다시 열어 「탈퇴」를 누르면 탈퇴 요청 전에 첫 조회도 취소돼 있다 (#583 리뷰)', async () => {
    vi.mocked(getRejoinDate).mockReturnValue(deferred().promise)
    const signalAt = (i) => vi.mocked(getRejoinDate).mock.calls[i]?.[0]?.signal
    let abortedAtWithdraw
    vi.mocked(withdraw).mockImplementation(async () => {
      abortedAtWithdraw = [signalAt(0)?.aborted, signalAt(1)?.aborted]
      return '2027-01-02'
    })
    mountCard()
    await open()
    await press('취소')
    await open()
    expect(getRejoinDate).toHaveBeenCalledTimes(2)

    await submitWith('secret12')

    expect(withdraw).toHaveBeenCalledTimes(1)
    expect(abortedAtWithdraw).toEqual([true, true])
  })

  it('[20] 비밀번호가 비어 요청을 보내지 않으면 조회를 취소하지 않는다', async () => {
    vi.mocked(getRejoinDate).mockReturnValue(deferred().promise)
    mountCard()
    await open()

    await press('탈퇴')

    expect(withdraw).not.toHaveBeenCalled()
    expect(lookupSignal().aborted).toBe(false)
  })

  it('[20] 취소한 조회가 실패로 끝나도 문구가 없고, 탈퇴가 실패해도 그 창에서 다시 조회하지 않는다', async () => {
    const lookup = deferred()
    vi.mocked(getRejoinDate).mockReturnValue(lookup.promise)
    vi.mocked(withdraw).mockRejectedValue(
      new ApiError({ code: 'INVALID_CURRENT_PASSWORD', status: 400 }),
    )
    mountCard()
    await open()

    await submitWith('wrong123')
    lookup.reject(new ApiError({ code: 'NETWORK_ERROR', message: '취소됨' }))
    await flushPromises()

    expect(lookupSignal().aborted).toBe(true)
    expect(noticeLine()).toBe(THIRTY_DAYS)
    expect(alertEl()).toBeNull()
    expect(inDialog('#withdraw-password-message').textContent.trim()).toBe(WRONG)
    expect(getRejoinDate).toHaveBeenCalledTimes(1)
  })

  it('[20] 날짜를 이미 받은 뒤 탈퇴가 실패하면 받은 날짜 안내가 그대로다', async () => {
    vi.mocked(getRejoinDate).mockResolvedValue('2027-01-02')
    vi.mocked(withdraw).mockRejectedValue(new ApiError({ code: 'X', status: 500 }))
    mountCard()
    await open()

    await submitWith('secret12')

    expect(noticeLine()).toBe(dateNotice('2027년 1월 2일'))
    expect(getRejoinDate).toHaveBeenCalledTimes(1)
  })
})

describe('WithdrawCard 구성원 있는 대표 (FR-USER-07.9)', () => {
  const OWNER_HAS_MEMBERS = '구성원이 있는 대표는 탈퇴할 수 없습니다'
  const OWNER_HAS_MEMBERS_NEXT = '구성원이 모두 탈퇴한 뒤에 다시 시도해 주십시오'
  const ownerHasMembers = () =>
    new ApiError({
      code: 'OWNER_HAS_MEMBERS',
      message: '구성원이 있는 대표는 탈퇴할 수 없어요',
      status: 409,
    })

  beforeEach(() => {
    vi.stubGlobal('visualViewport', {
      width: window.innerWidth,
      height: window.innerHeight,
      offsetLeft: 0,
      offsetTop: 0,
      scale: 1,
      addEventListener() {},
      removeEventListener() {},
    })
    vi.mocked(withdraw).mockReset()
    vi.mocked(withdrawWithEmail).mockReset()
    vi.mocked(getRejoinDate).mockReset().mockResolvedValue(null)
    vi.mocked(logout).mockReset().mockResolvedValue(null)
  })
  afterEach(() => {
    wrapper?.unmount()
    wrapper = undefined
    vi.unstubAllGlobals()
  })

  it('409 OWNER_HAS_MEMBERS면 창 안 폼 오류에 이유와 다음에 할 일 두 줄, 창·로그인·입력 유지', async () => {
    const auth = useAuthStore()
    auth.setLogin({ accessToken: 'access', member: ME })
    vi.mocked(withdraw).mockRejectedValue(ownerHasMembers())
    mountCard()
    await open()

    await submitWith('secret12')

    expect(alertEl().textContent).toContain(OWNER_HAS_MEMBERS)
    expect(alertEl().textContent).toContain(OWNER_HAS_MEMBERS_NEXT)
    expect(alertEl().textContent).not.toContain('없어요')
    expect(isOpen()).toBe(true)
    expect(auth.isLoggedIn).toBe(true)
    expect(field().value).toBe('secret12')
    expect(inDialog('#withdraw-password-message')).toBeNull()
  })

  it('이메일로 확인하는 회원(비밀번호 없음)도 같은 두 줄이다', async () => {
    vi.mocked(withdrawWithEmail).mockRejectedValue(ownerHasMembers())
    router = createRouter({
      history: createMemoryHistory(),
      routes: [{ path: '/', component: { render: () => null } }],
    })
    wrapper = mount(WithdrawCard, {
      props: { hasPassword: false },
      attachTo: document.body,
      global: { plugins: [router], stubs: { transition: false } },
    })
    await open()
    const input = document.body.querySelector('#withdraw-email')
    input.value = 'hong@example.com'
    input.dispatchEvent(new Event('input', { bubbles: true }))
    await flushPromises()

    await press('탈퇴')

    expect(withdrawWithEmail).toHaveBeenCalledWith('hong@example.com')
    expect(alertEl().textContent).toContain(OWNER_HAS_MEMBERS)
    expect(alertEl().textContent).toContain(OWNER_HAS_MEMBERS_NEXT)
  })

  it('code가 다른 409는 지금처럼 「잠시 후」 한 줄이다', async () => {
    vi.mocked(withdraw).mockRejectedValue(new ApiError({ code: 'CONFLICT', status: 409 }))
    mountCard()
    await open()

    await submitWith('secret12')

    expect(alertEl().textContent.trim()).toBe(TRY_LATER)
  })

  it('[FR-MYPAGE-01.29] 안내는 점 목록 하나의 세 줄이고 날짜를 알면 둘째 줄에 넣는다', async () => {
    vi.mocked(getRejoinDate).mockResolvedValue('2027-01-21')
    mountCard()

    await open()

    expect(dialog().querySelectorAll('form ul')).toHaveLength(1)
    expect([...dialog().querySelectorAll('form ul > li')].map((li) => li.textContent)).toEqual([
      DIALOG_NOTICE_1,
      '같은 이메일 재가입: 2027년 1월 21일부터',
      DIALOG_NOTICE_3,
    ])
  })

  it('[FR-MYPAGE-01.29] 탈퇴가 끝난 뒤 안내는 목록이 아닌 한 줄이다', async () => {
    vi.mocked(withdraw).mockResolvedValue('2027-01-21')
    mountCard()
    await open()

    await submitWith('secret12')

    expect(doneNotice()).toBe('같은 이메일 재가입: 2027년 1월 21일부터')
    expect(dialog().querySelector('ul')).toBeNull()
  })
})
