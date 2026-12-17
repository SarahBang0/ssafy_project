import { mount } from '@vue/test-utils'
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest'
import { createMemoryHistory, createRouter } from 'vue-router'

import HomePickCards from '@/components/home/HomePickCards.vue'
import pickSource from '@/components/home/HomePickCards.vue?raw'
import { useChatStore } from '@/stores/chat'

const scene = vi.hoisted(() => ({ start: vi.fn() }))
vi.mock('@/components/home/heroScene.js', () => ({ startHeroScene: scene.start }))

// FR-BID-01.21 (C2 · C3): 추천 공고 카드 넘김 · 멈춤 · 막대 · 말풍선
// FR-BID-01.31: 5초 넘김 · 앞 카드 위에서만 멈춤 · 3D 찰떡 · 끌었으면 챗봇 안 열림

const NOW = new Date('2026-12-09T10:00:00+09:00')
const BIDS = [1, 2, 3].map((n) => ({
  bidNoticeNo: `R26BK0000000${n}`,
  title: `맞춤 공고 ${n}`,
  demandAgencyName: '서울특별시교육청',
  estimatedPrice: 120000000,
  budgetAmount: null,
  closeAt: '2026-12-12T18:00:00+09:00',
}))

// 5초 + 찰떡 뜀(360ms) + 앞 카드가 밀려 나감(450ms)
const ONE_STEP = 5000 + 360 + 450

let wrapper

// reduce: 동작 줄이기, wide: 960px 이상 (기본은 좁은 화면이라 3D를 부르지 않는다)
function setMotion(reduce, wide = false) {
  window.matchMedia = vi.fn((query) => ({
    matches: query.includes('min-width') ? wide : reduce,
    addEventListener() {},
    removeEventListener() {},
  }))
}

function setWebGL(on) {
  if (on) {
    window.WebGLRenderingContext = function WebGLRenderingContext() {}
    vi.spyOn(window.HTMLCanvasElement.prototype, 'getContext').mockReturnValue({})
  } else {
    delete window.WebGLRenderingContext
  }
}

function mountCards(bids = BIDS) {
  const router = createRouter({
    history: createMemoryHistory(),
    routes: [{ path: '/:pathMatch(.*)*', component: { template: '<div />' } }],
  })
  wrapper = mount(HomePickCards, { props: { bids, now: NOW }, global: { plugins: [router] } })
  return wrapper
}

const frontTitle = (w) => w.find('article:not([aria-hidden]) .pick__title').text()
const frontCard = (w) => w.find('article:not([aria-hidden])')
const mouse = { pointerType: 'mouse' }
// FR-BID-01.45: 「01 / 03」 쪽 글자 대신 선(slider)의 값 글자, 일시정지 버튼은 원 버튼
const count = (w) => w.find('[role="slider"]').attributes('aria-valuetext')
const toggleButton = (w) => w.find('.ui-rail-dots__knob')

// jsdom에는 PointerEvent가 없을 수 있어 MouseEvent에 pointerType을 붙여 쓴다
function pointerOnWindow(type, pointerType, clientX, clientY) {
  const event = new MouseEvent(type, { clientX, clientY })
  Object.defineProperty(event, 'pointerType', { value: pointerType })
  window.dispatchEvent(event)
}

async function mount3d() {
  setMotion(false, true)
  setWebGL(true)
  scene.start.mockResolvedValue(() => {})
  const w = mountCards()
  await vi.advanceTimersByTimeAsync(1000)
  expect(w.find('.pick__mochi--3d').exists()).toBe(true)
  return w
}

beforeEach(() => {
  vi.useFakeTimers()
  setMotion(false)
})

afterEach(() => {
  wrapper?.unmount()
  wrapper = undefined
  vi.useRealTimers()
  vi.restoreAllMocks()
  scene.start.mockReset()
  delete window.matchMedia
  delete window.WebGLRenderingContext
})

