// BUG-1787: 폭이 960을 넘나들어도 SectionShell 안쪽 화면은 없어지지 않고 그대로 살아 있어야 한다 (입력하던 글 유지, 다시 요청 없음).
// 왼쪽 메뉴 · 위쪽 탭 · 기준 시각 줄만 폭에 따라 달라진다.
import { flushPromises, mount } from '@vue/test-utils'
import { createPinia, setActivePinia } from 'pinia'
import { h, inject, onUnmounted } from 'vue'
import { afterEach, describe, expect, it } from 'vitest'
import { createMemoryHistory, createRouter } from 'vue-router'

import SectionShell from '@/components/layout/SectionShell.vue'
import { useAuthStore } from '@/stores/auth'
import { SECTION_COLLECTED_KEY } from '@/utils/sectionShell'

const originalWidth = window.innerWidth
async function setWidth(width) {
  window.innerWidth = width
  window.dispatchEvent(new Event('resize'))
  await new Promise((resolve) => setTimeout(resolve, 150))
  await flushPromises()
}

let setups
let unmounts
let reportCollected
const Inner = {
  setup() {
    setups += 1
    onUnmounted(() => (unmounts += 1))
    reportCollected = inject(SECTION_COLLECTED_KEY, null)
    return () => h('input', { 'data-testid': 'slot' })
  },
}

let wrapper
async function mountShell({ section, path, width }) {
  setups = 0
  unmounts = 0
  await setWidth(width)
  setActivePinia(createPinia())
  useAuthStore().setLogin({
    accessToken: 't',
    member: { id: 1, role: 'OWNER', name: '홍길동', companyId: 3, companyName: '한빛소프트' },
  })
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
      '/companies/3',
      '/me/follows',
      '/me/notifications',
      '/me/notifications/settings',
      '/me/account',
    ].map((p) => ({ path: p, component: { render: () => null } })),
  })
  router.push(path)
  await router.isReady()
  wrapper = mount(SectionShell, {
    props: { section },
    slots: { default: Inner },
    global: { plugins: [router] },
    attachTo: document.body,
  })
  await flushPromises()
}

afterEach(async () => {
  wrapper?.unmount()
  wrapper = undefined
  await setWidth(originalWidth)
})

const input = () => wrapper.find('[data-testid="slot"]')

describe('BUG-1787 SectionShell 폭 변경', () => {
  it.each([
    ['넓게_1920에서_좁게_900을_거쳐_다시_1920으로', [1920, 900, 1920]],
    ['좁게_360에서_넓게_1280을_거쳐_다시_360으로', [360, 1280, 360]],
    ['경계_960에서_959를_거쳐_다시_960으로', [960, 959, 960]],
  ])('%s_바꿔도_안쪽_화면이_그대로다', async (_, [start, ...next]) => {
    await mountShell({ section: 'mypage', path: '/me/account', width: start })
    const node = input().element
    await input().setValue('입력하던 글')

    for (const width of next) {
      await setWidth(width)
      expect(input().element.value, `${width}px 입력한 글`).toBe('입력하던 글')
      expect(input().element, `${width}px 같은 DOM 노드`).toBe(node)
      expect(setups, `${width}px setup 횟수`).toBe(1)
      expect(unmounts, `${width}px unmounted 횟수`).toBe(0)
    }
  })

  it.each([
    ['bids', '/bids'],
    ['manage', '/me'],
    ['company', '/company'],
    ['mypage', '/me/account'],
  ])('%s_묶음에서_폭을_좁혀도_입력한_글이_남는다', async (section, path) => {
    await mountShell({ section, path, width: 1920 })
    await input().setValue('입력하던 글')

    await setWidth(900)

    expect(input().element.value).toBe('입력하던 글')
    expect(setups).toBe(1)
  })

  it('기준_시각을_넘긴_뒤_폭을_바꾸면_넓을_때는_상자만_좁을_때는_한_줄만_보인다', async () => {
    await mountShell({ section: 'bids', path: '/bids', width: 1920 })
    reportCollected('2026-12-03T10:00:00+09:00')
    await flushPromises()

    for (const width of [1920, 900, 1920]) {
      await setWidth(width)
      const wide = width >= 960
      expect(wrapper.findAll('[data-testid="section-collected"]')).toHaveLength(1)
      expect(wrapper.find('.side-nav [data-testid="section-collected"]').exists()).toBe(wide)
      expect(wrapper.find('.section-shell__collected-line').exists()).toBe(!wide)
      expect(wrapper.find('[data-testid="section-collected"]').text()).toContain(
        '기준 시각 12/03 10:00',
      )
      expect(setups, `${width}px setup 횟수`).toBe(1)
    }
  })

  it('폭을_바꾸면_메뉴와_탭이_맞바뀌고_좁을_때는_탭_기준_시각_안쪽_화면_순서다', async () => {
    await mountShell({ section: 'bids', path: '/bids', width: 1920 })

    for (const width of [1920, 900, 1920]) {
      await setWidth(width)
      // 폭을 바꾼 뒤 안쪽 화면이 새로 만들어져도(수정 전) 이 보호 테스트는 배치만 본다
      reportCollected('2026-12-03T10:00:00+09:00')
      await flushPromises()
      const wide = width >= 960
      expect(wrapper.find('.side-nav').exists()).toBe(wide)
      expect(wrapper.find('.section-shell__body').exists()).toBe(wide)
      expect(wrapper.find('.section-shell__tabs').exists()).toBe(!wide)
      expect(wrapper.find('[data-testid="section-main-stacked"]').exists()).toBe(!wide)
      const order = wrapper
        .findAll('.section-shell__tabs, .section-shell__collected-line, [data-testid="slot"]')
        .map((el) => el.classes()[0] ?? el.attributes('data-testid'))
      expect(order).toEqual(
        wide ? ['slot'] : ['section-shell__tabs', 'section-shell__collected-line', 'slot'],
      )
    }
  })
})
