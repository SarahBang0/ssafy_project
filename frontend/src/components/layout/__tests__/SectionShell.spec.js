import { flushPromises, mount } from '@vue/test-utils'
import { createPinia, setActivePinia } from 'pinia'
import { h, inject } from 'vue'
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest'
import { createMemoryHistory, createRouter } from 'vue-router'

import { getConditions } from '@/api/companies'
import SectionShell from '@/components/layout/SectionShell.vue'
import shellSource from '@/components/layout/SectionShell.vue?raw'
import { useAuthStore } from '@/stores/auth'
import { SECTION_COLLECTED_KEY } from '@/utils/sectionShell'

vi.mock('@/api/companies')

const originalWidth = window.innerWidth
async function setWidth(width) {
  window.innerWidth = width
  window.dispatchEvent(new Event('resize'))
  await new Promise((resolve) => setTimeout(resolve, 150))
}

const CONDITIONS = {
  includeKeywords: ['챗봇', '민원', '홈페이지'],
  excludeKeywords: ['유지보수'],
  budgetMin: 50000000,
  budgetMax: null,
  categories: ['정보시스템 개발'],
  negotiationOnly: false,
}

let wrapper
async function mountShell({
  section = 'manage',
  path = '/me',
  width = 1280,
  loggedIn = true,
  slot = '<p data-testid="slot">본문</p>',
} = {}) {
  await setWidth(width)
  setActivePinia(createPinia())
  if (loggedIn)
    useAuthStore().setLogin({
      accessToken: 't',
      member: { id: 1, role: 'OWNER', name: '홍길동', companyId: 3, companyName: '한빛소프트' },
    })
  const page = { render: () => null }
  const router = createRouter({
    history: createMemoryHistory(),
    routes: [
      '/bids',
      '/recommended',
      '/me',
      '/me/watches',
      '/plans',
      '/company',
      '/company/conditions',
      '/me/follows',
      '/me/notifications',
      '/me/notifications/settings',
      '/me/account',
    ].map((p) => ({ path: p, component: page })),
  })
  router.push(path)
  await router.isReady()
  wrapper = mount(SectionShell, {
    props: { section },
    slots: { default: slot },
    global: { plugins: [router] },
    attachTo: document.body,
  })
  await flushPromises()
  return router
}

beforeEach(() => {
  vi.mocked(getConditions).mockReset()
  vi.mocked(getConditions).mockResolvedValue(CONDITIONS)
})
afterEach(async () => {
  wrapper?.unmount()
  wrapper = undefined
  await setWidth(originalWidth)
})

const lnbLinks = () => wrapper.findAll('nav a')