describe('HomePickCards 넘김 (FR-BID-01.21)', () => {
  it('처음엔 첫 카드가 앞이고 slider 「1 / 3」이며, 5초 뒤 다음 카드가 앞으로 온다 (마지막 다음은 처음)', async () => {
    const w = mountCards()
    expect(frontTitle(w)).toBe('맞춤 공고 1')
    expect(count(w)).toBe('1 / 3')

    await vi.advanceTimersByTimeAsync(4900)
    expect(frontTitle(w)).toBe('맞춤 공고 1')

    await vi.advanceTimersByTimeAsync(ONE_STEP - 4900)
    expect(frontTitle(w)).toBe('맞춤 공고 2')
    expect(count(w)).toBe('2 / 3')

    await vi.advanceTimersByTimeAsync(ONE_STEP * 2)
    expect(frontTitle(w)).toBe('맞춤 공고 1')
  })

  it('앞 카드 위에 마우스를 올리면 멈추고 내리면 다시 센다', async () => {
    const w = mountCards()

    await frontCard(w).trigger('pointerenter', mouse)
    await vi.advanceTimersByTimeAsync(ONE_STEP * 2)
    expect(frontTitle(w)).toBe('맞춤 공고 1')

    await frontCard(w).trigger('pointerleave', mouse)
    await vi.advanceTimersByTimeAsync(ONE_STEP)
    expect(frontTitle(w)).toBe('맞춤 공고 2')
  })

  it('움직임 줄이기면 자동 넘김 없이 첫 카드만 보이고, 버튼은 「재생」이다', async () => {
    setMotion(true)
    const w = mountCards()

    await vi.advanceTimersByTimeAsync(ONE_STEP * 3)

    expect(frontTitle(w)).toBe('맞춤 공고 1')
    expect(toggleButton(w).attributes('aria-label')).toBe('자동 넘김 재생')
  })

  it('앞 카드 제목은 공고 상세 링크다 (뒤 카드에는 링크가 없다)', () => {
    const w = mountCards()

    expect(w.findAll('article a')).toHaveLength(1)
    expect(w.find('article a').attributes('href')).toBe('/bids/R26BK00000001')
  })

  it('원 버튼을 누르면 aria-label이 바뀌고 자동 넘김이 멈춘다', async () => {
    const w = mountCards()
    const toggle = toggleButton(w)
    expect(toggle.attributes('aria-label')).toBe('자동 넘김 멈춤')

    await toggle.trigger('click')
    expect(toggle.attributes('aria-label')).toBe('자동 넘김 재생')
    await vi.advanceTimersByTimeAsync(ONE_STEP * 2)
    expect(frontTitle(w)).toBe('맞춤 공고 1')

    await toggle.trigger('click')
    expect(toggle.attributes('aria-label')).toBe('자동 넘김 멈춤')
  })

  it('선(slider)에서 방향키로 카드를 직접 넘긴다', async () => {
    const w = mountCards()

    await w.find('[role="slider"]').trigger('keydown', { key: 'ArrowRight' })

    expect(frontTitle(w)).toBe('맞춤 공고 2')
    expect(count(w)).toBe('2 / 3')
  })

  it('말풍선에는 → 가 없고, 누르면 지금 앞 카드 공고로 챗봇이 열린다', async () => {
    const w = mountCards()
    await vi.advanceTimersByTimeAsync(ONE_STEP)
    const ask = w.find('[data-testid="home-pick-ask"]')
    expect(ask.text()).not.toContain('→')

    await ask.trigger('click')

    const chat = useChatStore()
    expect(chat.open).toBe(true)
    expect(chat.target).toMatchObject({ type: 'BID', no: 'R26BK00000002' })
  })
})

