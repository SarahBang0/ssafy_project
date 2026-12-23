// FR-BID-01.61 7번 (12/18 14:38 예진 캡처 표시 ①~⑥): 홈 히어로(첫 칸)에서만 표시를 지나는 궤도 0 · 1을 뺀다.
// 크롬 실측(1936×1254, 로그인 전)에서 ① · ⑥은 궤도 1, ③ · ④ · ⑤는 궤도 0이 지난다. 빛(번짐) · 빛 점 · 남는 궤도 · 다른 칸 · 다른 화면은 그대로.
import { mount } from '@vue/test-utils'
import { afterEach, describe, expect, it, vi } from 'vitest'
import { nextTick, reactive } from 'vue'
import { routeLocationKey } from 'vue-router'

import SiteBackdrop from '@/components/layout/SiteBackdrop.vue'

const FULL = ['0.55', '0.4', '0.35', '0.3']

// 칸 수는 붙은 뒤(onMounted) 다시 세므로 한 번 그린 뒤에 읽는다
async function mountAt(name) {
  // 페이지 높이 2,500 · 화면 높이(jsdom 768) → 칸 4개
  vi.spyOn(HTMLElement.prototype, 'getBoundingClientRect').mockReturnValue({ height: 2500 })
  const wrapper = mount(SiteBackdrop, {
    global: {
      provide: { [routeLocationKey]: reactive({ name, path: name === 'home' ? '/' : '/bids' }) },
    },
  })
  await nextTick()
  return wrapper
}
const opacities = (tile) =>
  tile.findAll('ellipse.site-backdrop__orbit').map((e) => e.attributes('stroke-opacity'))

describe('홈 히어로 칸 궤도 선 빼기 (FR-BID-01.61)', () => {
  afterEach(() => vi.restoreAllMocks())

  it('[6] 홈 첫 칸은 궤도 0 · 1을 빼 4개 → 2개, 남은 궤도 2 · 3은 진하기 그대로(0.35 · 0.3)', async () => {
    const tiles = (await mountAt('home')).findAll('[data-testid="site-backdrop-tile"]')
    expect(tiles).toHaveLength(4)
    expect(opacities(tiles[0])).toEqual(['0.35', '0.3'])
  })

  it('[7] 홈 첫 칸도 빛 덩어리 3개 · 빛 점 20개는 그대로', async () => {
    const first = (await mountAt('home')).find('[data-testid="site-backdrop-tile"]')
    expect(first.findAll('.site-backdrop__blob')).toHaveLength(3)
    expect(first.findAll('circle.site-backdrop__dot')).toHaveLength(20)
  })

  it('[8] 홈 둘째 칸부터(다른 구역)는 궤도 4개 원래 진하기', async () => {
    const tiles = (await mountAt('home')).findAll('[data-testid="site-backdrop-tile"]')
    expect(tiles).toHaveLength(4)
    tiles.slice(1).forEach((tile) => expect(opacities(tile)).toEqual(FULL))
  })

  it('[9] 다른 화면은 첫 칸도 궤도 4개 원래 진하기', async () => {
    const first = (await mountAt('bids')).find('[data-testid="site-backdrop-tile"]')
    expect(opacities(first)).toEqual(FULL)
  })

  // FR-BID-01.71: 홈이 아닌 화면만 빛 층 · 선 층에 덮개를 따로 건다 (진하기는 크롬 캡처로 본다)
  it('[10] 빛 덩어리를 진하게 여는 클래스는 홈에는 없고 다른 화면에만 있다', async () => {
    expect((await mountAt('home')).classes()).not.toContain('site-backdrop--open')
    expect((await mountAt('bids')).classes()).toContain('site-backdrop--open')
  })
})
