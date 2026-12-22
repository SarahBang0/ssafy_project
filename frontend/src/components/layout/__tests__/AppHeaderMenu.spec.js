import { readFileSync } from 'node:fs'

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

    // FR-MYPAGE-01.16 2번: 메뉴 이름 옆 ⌄가 하위 메뉴 패널을 여는 버튼이 되어 메뉴마다 「<메뉴> 하위 메뉴」 버튼이 이어진다
    expect(headerControls()).toEqual([
      '입찰떡',
      '공고',
      '공고 하위 메뉴',
      '입찰 관리',
      '입찰 관리 하위 메뉴',
      '우리 회사',
      '우리 회사 하위 메뉴',
      '커뮤니티',
      '커뮤니티 하위 메뉴',
      '공고 검색',
      '알림', // FR-NOTI-02: 돋보기와 계정 사이 (D-80 6번)
      '내 계정',
    ])
  })

  // FR-MYPAGE-01.13 (디자이너 검수 2차): 메뉴 이름 옆에 작은 ⌄를 그리라는 지시로 「⌄ 없음」 기대값만 「메뉴마다 ⌄ 하나(aria-hidden)」로 고쳤다.
  // FR-MYPAGE-01.16 2번(디자이너 3차 정리): ⌄가 장식에서 하위 메뉴 패널을 여는 버튼으로 바뀌어 「aria-expanded 없음」 기대값을
  // 「메뉴마다 ⌄ 버튼 하나(닫힘 · 패널을 가리킴), 처음에는 패널 없음」으로 고쳤다. 글자 메뉴 주소는 그대로 확인한다.
  it('[1] 로그인 PC: 글자 메뉴 주소는 /bids · /me · /company · /posts이고 이름 옆 ⌄는 닫힌 하위 메뉴 버튼이다', async () => {
    await mountApp({ path: '/' })

    const links = header().findAll('nav a')
    expect(links.map((a) => a.attributes('href'))).toEqual(['/bids', '/me', '/company', '/posts'])
    const toggles = header().findAll('nav button[aria-expanded]')
    expect(toggles.map((b) => b.attributes('aria-label'))).toEqual([
      '공고 하위 메뉴',
      '입찰 관리 하위 메뉴',
      '우리 회사 하위 메뉴',
      '커뮤니티 하위 메뉴',
    ])
    expect(toggles.map((b) => b.attributes('aria-expanded'))).toEqual([
      'false',
      'false',
      'false',
      'false',
    ])
    expect(toggles.every((b) => b.attributes('aria-controls') === 'app-header-menu-panel')).toBe(
      true,
    )
    expect(
      toggles.every(
        (b) =>
          b.find('.lucide-chevron-down').element.closest('.v-icon').getAttribute('aria-hidden') ===
          'true',
      ),
    ).toBe(true)
    expect(header().text()).not.toMatch(/[▾▼]/)
    expect(header().find('[data-testid="header-menu-panel"]').exists()).toBe(false)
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

  it('[1] 로그인 PC: 계정 버튼은 글자 없는 사람 아이콘 하나(상자 · ▾ 없음, FR-BID-01.52)이고 접근 이름과 툴팁이 「내 계정」이다', async () => {
    await mountApp({ path: '/' })

    const account = header().find('button[aria-label="내 계정"]')
    expect(account.exists()).toBe(true)
    expect(account.attributes('title')).toBe('내 계정')
    expect(account.text()).toBe('')
    expect(account.find('.lucide-user').exists()).toBe(true)
    expect(account.find('.lucide-chevron-down').exists()).toBe(false)
  })

  it('[3] 비로그인 PC: 로고 · 메뉴 4개 · 돋보기 · 로그인 · 회원가입 순서다', async () => {
    await mountApp({ path: '/', restore: 'guest' })

    // FR-MYPAGE-01.16 2번: 메뉴마다 ⌄ 하위 메뉴 버튼이 이어진다
    expect(headerControls()).toEqual([
      '입찰떡',
      '공고',
      '공고 하위 메뉴',
      '입찰 관리',
      '입찰 관리 하위 메뉴',
      '우리 회사',
      '우리 회사 하위 메뉴',
      '커뮤니티',
      '커뮤니티 하위 메뉴',
      '공고 검색',
      '로그인',
      '회원가입',
    ])
  })

  it('[5] 로그인 360: 헤더에는 로고 · 돋보기 · 알림 · ☰만 있다', async () => {
    await mountApp({ path: '/', width: 360 })

    expect(headerControls()).toEqual(['입찰떡', '공고 검색', '알림', '메뉴 열기'])
  })

  // 요구사항 바뀜(FR-MYPAGE-01.32): 「내 정보」가 맨 위, 묶음 사이마다 구분선, 「내 계정」 소제목 없음
  it('[5] 로그인 360: 서랍은 「내 정보」 · 소제목 4묶음 · 「로그아웃」 순서이고 항목 주소가 맞다', async () => {
    await mountApp({ path: '/', width: 360 })
    await wrapper.find('[aria-label="메뉴 열기"]').trigger('click')
    await flushPromises()

    expect(drawerOutline(drawer())).toEqual([
      // FR-MYPAGE-01.11: 「알림」을 뺐다 (헤더 종이 맡는다)
      { kind: 'item', text: '내 정보' },
      { kind: 'divider' },
      { kind: 'subheader', text: '공고' },
      { kind: 'item', text: '전체 공고' },
      { kind: 'item', text: '맞춤 공고' },
      { kind: 'divider' },
      { kind: 'subheader', text: '입찰 관리' },
      { kind: 'item', text: '입찰 현황' },
      { kind: 'item', text: '찜한 공고' },
      { kind: 'item', text: '입찰 진행 보드' },
      { kind: 'divider' },
      { kind: 'subheader', text: '우리 회사' },
      { kind: 'item', text: '회사 프로필' },
      { kind: 'item', text: '맞춤 조건' },
      { kind: 'item', text: '관심 기업' },
      { kind: 'divider' },
      { kind: 'subheader', text: '커뮤니티' },
      { kind: 'item', text: '게시판' },
      { kind: 'item', text: '기관 리뷰' },
      // 요구사항 바뀜(BUG-1735): 로그인하면 「커뮤니티」 셋째 항목으로 「내 활동」이 붙는다
      { kind: 'item', text: '내 활동' },
      { kind: 'divider' },
      { kind: 'item', text: '로그아웃' },
    ])
    const hrefs = drawer()
      .findAll('a')
      .map((a) => a.attributes('href'))
    expect(hrefs).toEqual([
      '/me/account', // 요구사항 바뀜(FR-MYPAGE-01.32): 맨 위로 갔다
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
      '/posts/mine', // 요구사항 바뀜(BUG-1735)
    ])
  })

  it('[5] 묶음 소제목은 눌리지 않는 글자다 (링크·버튼이 아니다)', async () => {
    await mountApp({ path: '/', width: 360 })
    await wrapper.find('[aria-label="메뉴 열기"]').trigger('click')
    await flushPromises()

    const subheaders = drawer().findAll('.v-list-subheader')
    // 요구사항 바뀜(FR-MYPAGE-01.32): 「내 계정」 소제목을 없앴다
    expect(subheaders.map((s) => s.text())).toEqual(['공고', '입찰 관리', '우리 회사', '커뮤니티'])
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
    // 요구사항 바뀜(FR-MYPAGE-01.32): 이름 → 회사명 → 이메일 순서
    expect(lines.map((line) => line.text())).toEqual([
      member.name,
      member.companyName,
      member.email,
    ])
    expect(lines.every((line) => line.classes().includes('text-break'))).toBe(true)
  })

  // 요구사항 바뀜(FR-MYPAGE-01.32): 「로그인」 · 「회원가입」은 묶음 위의 버튼이고 묶음 사이마다 구분선이 있다
  it('[5] 비로그인 360: 서랍에는 「로그인」 · 「회원가입」 버튼과 네 묶음만 있다', async () => {
    await mountApp({ path: '/', width: 360, restore: 'guest' })
    expect(headerControls()).toEqual(['입찰떡', '공고 검색', '메뉴 열기'])
    await wrapper.find('[aria-label="메뉴 열기"]').trigger('click')
    await flushPromises()

    expect(drawerOutline(drawer())).toEqual([
      { kind: 'divider' },
      { kind: 'subheader', text: '공고' },
      { kind: 'item', text: '전체 공고' },
      { kind: 'item', text: '맞춤 공고' },
      { kind: 'divider' },
      { kind: 'subheader', text: '입찰 관리' },
      { kind: 'item', text: '입찰 현황' },
      { kind: 'item', text: '찜한 공고' },
      { kind: 'item', text: '입찰 진행 보드' },
      { kind: 'divider' },
      { kind: 'subheader', text: '우리 회사' },
      { kind: 'item', text: '회사 프로필' },
      { kind: 'item', text: '맞춤 조건' },
      { kind: 'item', text: '관심 기업' },
      { kind: 'divider' },
      { kind: 'subheader', text: '커뮤니티' },
      { kind: 'item', text: '게시판' },
      { kind: 'item', text: '기관 리뷰' },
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
    ['/me/notifications/settings', null],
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
        // FR-MYPAGE-01.33: 선은 메뉴 칸(이름 + ⌄)에 그린다
        line: menu.element
          .closest('.app-header__menu-item')
          .classList.contains('app-header__menu-item--current'),
        ariaCurrent: menu.attributes('aria-current'),
      }
    })
    expect(seen).toEqual(
      titles.map((title) => ({
        title,
        bold: title === current,
        underline: title === current,
        line: title === current,
        ariaCurrent: title === current ? 'true' : undefined,
      })),
    )
  })

  it('FR-MYPAGE-01.33: 현재 메뉴의 선은 칸의 ::after 하나뿐이다 (글자 폭 box-shadow 선은 없다)', () => {
    const vue = readFileSync('src/components/layout/AppHeader.vue', 'utf8')

    expect(vue).not.toMatch(/\.app-header__menu--current\s*\{[^}]*box-shadow/)
    expect(vue).toMatch(/\.app-header__menu-item--current::after\s*\{/)
  })

  it('[6] 이동하면 강조가 따라 바뀐다 (/recommended → /company)', async () => {
    await mountApp({ path: '/recommended' })
    expect(link('공고').attributes('aria-current')).toBe('true')

    await link('우리 회사').trigger('click')

    await vi.waitFor(() => expect(link('우리 회사').attributes('aria-current')).toBe('true'))
    expect(link('공고').attributes('aria-current')).toBeUndefined()
  })
})

