// FR-BID-01.61 (12/18 예진 5548 확인 뒤 보완): 홈 히어로(첫 칸)에서만 궤도 선을 줄이고 더 연하게. 빛(번짐) · 빛 점 · 다른 칸 · 다른 화면은 그대로.
// 크롬 실측(1920 · 1280 · 2560, 로그인 전 · 후)에서 왼쪽 글자 덩어리 뒤를 지나는 선은 궤도 0 · 2였다(1 · 3은 거의 안 지남).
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

describe('홈 히어로 칸 궤도 선 줄이기 (FR-BID-01.61)', () => {
  afterEach(() => vi.restoreAllMocks())

  it('[6] 홈 첫 칸은 글자 뒤를 지나는 궤도 0 · 2를 빼 4개 → 2개, 남은 선은 진하기 절반(0.4 → 0.2, 0.3 → 0.15)', async () => {
    const tiles = (await mountAt('home')).findAll('[data-testid="site-backdrop-tile"]')
    expect(tiles).toHaveLength(4)
    expect(opacities(tiles[0])).toEqual(['0.2', '0.15'])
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
})
