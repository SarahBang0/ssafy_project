import { flushPromises, mount } from '@vue/test-utils'
import { createPinia, setActivePinia } from 'pinia'
import { afterEach, beforeEach, describe, it, expect, vi } from 'vitest'
import { createMemoryHistory, createRouter } from 'vue-router'

import ApiError from '@/api/ApiError'
import { refresh } from '@/api/auth'
import { requireAuth, waitForAuthRestore } from '@/router'
import App from '@/App.vue'
import { drawerOutline, headerRoutes } from './headerTestUtils'

vi.mock('@/api/auth')

const member = {
  id: 1,
  name: '홍길동',
  email: 'a@b.com',
  role: 'OWNER',
  companyId: 10,
  companyName: '한빛소프트',
}

const originalWidth = window.innerWidth

// Vuetify display는 창 너비와 resize 이벤트를 따른다.
async function setWidth(width) {
  window.innerWidth = width
  window.dispatchEvent(new Event('resize'))
  await new Promise((resolve) => setTimeout(resolve, 150))
}

let wrapper

// AppHeaderAuth.spec.js와 같은 방식: 테스트마다 새 라우터·pinia, 앱과 같은 전역 가드, 화면은 빈 페이지.
async function mountApp({ path = '/', width = 1280, restore = 'member' } = {}) {
  await setWidth(width)

  const pinia = createPinia()
  setActivePinia(pinia)
  if (restore === 'guest') {
    vi.mocked(refresh).mockRejectedValue(new ApiError({ code: 'UNAUTHORIZED', status: 401 }))
  } else {
    vi.mocked(refresh).mockResolvedValue({ accessToken: 'tok', member })
  }

  const history = createMemoryHistory()
  history.replace(path)
  const router = createRouter({ history, routes: headerRoutes() })
  router.beforeEach(waitForAuthRestore)
  router.beforeEach(requireAuth)

  wrapper = mount(App, { global: { plugins: [pinia, router] }, attachTo: document.body })
  await flushPromises()
  await router.isReady()
}

const header = () => wrapper.find('header')
const drawer = () => wrapper.find('.v-navigation-drawer')
// 헤더 안의 링크·버튼을 왼쪽에서 오른쪽(문서 순서)으로, 접근 이름(없으면 글자)으로 나열한다
const headerControls = () =>
  [...header().element.querySelectorAll('a, button')].map(
    (el) => el.getAttribute('aria-label') ?? el.textContent.trim(),
  )

beforeEach(() => {
  vi.mocked(refresh).mockReset()
})
afterEach(async () => {
  wrapper?.unmount()
  wrapper = undefined
  await setWidth(originalWidth)
})