// FR-MYPAGE-01.16 2번 (디자이너 3차 정리, 시안 A1 377:3994): 헤더 하위 메뉴 패널
describe('FR-MYPAGE-01.16 헤더 하위 메뉴 패널', () => {
  const panel = () => header().find('[data-testid="header-menu-panel"]')
  const toggle = (title) => header().find(`button[aria-label="${title} 하위 메뉴"]`)
  const menuItem = (index) => header().findAll('.app-header__menu-item')[index]
  const column = (index) => header().find(`[data-testid="header-panel-col-${index}"]`)
  // 열린 칸을 칸 번호로 읽어 묶음 이름으로 바꾼다. 이 파일은 회원 종류를 받기 전(pending)이라
  // 「우리 회사」 칸 목록 이름(aria-label)이 비어 있어서다 (FR-BID-01.44, 받은 뒤 이름은 AppHeaderPersonal.spec)
  const GROUP_NAMES = ['공고', '입찰 관리', '우리 회사', '커뮤니티']
  const openColumns = () =>
    header()
      .findAll('.app-header__panel-col--open')
      .map((col) => GROUP_NAMES[Number(col.attributes('data-testid').split('-').pop())])

  it('메뉴에 마우스를 올리면 패널이 열려 네 묶음 이름과 화면 링크를 보이고, 올린 묶음의 열만 강조한다', async () => {
    await mountApp({ path: '/' })

    await menuItem(1).trigger('mouseenter')

    // FR-BID-01.20 A9: 닫혀 있을 때는 80ms 뒤에 열린다
    await vi.waitFor(() => expect(panel().exists()).toBe(true))
    expect(panel().attributes('id')).toBe('app-header-menu-panel')
    const columns = [0, 1, 2, 3].map((i) => ({
      title: column(i).find('.app-header__panel-list').attributes('aria-label'),
      links: column(i)
        .findAll('a')
        .map((a) => [a.text(), a.attributes('href')]),
    }))
    expect(columns).toEqual([
      {
        title: '공고',
        links: [
          ['전체 공고', '/bids'],
          ['맞춤 공고', '/recommended'],
        ],
      },
      {
        title: '입찰 관리',
        links: [
          ['입찰 현황', '/me'],
          ['찜한 공고', '/me/watches'],
          ['입찰 진행 보드', '/plans'],
        ],
      },
      {
        title: undefined, // 받기 전이라 「우리 회사」 목록 이름은 비어 있다 (FR-BID-01.44)
        links: [
          ['회사 프로필', '/company'],
          ['맞춤 조건', '/company/conditions'],
          ['관심 기업', '/me/follows'],
        ],
      },
      {
        title: '커뮤니티',
        links: [
          ['게시판', '/posts'],
          ['기관 리뷰', '/posts?tab=reviews'],
          ['내 활동', '/posts/mine'], // 요구사항 바뀜(BUG-1735): 로그인했을 때만 셋째 항목
        ],
      },
    ])
    expect(openColumns()).toEqual(['입찰 관리'])
    expect(toggle('입찰 관리').attributes('aria-expanded')).toBe('true')
    expect(toggle('공고').attributes('aria-expanded')).toBe('false')

    await menuItem(2).trigger('mouseenter')
    expect(openColumns()).toEqual(['우리 회사'])
  })

  // FR-BID-01.44 1~3: 칸 제목 줄 없음 · 고른 칸 · 첫 항목 표시
  it('FR-BID-01.44 패널에 칸 제목 줄이 없고(목록 이름만 읽기용으로 남음), 고른 칸의 첫 항목만 첫 항목 표시를 받는다', async () => {
    await mountApp({ path: '/' })
    await menuItem(2).trigger('mouseenter')
    await vi.waitFor(() => expect(panel().exists()).toBe(true))

    expect(panel().find('.app-header__panel-title').exists()).toBe(false)
    expect(column(2).text()).toBe('회사 프로필맞춤 조건관심 기업')
    // 회원 종류를 받기 전이라 「우리 회사」 칸 목록 이름은 비어 있다 (받은 뒤는 AppHeaderPersonal.spec)
    expect(column(2).find('ul').attributes('aria-label')).toBeUndefined()
    expect(column(1).find('ul').attributes('aria-label')).toBe('입찰 관리')
    expect(openColumns()).toEqual(['우리 회사'])
    const firstLinks = panel().findAll('.app-header__panel-link--first')
    expect(firstLinks.map((a) => a.text())).toEqual([
      '전체 공고',
      '입찰 현황',
      '회사 프로필',
      '게시판',
    ])
    expect(column(2).find('.app-header__panel-link--first').text()).toBe('회사 프로필')
  })

  it('메뉴 · 패널 밖으로 마우스가 나가면 닫힌다', async () => {
    await mountApp({ path: '/' })
    await menuItem(0).trigger('mouseenter')
    await vi.waitFor(() => expect(panel().exists()).toBe(true))

    await header().find('nav').trigger('mouseleave')

    await vi.waitFor(() => expect(panel().exists()).toBe(false))
  })

  it('⌄를 마우스로 누르면 열고, 다시 누르면 닫는다 (초점은 ⌄에 남는다)', async () => {
    await mountApp({ path: '/' })

    await toggle('공고').trigger('click', { detail: 1 })
    expect(panel().exists()).toBe(true)
    expect(openColumns()).toEqual(['공고'])

    await toggle('공고').trigger('click', { detail: 1 })
    expect(panel().exists()).toBe(false)
    expect(toggle('공고').attributes('aria-expanded')).toBe('false')
  })

  it('키보드(Enter · Space)로 ⌄를 열면 그 묶음의 첫 링크로 초점이 가고, Esc는 닫고 초점을 ⌄로 돌린다', async () => {
    await mountApp({ path: '/' })
    toggle('우리 회사').element.focus()

    // 키보드로 누른 버튼의 click은 detail이 0이다
    await toggle('우리 회사').trigger('click', { detail: 0 })
    await flushPromises()

    expect(openColumns()).toEqual(['우리 회사'])
    expect(document.activeElement?.textContent.trim()).toBe('회사 프로필')

    await header().find('nav').trigger('keydown', { key: 'Escape' })

    expect(panel().exists()).toBe(false)
    expect(document.activeElement).toBe(toggle('우리 회사').element)
  })

  it('초점이 메뉴 · 패널 밖으로 나가면 닫히고, 안에서 옮기면 열린 채다', async () => {
    await mountApp({ path: '/' })
    await toggle('공고').trigger('click', { detail: 1 })

    await header()
      .find('nav')
      .trigger('focusout', { relatedTarget: column(0).find('a').element })
    expect(panel().exists()).toBe(true)

    await header().find('nav').trigger('focusout', { relatedTarget: document.body })
    expect(panel().exists()).toBe(false)
  })

  it('지금 보고 있는 화면 링크는 굵게 + aria-current="page"이고, 패널 링크를 누르면 그 화면으로 가며 닫힌다', async () => {
    await mountApp({ path: '/me/watches' })
    await menuItem(1).trigger('mouseenter')
    await vi.waitFor(() => expect(panel().exists()).toBe(true))

    const current = header().findAll('.app-header__panel-link[aria-current="page"]')
    expect(current.map((a) => a.text())).toEqual(['찜한 공고'])
    expect(current[0].classes()).toContain('app-header__panel-link--current')

    await column(1)
      .findAll('a')
      .find((a) => a.text() === '입찰 진행 보드')
      .trigger('click')

    await vi.waitFor(() => expect(wrapper.vm.$route.path).toBe('/plans'))
    expect(panel().exists()).toBe(false)
  })

  // BUG-1735: 「커뮤니티」 칸의 「내 활동」(/posts/mine)은 로그인했을 때만 있고, 그 화면에서는 그 항목만 현재 화면이다
  it('BUG-1735 비로그인 PC: 「커뮤니티」 칸은 게시판 · 기관 리뷰 둘뿐이고 /posts/mine 링크가 없다', async () => {
    await mountApp({ path: '/', restore: 'guest' })

    await menuItem(3).trigger('mouseenter')
    await vi.waitFor(() => expect(panel().exists()).toBe(true))

    expect(
      column(3)
        .findAll('a')
        .map((a) => [a.text(), a.attributes('href')]),
    ).toEqual([
      ['게시판', '/posts'],
      ['기관 리뷰', '/posts?tab=reviews'],
    ])
    expect(panel().find('a[href="/posts/mine"]').exists()).toBe(false)
  })

  it('BUG-1735 로그인 PC: /posts/mine에서는 패널의 「내 활동」만 현재 화면이고 「게시판」 · 「기관 리뷰」는 꺼진다', async () => {
    await mountApp({ path: '/posts/mine' })
    await menuItem(3).trigger('mouseenter')
    await vi.waitFor(() => expect(panel().exists()).toBe(true))

    const current = header().findAll('.app-header__panel-link[aria-current="page"]')
    expect(current.map((a) => a.text())).toEqual(['내 활동'])
    expect(current[0].classes()).toContain('app-header__panel-link--current')
  })

  it.each(['/posts', '/posts/7'])(
    'BUG-1735 로그인 PC: %s에서는 패널의 「게시판」만 현재 화면이고 「내 활동」은 꺼진다',
    async (path) => {
      await mountApp({ path })
      await menuItem(3).trigger('mouseenter')
      await vi.waitFor(() => expect(panel().exists()).toBe(true))

      // 「내 활동」 항목이 없는 지금도 이 테스트가 통과하지 않도록, 항목이 있는 것부터 확인한다
      expect(panel().find('a[href="/posts/mine"]').exists()).toBe(true)
      const current = header().findAll('.app-header__panel-link[aria-current="page"]')
      expect(current.map((a) => a.text())).toEqual(['게시판'])
    },
  )

  // FR-BID-01.20 A9: 열기 80ms · 닫기 150ms 지연. 열려 있는 동안 다른 메뉴로 옮기면 바로 바뀐다
  it('마우스를 올리면 80ms 뒤에 열리고, 나가면 150ms 뒤에 닫히며, 그 사이 다시 들어오면 닫히지 않는다', async () => {
    await mountApp({ path: '/' })
    vi.useFakeTimers()
    try {
      await menuItem(0).trigger('mouseenter')
      await vi.advanceTimersByTimeAsync(79)
      expect(panel().exists()).toBe(false)
      await vi.advanceTimersByTimeAsync(1)
      expect(panel().exists()).toBe(true)

      await menuItem(2).trigger('mouseenter')
      expect(openColumns()).toEqual(['우리 회사'])

      await header().find('nav').trigger('mouseleave')
      await vi.advanceTimersByTimeAsync(149)
      expect(panel().exists()).toBe(true)
      await panel().trigger('mouseenter')
      await vi.advanceTimersByTimeAsync(500)
      expect(panel().exists()).toBe(true)

      await header().find('nav').trigger('mouseleave')
      await vi.advanceTimersByTimeAsync(150)
      expect(panel().exists()).toBe(false)
    } finally {
      vi.useRealTimers()
    }
  })

  it('360: ⌄ 버튼과 패널이 없고 서랍은 그대로다', async () => {
    await mountApp({ path: '/', width: 360 })

    expect(header().find('button[aria-label$="하위 메뉴"]').exists()).toBe(false)
    expect(header().find('.app-header__menu-toggle').exists()).toBe(false)
    expect(header().find('[data-testid="header-menu-panel"]').exists()).toBe(false)
    expect(header().find('button[aria-label="메뉴 열기"]').exists()).toBe(true)
  })
})

