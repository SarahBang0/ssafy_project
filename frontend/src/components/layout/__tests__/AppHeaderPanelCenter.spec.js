import { flushPromises, mount } from '@vue/test-utils'
import { createPinia, setActivePinia } from 'pinia'
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest'
import { createMemoryHistory, createRouter } from 'vue-router'

import { refresh } from '@/api/auth'
import App from '@/App.vue'
import { requireAuth, waitForAuthRestore } from '@/router'
import { headerRoutes } from './headerTestUtils'

vi.mock('@/api/auth')

// FR-BID-01.65 1-1 · 1-3 · 6: 펼침 메뉴 열을 메뉴 가운데에, 열린 메뉴 아래 청록 선, 계정 메뉴 띄움
const member = {
  id: 1,
  name: '홍길동',
  email: 'a@b.com',
  role: 'OWNER',
  companyId: 10,
  companyName: '한빛소프트',
}
const originalWidth = window.innerWidth
let wrapper

async function mountApp() {
  window.innerWidth = 1280
  window.dispatchEvent(new Event('resize'))
  await new Promise((resolve) => setTimeout(resolve, 150))
  const pinia = createPinia()
  setActivePinia(pinia)
  vi.mocked(refresh).mockResolvedValue({ accessToken: 'tok', member })
  const history = createMemoryHistory()
  history.replace('/')
  const router = createRouter({ history, routes: headerRoutes() })
  router.beforeEach(waitForAuthRestore)
  router.beforeEach(requireAuth)
  wrapper = mount(App, { global: { plugins: [pinia, router] }, attachTo: document.body })
  await flushPromises()
  await router.isReady()
}

const header = () => wrapper.find('header')
const menuItem = (index) => header().findAll('.app-header__menu-item')[index]

// 메뉴 칸(.app-header__menu-item)의 자리를 흉내 낸다: 1280 실측 가운데 386 · 509 · 648 · 784, 칸 폭은 이름 + ⌄ (여기서는 60 · 70 · 80 · 60)
const ITEM_BOX = [
  { left: 356, width: 60 },
  { left: 474, width: 70 },
  { left: 608, width: 80 },
  { left: 754, width: 60 },
]

beforeEach(() => {
  vi.spyOn(HTMLElement.prototype, 'getBoundingClientRect').mockImplementation(function () {
    const index = [...(this.parentElement?.children ?? [])].indexOf(this)
    const box = this.classList.contains('app-header__menu-item') ? ITEM_BOX[index] : null
    const left = box?.left ?? 0
    const width = box?.width ?? 0
    return { left, width, right: left + width, top: 0, bottom: 0, height: 0, x: left, y: 0 }
  })
})

afterEach(() => {
  vi.restoreAllMocks()
  wrapper?.unmount()
  wrapper = undefined
  window.innerWidth = originalWidth
})

describe('FR-BID-01.65 1-1 펼침 메뉴 열 가운데 맞춤', () => {
  it('열 가운데가 메뉴 가운데와 같고, 폭은 이웃 메뉴 가운데까지 거리 중 짧은 쪽이다', async () => {
    await mountApp()
    await menuItem(1).trigger('mouseenter')
    await vi.waitFor(() =>
      expect(header().find('[data-testid="header-menu-panel"]').exists()).toBe(true),
    )

    const centers = ITEM_BOX.map((b) => b.left + b.width / 2)
    const widths = [123, 123, 136, 136]
    const cols = [0, 1, 2, 3].map((i) => header().find(`[data-testid="header-panel-col-${i}"]`))
    expect(cols.map((c) => parseFloat(c.element.style.width))).toEqual(widths)

    // 열 왼쪽 = 안쪽 왼쪽 여백 + 앞 열들의 폭 + 틈
    let left = parseFloat(header().find('.app-header__panel-inner').element.style.paddingLeft)
    cols.forEach((col, i) => {
      left += parseFloat(col.element.style.marginLeft || '0')
      expect(left + widths[i] / 2).toBe(centers[i])
      left += widths[i]
    })
  })
})

describe('FR-BID-01.65 1-3 열린 메뉴 아래 청록 선', () => {
  it('열린 메뉴에만 선 클래스가 있고 닫히면 없다', async () => {
    await mountApp()
    const open = () => header().findAll('.app-header__menu-item--open')
    expect(open()).toHaveLength(0)

    await menuItem(2).trigger('mouseenter')
    await vi.waitFor(() => expect(open()).toHaveLength(1))
    expect(open()[0].element).toBe(menuItem(2).element)

    await header().find('nav').trigger('mouseleave')
    await vi.waitFor(() => expect(open()).toHaveLength(0))
  })
})

describe('FR-BID-01.65 6 계정 메뉴', () => {
  // FR-REVIEW-06.6 9가 offset 8을 바꿨다: 헤더 아래 끝에서 12px (버튼 아래 남는 12.5 + 12, 너비 1024의 헤더 73)
  it('v-menu가 헤더 아래 끝에서 12px 떨어지는 offset이다 (알림 종과 같음)', async () => {
    await mountApp()
    const menus = wrapper.findAllComponents({ name: 'VMenu' })
    const account = menus.find((m) => m.find('button[aria-label="내 계정"]').exists())
    expect(account, '계정 v-menu').toBeTruthy()
    expect(Number(account.props('offset'))).toBe(24.5)
  })
})
