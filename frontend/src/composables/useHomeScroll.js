import { nextTick, onBeforeUnmount, onMounted } from 'vue'

// FR-BID-01.59 (6차 지시 S25, D-112 · D-111 보완) 홈 스크롤 두 가지. 두 홈(로그인 전 · 로그인 메인)의 HomeView만 쓴다.
// 1. useHomeHeroSnap: 첫 화면(히어로 · 로그인 메인 첫 구역)에서 아래로 조금만 내려도(휠 · 트랙패드 · 키 · 터치)
//    두 번째 구역 시작으로 부드럽게 한 번 이동해 멈춘다. 두 번째 구역 맨 위에서 위로 올리면 맨 위로 한 번에 돌아간다.
//    그 아래는 자유 스크롤(D-111 그대로). 트랙패드 관성으로 이어 오는 휠은 이동이 끝나고 휠이 멎을 때까지 먹어 두 번 건너뛰지 않는다.
//    첫 화면이 한 화면 높이인 조건(폭 960 · 높이 700 이상, HomeView 스타일)에서만, 동작 줄이기면 걸지 않는다.
// 2. useHomeReveal: 첫 화면 아래 구역은 화면에 들어올 때 아래에서 32px 올라오며 나타난다(동작 줄이기면 없음).
const SNAP_MEDIA =
  '(min-width: 960px) and (min-height: 700px) and (prefers-reduced-motion: no-preference)'
const REDUCE_MEDIA = '(prefers-reduced-motion: reduce)'
// 관성 휠 · 손가락이 이만큼 멎어야 잠금을 푼다
const QUIET_MS = 200
// 부드러운 이동이 끊겨 도착하지 못했으면 이만큼 지나 휠이 멎을 때 푼다. 휠이 멎지 않아도 이만큼 지나면 푼다
const SETTLE_MS = 1200
const MAX_LOCK_MS = 4000
// 두 번째 구역 시작에서 이만큼 아래까지를 「맨 위」로 본다 (소수점 스크롤 값)
const EDGE = 2
const TOUCH_MIN = 8
const DOWN_KEYS = ['ArrowDown', 'PageDown']
const UP_KEYS = ['ArrowUp', 'PageUp']
// 이 안에서 누른 키는 그 요소가 쓴다 (입력 칸 · 진행 막대 · 목록 · 메뉴)
const OWN_KEYS =
  'input, textarea, select, [contenteditable=""], [contenteditable="true"], [role="slider"], [role="listbox"], [role="menu"], [role="combobox"], [role="tablist"], .v-overlay-container'

const matches = (query) => window.matchMedia?.(query)?.matches === true

function heroEl() {
  return document.querySelector('.home-hero, .home-main')
}

// 두 번째 구역 시작 = 첫 화면 아래 끝이 고정 헤더 바로 밑에 오는 scrollY
function secondTop() {
  const hero = heroEl()
  if (!hero) return null
  const header =
    parseFloat(getComputedStyle(document.documentElement).getPropertyValue('--header-h')) || 0
  return Math.round(hero.getBoundingClientRect().bottom + window.scrollY - header)
}

// 휠이 안에서 스크롤되는 상자(챗봇 목록 · 열린 메뉴 등) 위에서 났으면 그 상자 몫이다
function insideScroller(target) {
  for (let el = target instanceof Element ? target : null; el && el !== document.body;) {
    const { overflowY } = getComputedStyle(el)
    if ((overflowY === 'auto' || overflowY === 'scroll') && el.scrollHeight > el.clientHeight) {
      return true
    }
    el = el.parentElement
  }
  return false
}