describe('HomePickCards 멈춤 · 3D 찰떡 (FR-BID-01.31)', () => {
  it.each([
    ['뒤 카드', (w) => w.findAll('article[aria-hidden]')[0], mouse],
    ['찰떡', (w) => w.find('[data-testid="home-pick-mochi"]'), mouse],
    ['손가락으로 앞 카드', (w) => frontCard(w), { pointerType: 'touch' }],
  ])('%s 위에서는 멈추지 않는다', async (_, target, init) => {
    const w = mountCards()

    await target(w).trigger('pointerenter', init)
    await vi.advanceTimersByTimeAsync(ONE_STEP)

    expect(frontTitle(w)).toBe('맞춤 공고 2')
  })

  it.each([
    ['960px 미만', { wide: false, reduce: false, webgl: true }],
    ['동작 줄이기', { wide: true, reduce: true, webgl: true }],
    ['WebGL 없음', { wide: true, reduce: false, webgl: false }],
  ])('%s이면 3D를 부르지 않고 PNG 찰떡 그대로다', async (_, { wide, reduce, webgl }) => {
    setMotion(reduce, wide)
    setWebGL(webgl)
    const w = mountCards()

    await vi.advanceTimersByTimeAsync(1000)

    expect(scene.start).not.toHaveBeenCalled()
    expect(w.find('[data-testid="home-pick-mochi"] img').exists()).toBe(true)
    expect(w.find('.pick__mochi--3d').exists()).toBe(false)
  })

  it('3D가 뜨면 작은 찰떡 모드로 PNG 칸에 그리고 PNG는 감춘다', async () => {
    setMotion(false, true)
    setWebGL(true)
    scene.start.mockResolvedValue(() => {})
    const w = mountCards()

    await vi.advanceTimersByTimeAsync(1000)

    expect(scene.start).toHaveBeenCalledTimes(1)
    const options = scene.start.mock.calls[0][0]
    expect(options.mini).toBe(true)
    expect(options.frame).toBe(w.find('[data-testid="home-pick-mochi"] img').element)
    expect(options.area).toBe(w.find('[data-testid="home-pick-mochi"]').element)
    expect(w.find('.pick__mochi--3d').exists()).toBe(true)
  })

  // FR-BID-01.37 L1: 3D 전에는 예전 PNG가 아니라 3D 모습으로 찍은 그림을 같은 자리에 보이고, 3D가 뜨면 겹쳐 바꾼다
  it('3D 전에는 3D 모습 그림이 찰떡 칸에 있고, 3D가 뜨면 그 칸이 바꿈 상태(--3d)가 된다', async () => {
    setMotion(false, true)
    setWebGL(true)
    let ready
    scene.start.mockImplementation(() => new Promise((resolve) => (ready = resolve)))
    const w = mountCards()
    const poster = () => w.find('[data-testid="home-pick-mochi"] .pick__poster')

    await vi.advanceTimersByTimeAsync(1000)
    expect(poster().attributes('src')).toBe('/hero/pick-mochi-3d.png')
    expect(w.find('.pick__mochi--3d').exists()).toBe(false)

    ready(() => {})
    await vi.advanceTimersByTimeAsync(0)
    expect(w.find('.pick__mochi--3d').exists()).toBe(true)
    expect(poster().exists()).toBe(true)
  })

  it('3D를 불러오지 못하면 PNG 찰떡이 그대로 보인다', async () => {
    setMotion(false, true)
    setWebGL(true)
    scene.start.mockRejectedValue(new Error('셰이더 오류'))
    const w = mountCards()

    await vi.advanceTimersByTimeAsync(1000)

    expect(scene.start).toHaveBeenCalledTimes(1)
    expect(w.find('.pick__mochi--3d').exists()).toBe(false)
    expect(w.find('.pick__stage').exists()).toBe(false)
  })

  it('3D일 때 찰떡을 마우스로 누른 채 끌었으면 놓아도 챗봇을 열지 않고, 끌지 않고 누르면 연다', async () => {
    setMotion(false, true)
    setWebGL(true)
    scene.start.mockResolvedValue(() => {})
    const w = mountCards()
    await vi.advanceTimersByTimeAsync(1000)
    expect(w.find('.pick__mochi--3d').exists()).toBe(true)
    const mochi = w.find('[data-testid="home-pick-mochi"]')
    const chat = useChatStore()

    await mochi.trigger('pointerdown', { button: 0, clientX: 100, clientY: 100 })
    window.dispatchEvent(new MouseEvent('pointermove', { clientX: 101, clientY: 100 }))
    window.dispatchEvent(new MouseEvent('pointerup'))
    await w.find('[data-testid="home-pick-ask"]').trigger('click')
    expect(chat.open).toBe(false)

    await mochi.trigger('pointerdown', { button: 0, clientX: 100, clientY: 100 })
    window.dispatchEvent(new MouseEvent('pointerup'))
    await w.find('[data-testid="home-pick-ask"]').trigger('click')
    expect(chat.open).toBe(true)
  })

  it('찰떡을 누르고 있는 동안은 넘기지 않고, 놓으면 다시 센다', async () => {
    const w = mountCards()

    await w.find('[data-testid="home-pick-mochi"]').trigger('pointerdown', { button: 0 })
    await vi.advanceTimersByTimeAsync(ONE_STEP * 2)
    expect(frontTitle(w)).toBe('맞춤 공고 1')

    window.dispatchEvent(new MouseEvent('pointerup'))
    await vi.advanceTimersByTimeAsync(ONE_STEP)
    expect(frontTitle(w)).toBe('맞춤 공고 2')
  })
})