// BUG-1681: 펼침 메뉴에서 칸 강조(세로 빛 띠)가 두 개 켜졌다. 판 안 칸에는 mouseenter · focusin 처리가 없어
// 처음 칸 --open + 새 칸 :hover(키보드는 :focus-within)가 겹쳤다. 강조는 --open 클래스 하나로만 칠하고,
// 판 칸 mouseenter · focusin이면 그 칸이, 판이 열린 채 위 메뉴(이름 링크 · ⌄)에 초점이 가도 그 메뉴 칸이 --open이 된다.
// jsdom은 :hover를 보지 못해 --open 칸(openColumns)으로 검사한다. CSS 쪽 기대는 AppHeaderPanelBand.spec.js.
describe('BUG-1681 펼침 메뉴 칸 강조는 하나만', () => {
  const panel = () => header().find('[data-testid="header-menu-panel"]')
  const toggle = (title) => header().find(`button[aria-label="${title} 하위 메뉴"]`)
  const menuItem = (index) => header().findAll('.app-header__menu-item')[index]
  const column = (index) => header().find(`[data-testid="header-panel-col-${index}"]`)
  const menuLink = (title) =>
    header()
      .findAll('nav a')
      .find((a) => a.text() === title)
  const GROUP_NAMES = ['공고', '입찰 관리', '우리 회사', '커뮤니티']
  const openColumns = () =>
    header()
      .findAll('.app-header__panel-col--open')
      .map((col) => GROUP_NAMES[Number(col.attributes('data-testid').split('-').pop())])

  // 위 메뉴 「입찰 관리」에 마우스를 올려 판을 연다 (닫혀 있으면 80ms 뒤 열린다)
  async function openByHoverOnBidManagement() {
    await menuItem(1).trigger('mouseenter')
    await vi.waitFor(() => expect(panel().exists()).toBe(true))
  }

  it('[1] 「입찰 관리」 호버로 연 뒤 판 안 「커뮤니티」 칸에 마우스를 올리면 켜진 칸은 「커뮤니티」 하나뿐이다', async () => {
    await mountApp({ path: '/' })
    await openByHoverOnBidManagement()
    expect(openColumns()).toEqual(['입찰 관리'])

    await column(3).trigger('mouseenter')

    expect(openColumns()).toEqual(['커뮤니티'])
  })

  it('[2] 판 안에서 칸 사이를 계속 옮기면 마지막으로 올린 칸 하나만 켜져 있다', async () => {
    await mountApp({ path: '/' })
    await openByHoverOnBidManagement()

    await column(3).trigger('mouseenter')
    await column(0).trigger('mouseenter')

    expect(openColumns()).toEqual(['공고'])
  })

  it('[2] 판 안 칸에서 마우스가 나가 빈 곳에 있어도 마지막 칸이 그대로 켜져 있다', async () => {
    await mountApp({ path: '/' })
    await openByHoverOnBidManagement()
    await column(3).trigger('mouseenter')

    await column(3).trigger('mouseleave')

    expect(panel().exists()).toBe(true)
    expect(openColumns()).toEqual(['커뮤니티'])
  })

  it('[3] ⌄를 키보드로 연 뒤 다른 칸의 링크로 초점이 옮겨 가면 그 칸 하나만 켜진다', async () => {
    await mountApp({ path: '/' })
    toggle('공고').element.focus()
    await toggle('공고').trigger('click', { detail: 0 })
    await flushPromises()
    expect(openColumns()).toEqual(['공고'])

    column(2).find('a').element.focus()
    await flushPromises()

    expect(document.activeElement?.textContent.trim()).toBe('회사 프로필')
    expect(openColumns()).toEqual(['우리 회사'])
  })

  it.each([
    ['⌄ 버튼', () => toggle('커뮤니티')],
    ['메뉴 이름 링크', () => menuLink('커뮤니티')],
  ])(
    '[4] 판이 열린 채 다른 위 메뉴의 %s에 초점이 가면 그 메뉴 칸 하나만 켜지고 판은 열려 있다',
    async (_name, target) => {
      await mountApp({ path: '/' })
      await toggle('공고').trigger('click', { detail: 1 })
      expect(openColumns()).toEqual(['공고'])

      target().element.focus()
      await flushPromises()

      expect(document.activeElement).toBe(target().element)
      expect(panel().exists()).toBe(true)
      expect(openColumns()).toEqual(['커뮤니티'])
    },
  )

  // 회귀: 판이 닫혀 있을 때 위 메뉴 초점만으로 판을 여는 동작은 지금도 하지 않는다
  it('[5] 판이 닫혀 있을 때 위 메뉴 링크에 초점만 주면 판이 열리지 않는다', async () => {
    await mountApp({ path: '/' })
    vi.useFakeTimers()
    try {
      menuLink('우리 회사').element.focus()
      await vi.advanceTimersByTimeAsync(500)

      expect(document.activeElement).toBe(menuLink('우리 회사').element)
      expect(panel().exists()).toBe(false)
      expect(openColumns()).toEqual([])
    } finally {
      vi.useRealTimers()
    }
  })

  // 회귀: 판 안 칸에 있다가 다른 위 메뉴로 돌아가 올리면 그 메뉴 칸 하나가 켜진다
  it('[6] 판 안 칸을 거친 뒤 다른 위 메뉴로 돌아가 마우스를 올리면 그 메뉴 칸 하나만 켜진다', async () => {
    await mountApp({ path: '/' })
    await openByHoverOnBidManagement()
    await column(3).trigger('mouseenter')

    await menuItem(2).trigger('mouseenter')

    expect(openColumns()).toEqual(['우리 회사'])
  })

  // 회귀: 메뉴 밖으로 나가면 강조 없음(판 닫힘). 현재 페이지 밑줄(aria-current)은 호버와 무관하게 그대로다
  it('[7] 메뉴 밖으로 나가 150ms가 지나면 켜진 칸이 없고 판이 닫히며, 현재 페이지 밑줄은 그대로다', async () => {
    await mountApp({ path: '/me' })
    vi.useFakeTimers()
    try {
      await menuItem(0).trigger('mouseenter')
      await vi.advanceTimersByTimeAsync(80)
      expect(panel().exists()).toBe(true)
      await column(3).trigger('mouseenter')

      await header().find('nav').trigger('mouseleave')
      await vi.advanceTimersByTimeAsync(150)

      expect(panel().exists()).toBe(false)
      expect(openColumns()).toEqual([])
      expect(menuLink('입찰 관리').classes()).toContain('app-header__menu--current')
      expect(menuLink('입찰 관리').attributes('aria-current')).toBe('true')
    } finally {
      vi.useRealTimers()
    }
  })
})
