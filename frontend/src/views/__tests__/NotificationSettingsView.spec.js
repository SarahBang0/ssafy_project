import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest'
import { readFileSync } from 'node:fs'
import { resolve } from 'node:path'
import { cwd } from 'node:process'
import { flushPromises, mount } from '@vue/test-utils'
import { createMemoryHistory, createRouter } from 'vue-router'

import http from '@/api/http'
import { useAuthStore } from '@/stores/auth'
import NotificationSettingsView from '@/views/NotificationSettingsView.vue'

// FR-NOTI-04.5 알림 설정 화면 보기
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
const settings = (types = ORDER, off = []) => ({
  items: types.map((type) => ({ type, enabled: !off.includes(type) })),
})
const NAMES = {
  PRE_SPEC_BID_OPENED: [
    '사전규격 → 본공고 공개',
    '찜한 사전규격이 본공고로 올라오면 알려 드립니다',
  ],
  WATCH_DEADLINE: ['찜한 공고 마감 임박', '찜한 공고 마감 3일 전에 알려 드립니다'],
  WATCH_CHANGED: ['찜한 공고 변경', '찜한 공고가 정정되면 알려 드립니다'],
  WATCH_CANCELED: ['찜한 공고 취소', '찜한 공고가 취소되면 알려 드립니다'],
  COMMENT_NEW: ['내 글의 새 댓글', '내가 쓴 글에 댓글이 달리면 알려 드립니다'],
  MATCH_NEW: ['맞춤 새 공고', '맞춤 조건에 맞는 새 공고가 나오면 알려 드립니다'],
}