describe('FR-MYPAGE-01.5 AppHeader 1단계 구조', () => {
  it('[1] 로그인 PC: 로고 · 「맞춤 공고」 · 「입찰 관리」 · 「회사 설정」 · 「커뮤니티」 · 돋보기 · 알림 · 계정 순서로 이것만 있다', async () => {
    await mountApp({ path: '/' })

    expect(headerControls()).toEqual([
      '입찰떡',
      '맞춤 공고',
      '입찰 관리',
      '회사 설정',
      '커뮤니티',
      '공고 검색',
      '알림', // FR-NOTI-02: 돋보기와 계정 사이 (D-80 6번)
      '내 계정',
    ])
  })

  it('[1] 로그인 PC: 글자 메뉴 주소는 /recommended · /me · /company · /posts이고 ▾(펼침 표시)는 그리지 않는다', async () => {
    await mountApp({ path: '/' })

    const links = header().findAll('nav a')
    expect(links.map((a) => a.attributes('href'))).toEqual([
      '/recommended',
      '/me',
      '/company',
      '/posts',
    ])
    expect(header().find('.mdi-menu-down').exists()).toBe(false)
    expect(header().text()).not.toMatch(/[▾▼]/)
    expect(header().find('nav [aria-expanded]').exists()).toBe(false)
  })

  it('[1] 로그인 PC: 「공고 검색」·「내 찜」·「입찰 과정 보드」 글자 메뉴와 「<회사명> · 내 메뉴」 버튼은 없다', async () => {
    await mountApp({ path: '/' })

    const text = header().text()
    expect(header().find('a[href="/bids"]').exists()).toBe(false)
    for (const gone of ['내 찜', '입찰 과정 보드', '내 메뉴', '한빛소프트']) {
      expect(text).not.toContain(gone)
    }
  })

  it('[1] 로그인 PC: 계정 버튼은 글자 없는 아이콘이고 접근 이름과 툴팁이 「내 계정」이다', async () => {
    await mountApp({ path: '/' })

    const account = header().find('button[aria-label="내 계정"]')
    expect(account.exists()).toBe(true)
    expect(account.attributes('title')).toBe('내 계정')
    expect(account.text()).toBe('')
    expect(account.find('.mdi-account-circle-outline').exists()).toBe(true)
  })

  it('[3] 비로그인 PC: 로고 · 「커뮤니티」 · 돋보기 · 로그인 · 회원가입 순서이고 글자 메뉴는 「커뮤니티」 하나다', async () => {
    await mountApp({ path: '/', restore: 'guest' })

    expect(headerControls()).toEqual(['입찰떡', '커뮤니티', '공고 검색', '로그인', '회원가입'])
    expect(
      header()
        .findAll('nav a')
        .map((a) => a.text()),
    ).toEqual(['커뮤니티'])
  })

  it('[5] 로그인 360: 헤더에는 로고 · 돋보기 · 알림 · ☰만 있다', async () => {
    await mountApp({ path: '/', width: 360 })

    expect(headerControls()).toEqual(['입찰떡', '공고 검색', '알림', '메뉴 열기'])
  })

  it('[5] 로그인 360: 서랍은 소제목 3묶음 · 소제목 없는 「커뮤니티」 · 「내 계정」이 이 순서이고 항목 주소가 맞다', async () => {
    await mountApp({ path: '/', width: 360 })
    await wrapper.find('[aria-label="메뉴 열기"]').trigger('click')
    await flushPromises()

    expect(drawerOutline(drawer())).toEqual([
      { kind: 'subheader', text: '맞춤 공고' },
      { kind: 'item', text: '입찰 공고' },
      { kind: 'item', text: '사전규격' },
      { kind: 'subheader', text: '입찰 관리' },
      { kind: 'item', text: '요약' },
      { kind: 'item', text: '찜한 공고' },
      { kind: 'item', text: '입찰 과정 보드' },
      { kind: 'subheader', text: '회사 설정' },
      { kind: 'item', text: '회사 프로필' },
      { kind: 'item', text: '맞춤 조건' },
      { kind: 'divider' },
      { kind: 'item', text: '커뮤니티' },
      { kind: 'divider' },
      { kind: 'subheader', text: '내 계정' },
      { kind: 'item', text: '내 정보 수정' },
      { kind: 'item', text: '로그아웃' },
    ])
    const hrefs = drawer()
      .findAll('a')
      .map((a) => a.attributes('href'))
    expect(hrefs).toEqual([
      '/recommended',
      '/recommended/pre-specs',
      '/me',
      '/me/watches',
      '/plans',
      '/company',
      '/company/conditions',
      '/posts',
      '/me/account',
    ])
  })

  it('[5] 묶음 소제목은 눌리지 않는 글자다 (링크·버튼이 아니다)', async () => {
    await mountApp({ path: '/', width: 360 })
    await wrapper.find('[aria-label="메뉴 열기"]').trigger('click')
    await flushPromises()

    const subheaders = drawer().findAll('.v-list-subheader')
    expect(subheaders.map((s) => s.text())).toEqual([
      '맞춤 공고',
      '입찰 관리',
      '회사 설정',
      '내 계정',
    ])
    for (const subheader of subheaders) {
      expect(subheader.element.closest('a, button')).toBeNull()
      expect(subheader.find('a, button').exists()).toBe(false)
    }
  })

  it('[5] 로그인 360: 지금 보고 있는 화면의 항목을 눌러도(이동이 없어도) 서랍이 닫힌다', async () => {
    await mountApp({ path: '/recommended', width: 360 })
    await wrapper.find('[aria-label="메뉴 열기"]').trigger('click')
    await flushPromises()
    expect(drawer().classes()).toContain('v-navigation-drawer--active')

    await drawer().find('a[href="/recommended"]').trigger('click')
    await flushPromises()

    expect(drawer().classes()).not.toContain('v-navigation-drawer--active')
  })

  // 지은 #570 리뷰 참고 1: 48자 이메일이 360px 서랍 오른쪽에서 잘렸다
  it('[5] 로그인 360: 서랍의 로그인 정보(이름·이메일·회사명)는 길면 줄바꿈한다', async () => {
    await mountApp({ path: '/', width: 360 })
    await wrapper.find('[aria-label="메뉴 열기"]').trigger('click')
    await flushPromises()

    const lines = drawer().find('[data-testid="drawer-account-info"]').findAll('div')
    expect(lines.map((line) => line.text())).toEqual([
      member.name,
      member.email,
      member.companyName,
    ])
    expect(lines.every((line) => line.classes().includes('text-break'))).toBe(true)
  })

  it('[5] 비로그인 360: 서랍에는 「커뮤니티」 · 「로그인」 · 「회원가입」만 있다', async () => {
    await mountApp({ path: '/', width: 360, restore: 'guest' })
    expect(headerControls()).toEqual(['입찰떡', '공고 검색', '메뉴 열기'])
    await wrapper.find('[aria-label="메뉴 열기"]').trigger('click')
    await flushPromises()

    expect(drawerOutline(drawer())).toEqual([
      { kind: 'item', text: '커뮤니티' },
      { kind: 'divider' },
      { kind: 'item', text: '로그인' },
      { kind: 'item', text: '회원가입' },
    ])
  })
})

