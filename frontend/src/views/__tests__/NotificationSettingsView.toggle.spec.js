import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest'
import { flushPromises, mount } from '@vue/test-utils'
import { createMemoryHistory, createRouter } from 'vue-router'

import ApiError from '@/api/ApiError'
import http from '@/api/http'
import { useAuthStore } from '@/stores/auth'
import NotificationSettingsView from '@/views/NotificationSettingsView.vue'

// FR-NOTI-04.6 알림 종류 켜기·끄기
vi.mock('@/api/http', () => ({ default: { get: vi.fn(), put: vi.fn() } }))

const get = vi.mocked(http.get)
const put = vi.mocked(http.put)

const ORDER = [
  'PRE_SPEC_BID_OPENED',
  'WATCH_DEADLINE',
  'WATCH_CHANGED',
  'WATCH_CANCELED',
  'COMMENT_NEW',
  'MATCH_NEW',
]
const REVISIT = '다시 켜면 아직 조건에 맞는 공고는 다음 확인 때 알림이 올 수 있습니다'
const FAILED = '설정을 바꾸지 못했습니다'
const settings = (off = []) => ({
  items: ORDER.map((type) => ({ type, enabled: !off.includes(type) })),
})

let mounted = []
async function mountView(off = []) {
  get.mockResolvedValue(settings(off))
  useAuthStore().setLogin({ accessToken: 'a', member: { name: '홍길동', companyName: '회사' } })
  const router = createRouter({
    history: createMemoryHistory(),
    routes: [{ path: '/me/notifications/settings', component: NotificationSettingsView }],
  })
  await router.push('/me/notifications/settings')
  const wrapper = mount(NotificationSettingsView, {
    attachTo: document.body,
    global: { plugins: [router] },
  })
  mounted.push(wrapper)
  await flushPromises()
  return wrapper
}
const row = (wrapper, type) => wrapper.find(`[data-type="${type}"]`)
const input = (wrapper, type) => row(wrapper, type).find('input')
async function press(wrapper, type) {
  await input(wrapper, type).trigger('click')
  await flushPromises()
}
function deferred() {
  let resolve
  let reject
  const promise = new Promise((res, rej) => {
    resolve = res
    reject = rej
  })
  return { promise, resolve, reject }
}

// jsdom은 disabled가 된 요소의 초점을 놓지 않아서, 브라우저처럼 activeElement가 body가 된 척한다. el.focus()가 불리면 다시 el로 돌아온다
function dropFocus(el) {
  const real = Object.getOwnPropertyDescriptor(Document.prototype, 'activeElement').get
  let dropped = true
  Object.defineProperty(document, 'activeElement', {
    configurable: true,
    get: () => (dropped ? document.body : real.call(document)),
  })
  const focus = vi.spyOn(el, 'focus').mockImplementation(() => {
    dropped = false
  })
  expect(document.activeElement).toBe(document.body)
  return () => {
    delete document.activeElement
    focus.mockRestore()
  }
}