describe('FR-MYPAGE-01.7 SectionShell', () => {
  it('[3] 머리띠에 묶음 제목 · 한 줄 설명이 있고 본문(slot)을 그린다. 경로 줄은 없다', async () => {
    await mountShell({ section: 'bids', path: '/bids' })

    expect(wrapper.find('.section-shell__title').text()).toBe('공고')
    expect(wrapper.find('.section-shell__desc').text()).toContain('나라장터')
    expect(wrapper.find('[data-testid="slot"]').exists()).toBe(true)
    expect(wrapper.find('[aria-label="경로"]').exists()).toBe(false)
    expect(wrapper.text()).not.toContain('홈 ›')
  })

  it('[1][2] PC: LNB 머리는 묶음 이름, 항목은 시안 순서이고 지금 항목만 aria-current="page"와 선택 표시다', async () => {
    await mountShell({ section: 'manage', path: '/me/watches' })

    expect(wrapper.find('.side-nav__head').text()).toBe('입찰 관리')
    expect(
      lnbLinks().map((a) => [a.text(), a.attributes('href'), a.attributes('aria-current')]),
    ).toEqual([
      ['입찰 현황', '/me', undefined],
      ['찜한 공고', '/me/watches', 'page'],
      ['입찰 진행 보드', '/plans', undefined],
    ])
    const selected = wrapper.findAll('.side-nav__group--selected')
    expect(selected.map((g) => g.text())).toEqual(['찜한 공고'])
    // 하위 메뉴가 없으면 화살표도 없다
    expect(wrapper.find('nav .lucide-chevron-right').exists()).toBe(false)
  })

  it('[2] 항목을 누르면 그 주소로 가고 지금 항목 표시가 따라간다', async () => {
    const router = await mountShell({ section: 'company', path: '/company' })

    await lnbLinks()
      .find((a) => a.text() === '관심 기업')
      .trigger('click')
    await flushPromises()

    expect(router.currentRoute.value.path).toBe('/me/follows')
    expect(
      lnbLinks()
        .find((a) => a.text() === '관심 기업')
        .attributes('aria-current'),
    ).toBe('page')
    expect(
      lnbLinks()
        .find((a) => a.text() === '회사 프로필')
        .attributes('aria-current'),
    ).toBeUndefined()
  })

  // FR-MYPAGE-01.11 (디자이너 검수 12/08): LNB 아래 「맞춤 조건 요약」을 없애고, 공고 · 입찰 관리 묶음에는
  // 「기준 시각 MM/DD HH:mm」 + 수집 안내 상자를 둔다. 시각은 안쪽 화면이 응답 collectedAt을 넘긴다 (360은 목록 위 한 줄).
  let reportCollected
  const Inner = {
    setup() {
      reportCollected = inject(SECTION_COLLECTED_KEY, null)
      return () => h('p', { 'data-testid': 'slot' }, '본문')
    },
  }
  const COLLECT_NOTE = '나라장터 공공데이터를 2시간마다 수집하여 갱신합니다'

  it('[4] 입찰 관리: 「맞춤 조건 요약」이 없고 조건도 부르지 않는다', async () => {
    await mountShell({ section: 'manage', path: '/me' })

    expect(wrapper.text()).not.toContain('맞춤 조건 요약')
    expect(wrapper.find('[data-testid="section-conditions"]').exists()).toBe(false)
    expect(getConditions).not.toHaveBeenCalled()
  })

  it.each([
    ['bids', '/bids'],
    ['manage', '/me'],
  ])(
    '[4] %s: 안쪽 화면이 기준 시각을 넘기면 LNB 아래 상자에 「기준 시각 12/03 10:00」과 수집 안내가 보인다',
    async (section, path) => {
      await mountShell({ section, path, slot: Inner })
      expect(wrapper.find('[data-testid="section-collected"]').exists()).toBe(false)

      reportCollected('2026-12-03T10:00:00+09:00')
      await flushPromises()

      const box = wrapper.find('.side-nav [data-testid="section-collected"]')
      expect(box.text()).toContain('기준 시각 12/03 10:00')
      expect(box.text()).toContain(COLLECT_NOTE)
    },
  )

  // FR-MATCH-02.7 R2: 상자 설명은 「2시간마다 수집하여」 / 「갱신합니다」 두 줄로 끊긴다 (360 한 줄 문구는 아래 테스트 그대로)
  it('[R2] LNB 상자 설명은 「2시간마다 수집하여」와 「갱신합니다」가 따로 끊기는 두 덩어리다', async () => {
    await mountShell({ section: 'bids', path: '/bids', slot: Inner })
    reportCollected('2026-12-03T10:00:00+09:00')
    await flushPromises()

    const note = wrapper.find('.side-nav [data-testid="section-collected-note"]')
    expect(note.find('.section-shell__note-nowrap').text()).toBe('2시간마다 수집하여')
    expect(note.find('.section-shell__note-end').text()).toBe('갱신합니다')
    expect(note.text()).toBe(COLLECT_NOTE)
  })

  it('[4] 기준 시각은 KST로 보이고, 같은 묶음에서 다시 넘기면 새 값으로 바뀐다', async () => {
    await mountShell({ section: 'bids', path: '/bids', slot: Inner })

    reportCollected('2026-12-03T01:05:00Z')
    await flushPromises()
    expect(wrapper.find('[data-testid="section-collected"]').text()).toContain(
      '기준 시각 12/03 10:05',
    )

    reportCollected('2026-12-08T10:00:00+09:00')
    await flushPromises()
    expect(wrapper.find('[data-testid="section-collected"]').text()).toContain(
      '기준 시각 12/08 10:00',
    )
  })

  it('[4] 읽을 수 없는 값이면 상자가 없다', async () => {
    await mountShell({ section: 'bids', path: '/bids', slot: Inner })

    reportCollected('아님')
    await flushPromises()

    expect(wrapper.find('[data-testid="section-collected"]').exists()).toBe(false)
  })

  it('[4] 우리 회사 묶음은 기준 시각을 넘겨도 상자가 없고 조건도 부르지 않는다', async () => {
    await mountShell({ section: 'company', path: '/company', slot: Inner })
    reportCollected?.('2026-12-03T10:00:00+09:00')
    await flushPromises()

    expect(wrapper.find('[data-testid="section-collected"]').exists()).toBe(false)
    expect(getConditions).not.toHaveBeenCalled()
  })

  it('[4] 360px: LNB가 없으면 목록 위에 연한 작은 글자 한 줄로 보인다', async () => {
    await mountShell({ section: 'bids', path: '/bids', width: 360, slot: Inner })
    reportCollected('2026-12-03T10:00:00+09:00')
    await flushPromises()

    const line = wrapper.find('[data-testid="section-collected"]')
    expect(line.classes()).toContain('section-shell__collected-line')
    expect(line.text()).toBe(`기준 시각 12/03 10:00 · ${COLLECT_NOTE}`)
    // 목록(본문)보다 앞에 있다
    const slot = wrapper.find('[data-testid="slot"]').element
    expect(
      line.element.compareDocumentPosition(slot) & Node.DOCUMENT_POSITION_FOLLOWING,
    ).toBeTruthy()
  })

  it('[5] 360px: LNB 대신 위쪽 탭(같은 항목)이고 지금 탭이 aria-current="page"다', async () => {
    await mountShell({ section: 'bids', path: '/recommended', width: 360 })

    expect(wrapper.find('.side-nav').exists()).toBe(false)
    const tabs = wrapper.findAll('.section-shell__tabs a')
    expect(tabs.map((a) => [a.text(), a.attributes('aria-current')])).toEqual([
      ['전체 공고', undefined],
      ['맞춤 공고', 'page'],
    ])
    expect(wrapper.find('[data-testid="slot"]').exists()).toBe(true)
  })

  it('[#978] 360px: 본문은 좌우 여백이 있는 쌓기 칸 안에 있다 (PC는 쌓기 칸이 없다)', async () => {
    await mountShell({ section: 'manage', path: '/me', width: 360 })
    const slot = wrapper.find('[data-testid="slot"]')
    expect(slot.element.parentElement.classList).toContain('section-shell__main--stacked')
    wrapper.unmount()

    await mountShell({ section: 'manage', path: '/me', width: 1280 })
    expect(wrapper.find('[data-testid="section-main-stacked"]').exists()).toBe(false)
    expect(wrapper.find('[data-testid="slot"]').element.parentElement.classList).toContain(
      'section-shell__main',
    )
  })

  // FR-USER-03.16 (디자인 시안 v2 E1, 12/08 예진): 내 정보 · 알림이 마이페이지 묶음 틀에 들어옴
  it('마이페이지: 띠 제목 · LNB(알림 · 내 정보)이고 「내 활동」은 없으며, LNB 아래에 이름 · 역할 · 회사 상자가 있고 조건은 부르지 않는다', async () => {
    await mountShell({ section: 'mypage', path: '/me/notifications' })

    expect(wrapper.find('.section-shell__title').text()).toBe('마이페이지')
    expect(lnbLinks().map((a) => [a.text(), a.attributes('href')])).toEqual([
      ['알림', '/me/notifications'],
      ['알림 설정', '/me/notifications/settings'],
      ['내 정보', '/me/account'],
    ])
    expect(wrapper.text()).not.toContain('내 활동')
    expect(wrapper.find('[aria-current="page"]').text()).toBe('알림')
    const box = wrapper.find('[data-testid="section-me"]')
    expect(box.findAll('p').map((p) => p.text())).toEqual(['홍길동 · 대표', '한빛소프트'])
    expect(wrapper.find('[data-testid="section-conditions"]').exists()).toBe(false)
    expect(getConditions).not.toHaveBeenCalled()
  })

  // FR-NOTI-04.7: 설정 주소에서는 「알림 설정」만, 알림함 주소에서는 「알림」만 현재 표시 (PC LNB와 360 탭 모두)
  it.each([
    ['/me/notifications/settings', '알림 설정'],
    ['/me/notifications', '알림'],
  ])('마이페이지 %s → LNB와 360 탭 모두 「%s」만 aria-current="page"다', async (path, label) => {
    await mountShell({ section: 'mypage', path })
    const current = () => wrapper.findAll('a[aria-current="page"]').map((a) => a.text())
    expect(current()).toEqual([label])
    wrapper.unmount()

    await mountShell({ section: 'mypage', path, width: 360 })
    expect(wrapper.findAll('.section-shell__tabs a').map((a) => a.text())).toEqual([
      '알림',
      '알림 설정',
      '내 정보',
    ])
    expect(current()).toEqual([label])
  })

  // 테스트는 CSS를 그리지 않아 스타일 글자를 읽는다
  it('좁은 폭 위쪽 탭의 청록 선은 둥근 3px이고 회색 선(안쪽 그림자)을 덮는다 (FR-NOTI-02.12)', () => {
    expect(shellSource).toMatch(
      /\.section-shell__tabs \{[^}]*padding: 0 var\(--page-pad\) 1px;[^}]*box-shadow: inset 0 -1px 0 var\(--line\);/,
    )
    expect(shellSource).toMatch(
      /\.section-shell__tab--active::after \{[^}]*bottom: -1px;[^}]*height: 3px;\s*border-radius: 999px;\s*background: var\(--accent-strong\);/,
    )
  })

  it('우리 회사: LNB 아래에 회사 이름과 「회사 화면에서 보기」(/companies/내 회사) 상자가 있고, 대표가 아니면 「대표만 고칠 수 있습니다」가 붙는다', async () => {
    await mountShell({ section: 'company', path: '/me/follows' })

    let box = wrapper.find('[data-testid="section-company"]')
    expect(box.findAll('p').map((p) => p.text())).toEqual(['한빛소프트'])
    expect(box.find('a').text()).toBe('회사 화면에서 보기 ›')
    expect(box.find('a').attributes('href')).toBe('/companies/3')

    useAuthStore().member.role = 'MEMBER'
    await flushPromises()
    box = wrapper.find('[data-testid="section-company"]')
    expect(box.findAll('p').map((p) => p.text())).toEqual(['한빛소프트', '대표만 고칠 수 있습니다'])
  })
})

// FR-BID-02.26 4번(배포 검수 33): 찰떡 숨쉬기는 CSS라 jsdom이 그리지 않아 소스로 본다. 모양은 캡처.
describe('SectionShell 머리띠 찰떡 숨쉬기 (FR-BID-02.26)', () => {
  it('찰떡은 98% ↔ 102%를 4초에 오가고, 동작 줄이기면 멈춘다', () => {
    const keyframes =
      shellSource.match(/@keyframes section-shell-breathe \{[\s\S]*?\n\}/)?.[0] ?? ''
    expect(keyframes).toContain('scale(0.98)')
    expect(keyframes).toContain('scale(1.02)')
    expect(shellSource).toMatch(
      /\.section-shell__mascot \{[^}]*animation: section-shell-breathe 4s ease-in-out infinite;/,
    )
    expect(shellSource).toMatch(
      /@media \(prefers-reduced-motion: reduce\) \{\s*\.section-shell__mascot \{\s*animation: none;/,
    )
  })
})