describe('HomePickCards 찰떡 톡 (BUG-1257)', () => {
  it('PNG 찰떡을 손가락으로 3px 흔들며 쳐도 챗봇이 열린다', async () => {
    const w = mountCards()
    const chat = useChatStore()
    expect(w.find('.pick__mochi--3d').exists()).toBe(false)

    await w
      .find('[data-testid="home-pick-mochi"]')
      .trigger('pointerdown', { button: 0, pointerType: 'touch', clientX: 100, clientY: 100 })
    pointerOnWindow('pointermove', 'touch', 103, 100)
    pointerOnWindow('pointerup', 'touch', 103, 100)
    await w.find('[data-testid="home-pick-ask"]').trigger('click')

    expect(chat.open).toBe(true)
  })

  it('3D일 때 손가락은 8px 이상 움직여야 끌기다', async () => {
    const w = await mount3d()
    const mochi = w.find('[data-testid="home-pick-mochi"]')
    const ask = w.find('[data-testid="home-pick-ask"]')
    const chat = useChatStore()

    await mochi.trigger('pointerdown', {
      button: 0,
      pointerType: 'touch',
      clientX: 100,
      clientY: 100,
    })
    pointerOnWindow('pointermove', 'touch', 103, 100)
    pointerOnWindow('pointerup', 'touch', 103, 100)
    await ask.trigger('click')
    expect(chat.open).toBe(true)

    chat.close()
    await mochi.trigger('pointerdown', {
      button: 0,
      pointerType: 'touch',
      clientX: 100,
      clientY: 100,
    })
    pointerOnWindow('pointermove', 'touch', 108, 100)
    pointerOnWindow('pointerup', 'touch', 108, 100)
    await ask.trigger('click')
    expect(chat.open).toBe(false)
  })
})

// FR-BID-01.41 6 · 7: 금액은 라벨 · 값을 나눠 그리고, 360에서는 넘기는 중 카드가 문서 폭을 넓히지 않도록 묶음 바깥을 가로로 자른다
describe('HomePickCards 금액 · 가로 넘침 (FR-BID-01.41)', () => {
  it('「추정가격 1억 2,000만원」은 라벨과 값 두 조각이고, 금액이 없으면 「금액 미공개」는 값 한 덩어리다', () => {
    const w = mountCards([BIDS[0], { ...BIDS[1], estimatedPrice: null, budgetAmount: null }])
    const prices = w.findAll('.pick__price')

    expect(prices[0].find('.pick__price-label').text()).toBe('추정가격')
    expect(prices[0].find('.pick__price-amount').text()).toBe('1억 2,000만원')
    expect(prices[0].text()).toBe('추정가격 1억 2,000만원')
    expect(prices[1].find('.pick__price-label').exists()).toBe(false)
    expect(prices[1].find('.pick__price-amount').text()).toBe('금액 미공개')
  })

  it('600 미만에서는 카드 묶음 바깥을 가로로 자르고(overflow-x: clip) 라벨 · 값 색이 다르다', () => {
    const mobile = pickSource.slice(pickSource.indexOf('@media (max-width: 599.98px)'))
    expect(mobile).toMatch(/\.pick\s*\{[^}]*overflow-x:\s*clip/)
    expect(pickSource).toMatch(/\.pick__price-label\s*\{[^}]*color:\s*var\(--sub\)/)
    expect(pickSource).toMatch(/\.pick__price-amount\s*\{[^}]*font-weight:\s*600/)
  })
})

// FR-BID-01.50: 막대 이름 · 끄는 동안 자동 넘김 멈춤
describe('HomePickCards 진행 막대 (FR-BID-01.50)', () => {
  it('막대 이름은 「추천 공고 카드 위치」다', () => {
    const w = mountCards()
    expect(w.find('[role="slider"]').attributes('aria-label')).toBe('추천 공고 카드 위치')
  })

  it('막대를 끄는 동안은 자동으로 넘기지 않고, 놓으면 다시 센다 (멈춤 버튼 상태는 그대로)', async () => {
    const w = mountCards()
    const dots = w.findComponent({ name: 'UiRailDots' })

    dots.vm.$emit('drag-start')
    await vi.advanceTimersByTimeAsync(ONE_STEP * 2)
    expect(frontTitle(w)).toBe('맞춤 공고 1')

    dots.vm.$emit('drag-end')
    await vi.advanceTimersByTimeAsync(ONE_STEP)
    expect(frontTitle(w)).toBe('맞춤 공고 2')
    expect(toggleButton(w).attributes('aria-label')).toBe('자동 넘김 멈춤')
  })

  it('이미 멈춤(재생 버튼)이었으면 끌고 놓아도 그대로 멈춰 있다', async () => {
    const w = mountCards()
    const dots = w.findComponent({ name: 'UiRailDots' })
    await toggleButton(w).trigger('click')

    dots.vm.$emit('drag-start')
    dots.vm.$emit('drag-end')
    await vi.advanceTimersByTimeAsync(ONE_STEP * 2)

    expect(frontTitle(w)).toBe('맞춤 공고 1')
    expect(toggleButton(w).attributes('aria-label')).toBe('자동 넘김 재생')
  })
})