describe('FR-NOTI-04.6 알림 종류 켜기·끄기', () => {
  beforeEach(() => {
    get.mockReset()
    put.mockReset()
  })
  afterEach(() => {
    mounted.forEach((w) => w.unmount())
    mounted = []
  })

  it.each(['PRE_SPEC_BID_OPENED', 'WATCH_DEADLINE', 'WATCH_CHANGED', 'WATCH_CANCELED'])(
    '꺼진 %s를 켜면 다시 켤 때 안내가 그 줄 아래에 뜬다',
    async (type) => {
      put.mockResolvedValue({ type, enabled: true })
      const wrapper = await mountView([type])

      await press(wrapper, type)

      expect(put).toHaveBeenCalledWith(`/notifications/settings/${type}`, { enabled: true })
      expect(input(wrapper, type).element.checked).toBe(true)
      expect(row(wrapper, type).text()).toContain(REVISIT)
    },
  )

  it('켜진 것을 끄면 안내가 없다', async () => {
    put.mockResolvedValue({ type: 'WATCH_CHANGED', enabled: false })
    const wrapper = await mountView()

    await press(wrapper, 'WATCH_CHANGED')

    expect(wrapper.text()).not.toContain(REVISIT)
    expect(wrapper.text()).not.toContain(FAILED)
  })

  it.each(['COMMENT_NEW', 'MATCH_NEW'])('꺼진 %s를 켜도 안내가 없다', async (type) => {
    put.mockResolvedValue({ type, enabled: true })
    const wrapper = await mountView([type])

    await press(wrapper, type)

    expect(input(wrapper, type).element.checked).toBe(true)
    expect(wrapper.text()).not.toContain(REVISIT)
  })

  it('켜다 500이면 안내 없이 실패 문구가 뜨고 원래 값(꺼짐)으로 되돌아간다, 서버 message는 안 보인다', async () => {
    put.mockRejectedValue(new ApiError({ code: 'X', message: 'bad type', status: 500 }))
    const wrapper = await mountView(['WATCH_DEADLINE'])

    await press(wrapper, 'WATCH_DEADLINE')

    expect(input(wrapper, 'WATCH_DEADLINE').element.checked).toBe(false)
    const alert = row(wrapper, 'WATCH_DEADLINE').find('[role="alert"]')
    expect(alert.text()).toBe(FAILED)
    expect(alert.classes()).toContain('ui-danger')
    expect(wrapper.text()).not.toContain(REVISIT)
    expect(wrapper.text()).not.toContain('bad type')
  })

  it('ApiError가 아닌 네트워크 오류도 실패 문구와 되돌리기다', async () => {
    put.mockRejectedValue(new Error('Network Error'))
    const wrapper = await mountView()

    await press(wrapper, 'MATCH_NEW')

    expect(input(wrapper, 'MATCH_NEW').element.checked).toBe(true)
    expect(row(wrapper, 'MATCH_NEW').text()).toContain(FAILED)
  })

  it('401이면 되돌리되 실패 문구는 없다', async () => {
    put.mockRejectedValue(new ApiError({ code: 'UNAUTHORIZED', message: 'x', status: 401 }))
    const wrapper = await mountView()

    await press(wrapper, 'WATCH_CHANGED')

    expect(input(wrapper, 'WATCH_CHANGED').element.checked).toBe(true)
    expect(wrapper.find('[role="alert"]').exists()).toBe(false)
  })

  it('요청 중에는 그 줄만 disabled·aria-busy이고 안내가 없으며, 다른 줄은 눌러 두 번째 PUT이 나간다', async () => {
    const first = deferred()
    const second = deferred()
    put.mockReturnValueOnce(first.promise).mockReturnValueOnce(second.promise)
    const wrapper = await mountView(['WATCH_DEADLINE'])

    await press(wrapper, 'WATCH_DEADLINE')
    expect(row(wrapper, 'WATCH_DEADLINE').attributes('aria-busy')).toBe('true')
    expect(input(wrapper, 'WATCH_DEADLINE').element.disabled).toBe(true)
    expect(input(wrapper, 'WATCH_DEADLINE').element.checked).toBe(true)
    expect(row(wrapper, 'WATCH_CHANGED').attributes('aria-busy')).toBeUndefined()
    expect(input(wrapper, 'WATCH_CHANGED').element.disabled).toBe(false)
    expect(wrapper.text()).not.toContain(REVISIT)

    await press(wrapper, 'WATCH_CHANGED')
    expect(put).toHaveBeenCalledTimes(2)
    expect(put).toHaveBeenLastCalledWith('/notifications/settings/WATCH_CHANGED', {
      enabled: false,
    })

    first.resolve({ type: 'WATCH_DEADLINE', enabled: true })
    second.resolve({ type: 'WATCH_CHANGED', enabled: false })
    await flushPromises()
    expect(row(wrapper, 'WATCH_DEADLINE').attributes('aria-busy')).toBeUndefined()
    expect(input(wrapper, 'WATCH_DEADLINE').element.disabled).toBe(false)
  })

  // FR-NOTI-04.7: 키보드로 누르면 요청 중 disabled로 초점이 body로 빠진다 (브라우저 동작은 blur로 흉내). 끝나면 그 스위치로 돌려준다
  it.each([
    ['성공', true],
    ['실패', false],
  ])('초점이 있던 스위치는 요청이 %s로 끝나면 초점을 되찾는다', async (_label, ok) => {
    const req = deferred()
    put.mockReturnValueOnce(req.promise)
    const wrapper = await mountView(['WATCH_DEADLINE'])
    const el = input(wrapper, 'WATCH_DEADLINE').element

    el.focus()
    await press(wrapper, 'WATCH_DEADLINE')
    const restore = dropFocus(el)

    if (ok) req.resolve({ type: 'WATCH_DEADLINE', enabled: true })
    else req.reject(new ApiError({ code: 'INTERNAL', status: 500 }))
    await flushPromises()
    const activeAfter = document.activeElement
    restore()
    expect(el.disabled).toBe(false)
    expect(activeAfter).toBe(el)
  })

  it('요청 중 다른 곳으로 초점을 옮겼으면 끝나도 건드리지 않는다', async () => {
    const req = deferred()
    put.mockReturnValueOnce(req.promise)
    const wrapper = await mountView(['WATCH_DEADLINE'])
    const el = input(wrapper, 'WATCH_DEADLINE').element
    const other = input(wrapper, 'WATCH_CHANGED').element

    el.focus()
    await press(wrapper, 'WATCH_DEADLINE')
    other.focus()

    req.resolve({ type: 'WATCH_DEADLINE', enabled: true })
    await flushPromises()
    expect(document.activeElement).toBe(other)
  })

  it('성공하면 보낸 값이 아니라 응답 값으로 확정한다 (보낸 true, 응답 false)', async () => {
    put.mockResolvedValue({ type: 'WATCH_DEADLINE', enabled: false })
    const wrapper = await mountView(['WATCH_DEADLINE'])

    await press(wrapper, 'WATCH_DEADLINE')

    expect(input(wrapper, 'WATCH_DEADLINE').element.checked).toBe(false)
    expect(wrapper.text()).not.toContain(REVISIT)
  })

  it('다른 줄의 스위치를 누르면 A 줄의 실패 문구가 사라진다', async () => {
    put.mockRejectedValueOnce(new Error('x')).mockResolvedValueOnce({
      type: 'COMMENT_NEW',
      enabled: false,
    })
    const wrapper = await mountView()

    await press(wrapper, 'MATCH_NEW')
    expect(row(wrapper, 'MATCH_NEW').text()).toContain(FAILED)

    await press(wrapper, 'COMMENT_NEW')
    expect(wrapper.text()).not.toContain(FAILED)
  })

  it('성공해도 알림 목록·읽지 않은 수 GET을 부르지 않는다', async () => {
    put.mockResolvedValue({ type: 'WATCH_CHANGED', enabled: false })
    const wrapper = await mountView()
    const before = get.mock.calls.length

    await press(wrapper, 'WATCH_CHANGED')

    expect(get).toHaveBeenCalledTimes(before)
    expect(get).toHaveBeenCalledWith('/notifications/settings')
  })

  it('로그아웃한 뒤 늦게 온 PUT 응답(성공·실패)은 안내·문구를 만들지 않는다', async () => {
    const ok = deferred()
    const bad = deferred()
    put.mockReturnValueOnce(ok.promise).mockReturnValueOnce(bad.promise)
    const wrapper = await mountView(['WATCH_DEADLINE'])

    await press(wrapper, 'WATCH_DEADLINE')
    await press(wrapper, 'MATCH_NEW')
    useAuthStore().clear()
    await flushPromises()
    ok.resolve({ type: 'WATCH_DEADLINE', enabled: true })
    bad.reject(new Error('x'))
    await flushPromises()

    expect(wrapper.text()).not.toContain(REVISIT)
    expect(wrapper.text()).not.toContain(FAILED)
  })
})