export function useHomeHeroSnap() {
  let locked = false
  let lockStart = 0
  let lastInput = 0
  let dest = 0
  let timer = 0
  let touchY = null
  let touchDone = false

  // 지금 위치 · 방향이면 어디로 옮길지 (없으면 null = 자유 스크롤)
  function destination(down) {
    if (!matches(SNAP_MEDIA)) return null
    const top = secondTop()
    if (top === null || top <= 0) return null
    const y = window.scrollY
    if (y >= top + EDGE) return null
    if (down) return y < top - 1 ? top : null
    return y > 0 ? 0 : null
  }

  function release() {
    const now = Date.now()
    const arrived = Math.abs(window.scrollY - dest) < EDGE
    const quiet = now - lastInput >= QUIET_MS
    const held = now - lockStart
    if ((quiet && (arrived || held >= SETTLE_MS)) || held >= MAX_LOCK_MS) {
      locked = false
      timer = 0
      return
    }
    timer = setTimeout(release, 50)
  }

  function go(top) {
    dest = top
    locked = true
    lockStart = Date.now()
    lastInput = lockStart
    window.scrollTo({ top, behavior: 'smooth' })
    clearTimeout(timer)
    timer = setTimeout(release, 50)
  }

  // 한 번의 입력(휠 · 키 · 손가락 움직임) 처리. 막았으면 true
  function handle(down) {
    if (locked) {
      lastInput = Date.now()
      return true
    }
    const top = destination(down)
    if (top === null) return false
    go(top)
    return true
  }

  function onWheel(event) {
    if (event.defaultPrevented || event.ctrlKey) return
    if (Math.abs(event.deltaX) > Math.abs(event.deltaY) || event.deltaY === 0) return
    if (!locked && insideScroller(event.target)) return
    if (handle(event.deltaY > 0)) event.preventDefault()
  }

  function onKeydown(event) {
    if (event.defaultPrevented || event.altKey || event.ctrlKey || event.metaKey) return
    if (event.target instanceof Element && event.target.closest(OWN_KEYS)) return
    let down
    if (DOWN_KEYS.includes(event.key)) down = true
    else if (UP_KEYS.includes(event.key)) down = false
    else if (event.key === ' ') {
      // Space는 단추 · 링크를 누르는 키이기도 하다: 초점이 본문(아무 데도 없음)일 때만
      const target = event.target
      if (target !== document.body && target !== document.documentElement && target !== window) {
        return
      }
      down = !event.shiftKey
    } else return
    if (handle(down)) event.preventDefault()
  }

  function onTouchstart(event) {
    // 두 손가락(확대) · 안에서 스크롤되는 상자(챗봇 목록 등) 위 터치는 그쪽 몫이라 따라가지 않는다
    const own = event.touches?.length === 1 && !insideScroller(event.target)
    touchY = own ? event.touches[0].clientY : null
    touchDone = false
  }

  function onTouchmove(event) {
    const y = event.touches?.[0]?.clientY
    if (touchY === null || y === undefined || event.touches.length > 1) return
    // 한 번 옮긴 손가락은 뗄 때까지 계속 막는다
    if (touchDone) {
      lastInput = Date.now()
      event.preventDefault()
      return
    }
    const delta = touchY - y
    if (Math.abs(delta) < TOUCH_MIN) return
    if (handle(delta > 0)) {
      touchDone = true
      event.preventDefault()
    }
  }

  function onTouchend() {
    touchY = null
    touchDone = false
  }

  onMounted(() => {
    window.addEventListener('wheel', onWheel, { passive: false })
    window.addEventListener('keydown', onKeydown)
    window.addEventListener('touchstart', onTouchstart, { passive: true })
    window.addEventListener('touchmove', onTouchmove, { passive: false })
    window.addEventListener('touchend', onTouchend, { passive: true })
  })
  onBeforeUnmount(() => {
    clearTimeout(timer)
    window.removeEventListener('wheel', onWheel)
    window.removeEventListener('keydown', onKeydown)
    window.removeEventListener('touchstart', onTouchstart)
    window.removeEventListener('touchmove', onTouchmove)
    window.removeEventListener('touchend', onTouchend)
  })
}

// 첫 화면 아래 구역 (맞춤 공고 · 마감 임박 · 오늘 올라온 공고 · 서비스 소개)
const REVEAL_TARGETS = '.home-matched, .home-sections__band, .home-intro'

export function useHomeReveal() {
  let io = null
  let mo = null
  const seen = new WeakSet()

  function scan() {
    for (const el of document.querySelectorAll(REVEAL_TARGETS)) {
      if (seen.has(el)) continue
      seen.add(el)
      // 이미 화면 안에 있는 구역은 숨기지 않는다 (깜박임 없게)
      if (el.getBoundingClientRect().top < window.innerHeight) continue
      el.classList.add('home-reveal')
      io.observe(el)
    }
  }

  onMounted(async () => {
    if (matches(REDUCE_MEDIA) || typeof window.IntersectionObserver !== 'function') return
    io = new window.IntersectionObserver(
      (entries) => {
        for (const entry of entries) {
          if (!entry.isIntersecting) continue
          entry.target.classList.add('home-reveal--in')
          io.unobserve(entry.target)
        }
      },
      { rootMargin: '0px 0px -8% 0px' },
    )
    await nextTick()
    scan()
    // 로그인 · 불러오기로 구역이 늦게 생기면 그때 붙인다
    if (typeof MutationObserver === 'function') {
      mo = new MutationObserver(scan)
      mo.observe(document.body, { childList: true, subtree: true })
    }
  })
  onBeforeUnmount(() => {
    io?.disconnect()
    mo?.disconnect()
  })
}