describe('FR-MYPAGE-01.5 현재 화면 강조 (묶음 기준)', () => {
  const titles = ['맞춤 공고', '입찰 관리', '회사 설정']
  const link = (title) =>
    header()
      .findAll('nav a')
      .find((a) => a.text() === title)

  it.each([
    ['/recommended', '맞춤 공고'],
    ['/recommended/pre-specs', '맞춤 공고'],
    ['/me', '입찰 관리'],
    ['/me/watches', '입찰 관리'],
    ['/plans', '입찰 관리'],
    ['/plans/1', '입찰 관리'],
    ['/company', '회사 설정'],
    ['/company/conditions', '회사 설정'],
    ['/me/account', null],
    ['/bids', null],
    ['/companyX', null],
    ['/members', null],
    ['/', null],
  ])('[6] %s → 강조: %s', async (path, current) => {
    await mountApp({ path })

    // 메뉴마다 보이는 모양을 모아서 한 번에 비교한다. 강조는 굵게 + 밑줄, 묶음이라 aria-current는 page가 아니라 true
    const seen = titles.map((title) => {
      const menu = link(title)
      return {
        title,
        bold: menu.classes().includes('font-weight-bold'),
        underline: menu.classes().includes('text-decoration-underline'),
        ariaCurrent: menu.attributes('aria-current'),
      }
    })
    expect(seen).toEqual(
      titles.map((title) => ({
        title,
        bold: title === current,
        underline: title === current,
        ariaCurrent: title === current ? 'true' : undefined,
      })),
    )
  })

  it('[6] 이동하면 강조가 따라 바뀐다 (/recommended → /company)', async () => {
    await mountApp({ path: '/recommended' })
    expect(link('맞춤 공고').attributes('aria-current')).toBe('true')

    await link('회사 설정').trigger('click')

    await vi.waitFor(() => expect(link('회사 설정').attributes('aria-current')).toBe('true'))
    expect(link('맞춤 공고').attributes('aria-current')).toBeUndefined()
  })
})
