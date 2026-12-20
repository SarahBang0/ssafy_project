import { nextTick, onBeforeUnmount, onMounted } from 'vue'

// FR-BID-01.59 (D-112): 홈 첫 화면 아래 구역은 화면에 15%쯤 들어오면 아래에서 떠올라 오며 나타난다.
// FR-BID-01.63 (01.59 3번 바꿈): 열 때 구역 위 끝이 화면 높이의 70%보다 위에 있는 구역만 숨기지 않는다 (화면 아래 30%에 걸친 구역도 떠오른다).
// 이 함수는 화면 아래쪽 · 밖 구역에 home-reveal을 붙였다가, 들어오면 home-reveal--in을 붙인다. 움직임은 HomeView.vue 스타일(제목 먼저, 내용은 조금 늦게).
// 홈은 처음부터 끝까지 브라우저 기본 스크롤이다: 휠 · 키 · 터치는 듣지 않는다 (첫 화면 걸림은 시도했다가 뺐다, 12/18).

// 첫 화면 아래 구역 (맞춤 공고 · 마감 임박 · 오늘 올라온 공고 · 서비스 소개)
const TARGETS = '.home-matched, .home-sections__band, .home-intro'
// FR-BID-01.63: 구역 위 끝이 화면 높이의 이 비율보다 위면 숨기지 않는다
const NO_HIDE_RATIO = 0.7
const REDUCE_MEDIA = '(prefers-reduced-motion: reduce)'

export function useHomeReveal() {
  let io = null
  let mo = null
  const seen = new WeakSet()

  function scan() {
    for (const el of document.querySelectorAll(TARGETS)) {
      if (seen.has(el)) continue
      seen.add(el)
      // FR-BID-01.63: 구역 위 끝이 화면 높이의 70%보다 위면 숨기지 않는다 (깜박임 없게). 그보다 아래에 걸친 구역은 숨겼다가 떠오른다
      if (el.getBoundingClientRect().top < window.innerHeight * NO_HIDE_RATIO) continue
      el.classList.add('home-reveal')
      io.observe(el)
    }
  }

  onMounted(async () => {
    if (window.matchMedia?.(REDUCE_MEDIA)?.matches === true) return
    if (typeof window.IntersectionObserver !== 'function') return
    io = new window.IntersectionObserver(
      (entries) => {
        for (const entry of entries) {
          if (!entry.isIntersecting) continue
          entry.target.classList.add('home-reveal--in')
          io.unobserve(entry.target)
        }
      },
      // 구역 위 끝이 화면 아래에서 15% 높이만큼 올라왔을 때
      { rootMargin: '0px 0px -15% 0px' },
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
