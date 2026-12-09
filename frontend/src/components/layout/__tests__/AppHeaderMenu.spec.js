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

// FR-MYPAGE-01.6 (D-94 1절, 확정 시안 277:4178): 메뉴 이름 · 주소(공고 → /bids) · 로그인 전 메뉴 4개 · 계정 버튼 모양 · 서랍 네 묶음 · 강조 모양이 바뀌어 고침.
// ⌄는 장식(패널 없음, FR-MYPAGE-01.13) · 소제목은 눌리지 않음 · 같은 화면 눌러도 서랍 닫힘 · 줄바꿈 · 강조 주소 범위는 그대로 확인한다.
describe('FR-MYPAGE-01.5 AppHeader 구조 (FR-MYPAGE-01.6 확정 구조)', () => {
  it('[1] 로그인 PC: 로고 · 「공고」 · 「입찰 관리」 · 「우리 회사」 · 「커뮤니티」 · 돋보기 · 알림 · 계정 순서로 이것만 있다', async () => {
    await mountApp({ path: '/' })

    expect(headerControls()).toEqual([
      '입찰떡',
      '공고',
      '입찰 관리',
      '우리 회사',
      '커뮤니티',
      '공고 검색',
      '알림', // FR-NOTI-02: 돋보기와 계정 사이 (D-80 6번)
      '내 계정',
    ])
  })

  // FR-MYPAGE-01.13 (디자이너 검수 2차): 메뉴 이름 옆에 작은 ⌄를 그리라는 지시로 「⌄ 없음」 기대값만 「메뉴마다 ⌄ 하나(aria-hidden)」로 고쳤다.
  // 펼침 패널은 아직 없으므로 주소 · aria-expanded 없음은 그대로 확인한다.
  it('[1] 로그인 PC: 글자 메뉴 주소는 /bids · /me · /company · /posts이고 이름 옆 ⌄는 장식이다 (패널 없음)', async () => {
    await mountApp({ path: '/' })

    const links = header().findAll('nav a')
    expect(links.map((a) => a.attributes('href'))).toEqual(['/bids', '/me', '/company', '/posts'])
    expect(links.map((a) => a.findAll('.mdi-chevron-down').length)).toEqual([1, 1, 1, 1])
    expect(
      links.every((a) => a.find('.mdi-chevron-down').attributes('aria-hidden') === 'true'),
    ).toBe(true)
    expect(header().text()).not.toMatch(/[▾▼]/)
    expect(header().find('nav [aria-expanded]').exists()).toBe(false)
  })

  it('[1] 로그인 PC: 「공고 검색」·「내 찜」·「입찰 진행 보드」 글자 메뉴와 「<회사명> · 내 메뉴」 버튼은 없다', async () => {
    await mountApp({ path: '/' })

    const text = header().text()
    expect(
      header()
        .findAll('a[href="/bids"]')
        .map((a) => a.text()),
    ).toEqual(['공고'])
    for (const gone of ['공고 검색', '내 찜', '입찰 진행 보드', '내 메뉴', '한빛소프트']) {
      expect(text).not.toContain(gone)
    }
  })

  it('[1] 로그인 PC: 계정 버튼은 글자 없는 아이콘(사람 + ▾ 상자)이고 접근 이름과 툴팁이 「내 계정」이다', async () => {
    await mountApp({ path: '/' })

    const account = header().find('button[aria-label="내 계정"]')
    expect(account.exists()).toBe(true)
    expect(account.attributes('title')).toBe('내 계정')
    expect(account.text()).toBe('')
    expect(account.find('.mdi-account-outline').exists()).toBe(true)
    expect(account.find('.mdi-chevron-down').exists()).toBe(true)
  })

  it('[3] 비로그인 PC: 로고 · 메뉴 4개 · 돋보기 · 로그인 · 회원가입 순서다', async () => {
    await mountApp({ path: '/', restore: 'guest' })

    expect(headerControls()).toEqual([
      '입찰떡',
      '공고',
      '입찰 관리',
      '우리 회사',
      '커뮤니티',
      '공고 검색',
      '로그인',
      '회원가입',
    ])
  })

  it('[5] 로그인 360: 헤더에는 로고 · 돋보기 · 알림 · ☰만 있다', async () => {
    await mountApp({ path: '/', width: 360 })

    expect(headerControls()).toEqual(['입찰떡', '공고 검색', '알림', '메뉴 열기'])
  })

  it('[5] 로그인 360: 서랍은 소제목 4묶음 · 「내 계정」이 이 순서이고 항목 주소가 맞다', async () => {
    await mountApp({ path: '/', width: 360 })
    await wrapper.find('[aria-label="메뉴 열기"]').trigger('click')
    await flushPromises()

    expect(drawerOutline(drawer())).toEqual([
      { kind: 'subheader', text: '공고' },
      { kind: 'item', text: '전체 공고' },
      { kind: 'item', text: '맞춤 공고' },
      { kind: 'subheader', text: '입찰 관리' },
      { kind: 'item', text: '입찰 현황' },
      { kind: 'item', text: '찜한 공고' },
      { kind: 'item', text: '입찰 진행 보드' },
      { kind: 'subheader', text: '우리 회사' },
      { kind: 'item', text: '회사 프로필' },
      { kind: 'item', text: '맞춤 조건' },
      { kind: 'item', text: '관심 기업' },
      { kind: 'subheader', text: '커뮤니티' },
      { kind: 'item', text: '게시판' },
      { kind: 'item', text: '기관 리뷰' },
      { kind: 'divider' },
      { kind: 'subheader', text: '내 계정' },
      // FR-MYPAGE-01.11: 「알림」을 뺐다 (헤더 종이 맡는다)
      { kind: 'item', text: '내 정보' },
      { kind: 'item', text: '로그아웃' },
    ])
    const hrefs = drawer()
      .findAll('a')
      .map((a) => a.attributes('href'))
    expect(hrefs).toEqual([
      '/bids',
      '/recommended',
      '/me',
      '/me/watches',
      '/plans',
      '/company',
      '/company/conditions',
      '/me/follows',
      '/posts',
      '/posts?tab=reviews',
      '/me/account',
    ])
  })

  it('[5] 묶음 소제목은 눌리지 않는 글자다 (링크·버튼이 아니다)', async () => {
    await mountApp({ path: '/', width: 360 })
    await wrapper.find('[aria-label="메뉴 열기"]').trigger('click')
    await flushPromises()

    const subheaders = drawer().findAll('.v-list-subheader')
    expect(subheaders.map((s) => s.text())).toEqual([
      '공고',
      '입찰 관리',
      '우리 회사',
      '커뮤니티',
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

  it('[5] 비로그인 360: 서랍에는 네 묶음 · 「로그인」 · 「회원가입」만 있다', async () => {
    await mountApp({ path: '/', width: 360, restore: 'guest' })
    expect(headerControls()).toEqual(['입찰떡', '공고 검색', '메뉴 열기'])
    await wrapper.find('[aria-label="메뉴 열기"]').trigger('click')
    await flushPromises()

    expect(drawerOutline(drawer())).toEqual([
      { kind: 'subheader', text: '공고' },
      { kind: 'item', text: '전체 공고' },
      { kind: 'item', text: '맞춤 공고' },
      { kind: 'subheader', text: '입찰 관리' },
      { kind: 'item', text: '입찰 현황' },
      { kind: 'item', text: '찜한 공고' },
      { kind: 'item', text: '입찰 진행 보드' },
      { kind: 'subheader', text: '우리 회사' },
      { kind: 'item', text: '회사 프로필' },
      { kind: 'item', text: '맞춤 조건' },
      { kind: 'item', text: '관심 기업' },
      { kind: 'subheader', text: '커뮤니티' },
      { kind: 'item', text: '게시판' },
      { kind: 'item', text: '기관 리뷰' },
      { kind: 'divider' },
      { kind: 'item', text: '로그인' },
      { kind: 'item', text: '회원가입' },
    ])
  })
})

// FR-MYPAGE-01.6: 메뉴 이름(공고 · 우리 회사)과 강조 모양(밑줄 → 아래 굵은 선)이 바뀌고, 「공고」 묶음에 /bids가 들어와 표를 고침
describe('FR-MYPAGE-01.5 현재 화면 강조 (묶음 기준, FR-MYPAGE-01.6)', () => {
  const titles = ['공고', '입찰 관리', '우리 회사']
  const link = (title) =>
    header()
      .findAll('nav a')
      .find((a) => a.text() === title)

  it.each([
    ['/bids', '공고'],
    ['/bids/R25BK00000001', '공고'],
    ['/recommended', '공고'],
    ['/recommended/pre-specs', '공고'],
    ['/me', '입찰 관리'],
    ['/me/watches', '입찰 관리'],
    ['/plans', '입찰 관리'],
    ['/plans/1', '입찰 관리'],
    ['/company', '우리 회사'],
    ['/company/conditions', '우리 회사'],
    ['/me/follows', '우리 회사'],
    ['/me/account', null],
    ['/companyX', null],
    ['/members', null],
    ['/', null],
  ])('[6] %s → 강조: %s', async (path, current) => {
    await mountApp({ path })

    // 메뉴마다 보이는 모양을 모아서 한 번에 비교한다. 강조는 굵게 + 아래 굵은 선, 묶음이라 aria-current는 page가 아니라 true
    const seen = titles.map((title) => {
      const menu = link(title)
      return {
        title,
        bold: menu.classes().includes('font-weight-bold'),
        underline: menu.classes().includes('app-header__menu--current'),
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
    expect(link('공고').attributes('aria-current')).toBe('true')

    await link('우리 회사').trigger('click')

    await vi.waitFor(() => expect(link('우리 회사').attributes('aria-current')).toBe('true'))
    expect(link('공고').attributes('aria-current')).toBeUndefined()
  })
})