let mounted = []
async function mountView() {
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
const types = (wrapper) => wrapper.findAll('li[data-type]').map((li) => li.attributes('data-type'))
function deferred() {
  let resolve
  let reject
  const promise = new Promise((res, rej) => {
    resolve = res
    reject = rej
  })
  return { promise, resolve, reject }
}

describe('FR-NOTI-04.5 알림 설정 화면', () => {
  beforeEach(() => {
    get.mockReset()
    put.mockReset()
  })
  afterEach(() => {
    mounted.forEach((w) => w.unmount())
    mounted = []
  })

  it('h1 「알림 설정」과 줄 순서는 받은 응답 순서 그대로다 (MATCH_NEW 맨 앞)', async () => {
    const order = ['MATCH_NEW', ...ORDER.slice(0, 5)]
    get.mockResolvedValue(settings(order))
    const wrapper = await mountView()

    expect(wrapper.find('h1').text()).toBe('알림 설정')
    expect(get).toHaveBeenCalledWith('/notifications/settings')
    expect(types(wrapper)).toEqual(order)
  })

  it('7개(AGENCY_NEW 포함)면 7줄이고 AGENCY_NEW는 「관심 기관 새 공고」 이름과 설명이 보인다', async () => {
    get.mockResolvedValue(settings([...ORDER, 'AGENCY_NEW']))
    const wrapper = await mountView()

    expect(types(wrapper)).toHaveLength(7)
    const row = wrapper.find('[data-type="AGENCY_NEW"]')
    expect(row.text()).toContain('관심 기관 새 공고')
    expect(row.text()).toContain('팔로우한 기관에 새 공고가 올라오면 알려 드립니다')
  })

  it('6종 줄의 이름·설명 문구와 스위치 접근 이름이 정한 대로다', async () => {
    get.mockResolvedValue(settings())
    const wrapper = await mountView()

    for (const [type, [name, desc]] of Object.entries(NAMES)) {
      const row = wrapper.find(`[data-type="${type}"]`)
      expect(row.text()).toContain(name)
      expect(row.text()).toContain(desc)
      expect(row.find('input').attributes('aria-label')).toBe(name)
    }
  })

  it('MATCH_NEW만 enabled false면 그 스위치만 꺼져 있다', async () => {
    get.mockResolvedValue(settings(ORDER, ['MATCH_NEW']))
    const wrapper = await mountView()

    const checked = Object.fromEntries(
      wrapper
        .findAll('li[data-type]')
        .map((li) => [li.attributes('data-type'), li.find('input').element.checked]),
    )
    expect(checked).toEqual({
      ...Object.fromEntries(ORDER.map((t) => [t, true])),
      MATCH_NEW: false,
    })
  })

  it('불러오는 중에는 role=status 문구만 보이고 스위치가 없다', async () => {
    get.mockReturnValue(new Promise(() => {}))
    const wrapper = await mountView()

    expect(wrapper.find('[role="status"]').text()).toBe('설정을 불러오는 중입니다')
    expect(wrapper.find('input').exists()).toBe(false)
  })

  it('실패하면 안내와 「다시 시도」가 보이고, 누르면 다시 GET해서 목록이 보인다', async () => {
    get.mockRejectedValueOnce(new Error('x')).mockResolvedValueOnce(settings())
    const wrapper = await mountView()

    expect(wrapper.text()).toContain('설정을 불러오지 못했습니다')
    await wrapper
      .findAll('button')
      .find((b) => b.text() === '다시 시도')
      .trigger('click')
    await flushPromises()

    expect(get).toHaveBeenCalledTimes(2)
    // FR-BID-01.65 11번: 공고 묶음 → 커뮤니티 묶음 순서 (COMMENT_NEW가 MATCH_NEW 뒤로)
    expect(types(wrapper)).toEqual([...ORDER.slice(0, 4), 'MATCH_NEW', 'COMMENT_NEW'])
  })

  it('items가 비면 「설정할 알림이 없습니다」', async () => {
    get.mockResolvedValue({ items: [] })
    const wrapper = await mountView()

    expect(wrapper.text()).toContain('설정할 알림이 없습니다')
  })

  it('로그아웃한 뒤 늦게 온 응답은 그리지 않고, 화면을 떠난 뒤 늦게 와도 오류가 없다', async () => {
    const late = deferred()
    get.mockReturnValueOnce(late.promise)
    const wrapper = await mountView()
    useAuthStore().clear()
    await flushPromises()
    late.resolve(settings())
    await flushPromises()
    expect(types(wrapper)).toEqual([])

    const late2 = deferred()
    get.mockReturnValueOnce(late2.promise)
    const second = await mountView()
    second.unmount()
    late2.resolve(settings())
    await flushPromises()
    expect(second.find('li').exists()).toBe(false)
  })

  // FR-NOTI-04.6에서 읽기 전용이 풀렸다: 누르면 그 종류 하나만 PUT하고 다른 줄 값은 그대로다
  it('스위치를 누르면 그 종류 하나만 PUT하고 다른 줄 값은 그대로다', async () => {
    get.mockResolvedValue(settings())
    put.mockResolvedValue({ type: 'WATCH_CHANGED', enabled: false })
    const wrapper = await mountView()

    const input = wrapper.find('[data-type="WATCH_CHANGED"] input')
    await input.trigger('click')
    await flushPromises()

    expect(put).toHaveBeenCalledTimes(1)
    expect(put).toHaveBeenCalledWith('/notifications/settings/WATCH_CHANGED', { enabled: false })
    expect(wrapper.find('[data-type="WATCH_CHANGED"] input').element.checked).toBe(false)
    expect(wrapper.find('[data-type="WATCH_DEADLINE"] input').element.checked).toBe(true)
  })
})

// FR-NOTI-04.8 디자이너 검수: 크기 · 색은 jsdom이 계산하지 않아 캡처(👀)로 보고, 여기서는 스타일이 붙는 자리만 본다
describe('FR-NOTI-04.8 스위치 · 줄 글자 자리', () => {
  beforeEach(() => {
    get.mockReset()
    put.mockReset()
  })
  afterEach(() => {
    mounted.forEach((w) => w.unmount())
    mounted = []
  })

  it('줄마다 얇은 스위치 클래스와 이름 · 설명 글자 클래스가 붙는다', async () => {
    get.mockResolvedValue(settings())
    const wrapper = await mountView()

    for (const type of ORDER) {
      const row = wrapper.find(`[data-type="${type}"]`)
      expect(row.find('.v-switch').classes()).toContain('noti-settings__switch')
      expect(row.find('.noti-settings__name').text()).toBe(NAMES[type][0])
      expect(row.find('.noti-settings__desc').text()).toBe(NAMES[type][1])
    }
  })
})

// 테스트는 CSS를 그리지 않아 스타일 글자를 직접 읽는다
describe('폭 960 미만의 줄 글자 크기 (FR-NOTI-04.9)', () => {
  it('960 미만에서만 이름 15px · 설명 14px · 묶음 제목 14px이고, 밖의 17px · 15px · var(--fs-body)는 그대로다', () => {
    const source = readFileSync(resolve(cwd(), 'src/views/NotificationSettingsView.vue'), 'utf8')
    const style = source.split('<style scoped>')[1]
    const [wide, narrow] = style.split('@media (max-width: 959.98px)')
    const size = (css, selector) =>
      css.slice(css.indexOf(`${selector} {`)).match(/\{[^}]*?font-size:\s*([^;]+);/)[1]

    expect(narrow).toBeDefined()
    expect(size(narrow, '.noti-settings__name')).toBe('15px')
    expect(size(narrow, '.noti-settings__desc')).toBe('14px')
    expect(size(narrow, '.noti-settings__group-title')).toBe('14px')
    expect(size(wide, '.noti-settings__name')).toBe('17px')
    expect(size(wide, '.noti-settings__desc')).toBe('15px')
    expect(size(wide, '.noti-settings__group-title')).toBe('var(--fs-body)')
  })
})
