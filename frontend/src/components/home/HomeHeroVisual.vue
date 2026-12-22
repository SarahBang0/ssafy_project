<script setup>
// 홈 히어로 찰떡 (FR-BID-01.14 자리, FR-BID-01.25 순환 영상, FR-BID-01.26 3D 마우스 인터랙션 D-98).
// 파일은 public/hero/에 두고 주소로 부른다: 영상 mp4 하나 + 첫 장면 poster (+ 3D 모델 glb는 heroScene.js).
// - 960px 미만 · 「움직임 줄이기」: 영상 없이 poster만 (데이터를 아낀다).
// - 3D를 쓸 수 있는 화면(960px 이상 · 움직임 줄이기 아님 · WebGL 됨): 장면 코드(heroScene.js)와 three ·
//   모델을 import()로 늦게 불러온다. 불러오는 동안은 poster, 뜨면 캔버스, 실패하면 01.25 영상.
// - WebGL이 없거나 폭을 알 수 없으면(matchMedia 없음) 01.25 영상.
// 영상 · 3D · 뒤 빛 모두 화면 밖으로 나가면 IntersectionObserver로 멈춘다 (탭이 숨겨져도).
// 지시 10-3: poster · 영상 · 3D는 같은 16:9 칸(frame)을 쓰고, 960px 이상에서는 이 칸을 키워(1920에서 찰떡 폭
// 약 390px) 오른쪽 칸 가운데 · 찰떡 바닥이 검색창 높이에 오게 둔다.
// 뒤 빛(지시 10-3 추가): 옅은 빛 덩어리 셋이 CSS로 천천히 흘러 다닌다(모든 화면, 움직임 줄이기면 멈춘 한 장면).
// 궤도 선 · 빛 점 · 지나가는 반사는 3D 장면 안(heroScene.js)에만 있다. 960px 이상에서는 빛 덩어리 층과 3D 캔버스가
// 히어로 구역 전체(헤더 아래 ~ 히어로 끝, 화면 폭 끝에서 끝)를 덮는다: 구역 위치를 재서 CSS 변수로 넘긴다.
// 지시 10-4: 폭은 처음 한 번만 재지 않고 바뀔 때마다 따른다. 좁게 열었다가 960px 이상으로 넓히면 3D를 켜고,
// 다시 좁히면 3D를 끄고 poster로 (어느 폭에서 열었든 960px 이상이면 같은 3D).
// BUG-1305: 3D를 불러오는 동안의 poster는 CSS로 아주 살짝 숨쉰다(멈춘 그림으로 보이지 않게). 히어로 구역 바탕은 비워(HomeHero)
// 처음부터 뒤의 사이트 배경 그래픽(궤도 선 · 빛 점)이 보인다.
// BUG-1590: 3D가 준비되면 캔버스가 0.4초에 걸쳐 나타나는데 poster는 바로 사라져 그사이 찰떡 자리가 비었다.
// 캔버스가 다 나타날 때(STAGE_FADE_MS)까지 poster를 멈춘 채(숨쉬기 끔) 남겼다가 없앤다. 960 미만 · 동작 줄이기는 그대로다.
// BUG-1747: 960px 미만에서는 찰떡을 터치해도 반응이 없었다. poster의 찰떡 자리에만 투명한 터치 자리를 두고, 누르면
// img를 바닥 기준으로 눌렀다가 한 번 작게 출렁인다(transform만). 동작 줄이기면 움직이지 않는다.
// 또 multiply로 뒤 빛이 찰떡 몸에 물들어, 960px 미만에서는 poster 뒤에 윤곽 모양 흰 바탕(svg)을 깔고 함께 누른다.
import { nextTick, onBeforeUnmount, onMounted, ref } from 'vue'

import { hasWebGL } from '@/components/home/webgl'

const VIDEO_SRC = '/hero/hero-loop.mp4'
const POSTER_SRC = '/hero/hero-poster.jpg'
// 3D 캔버스가 나타나는 시간 (.hero-visual__stage transition과 같다)
const STAGE_FADE_MS = 400
const PRESS_MS = 500
// poster(1600x900)에서 잰 찰떡 윤곽을 3px 안쪽으로 들인 것 (흰 바탕이 둘레 선으로 보이지 않게).
// 사진(poster)을 바꾸면 이 윤곽 · 터치 자리 % · 눌림 기준점도 함께 다시 잰다
const BODY_PATH =
  'M800 333C822 333 844 334 865 339C887 344 909 351 929 362C949 374 968 389 984 406C999 424 1013 446 1022 468C1031 490 1036 520 1039 540C1043 560 1042 575 1041 589C1040 603 1039 613 1035 624C1031 635 1025 645 1015 654C1005 663 993 671 975 678C956 685 932 693 903 697C874 702 834 706 800 706C766 706 726 702 697 697C667 693 641 685 622 678C604 671 594 663 585 654C575 645 569 635 565 624C561 613 560 603 559 589C558 575 557 560 560 540C563 520 568 490 577 468C586 445 600 423 615 406C631 388 651 373 670 362C690 351 713 344 735 339C756 334 778 333 800 333Z'

function media(query) {
  if (typeof window === 'undefined' || typeof window.matchMedia !== 'function') return null
  return window.matchMedia(query).matches
}

const WIDE_QUERY = '(min-width: 960px)'
const REDUCE_QUERY = '(prefers-reduced-motion: reduce)'
const reduceMotion = media(REDUCE_QUERY) === true
const wide = media(WIDE_QUERY)
// 960px 미만인지 (터치 자리). posterOnly는 넓은 화면의 동작 줄이기에서도 참이라 따로 둔다
const narrow = ref(wide === false)
const posterOnly = ref(reduceMotion || wide === false)
const try3d = !posterOnly.value && wide === true && hasWebGL()

// 3D 상태: loading(poster) → ready(캔버스) 또는 failed(영상)
const scene3d = ref(try3d ? 'loading' : 'off')

const root = ref(null)
const video = ref(null)
const stage = ref(null)
const frame = ref(null)
const poster = ref(null)
const body = ref(null)
// 사진이 오기 전에 흰 덩어리만 보이지 않게. 폭이 바뀌어도 되돌리지 않는다 (남은 img는 load가 다시 나지 않는다)
const posterLoaded = ref(false)
// 뒤 빛을 멈출지 (화면 밖이거나 탭이 숨겨짐)
const still = ref(false)
// BUG-1590: 3D가 막 준비돼 캔버스가 나타나는 동안 poster를 남겨 둔다
const posterHold = ref(false)
let posterTimer = null

function holdPosterUntilStageShown() {
  clearTimeout(posterTimer)
  posterHold.value = true
  posterTimer = setTimeout(() => {
    posterTimer = null
    posterHold.value = false
  }, STAGE_FADE_MS)
}

function releasePoster() {
  clearTimeout(posterTimer)
  posterTimer = null
  posterHold.value = false
}

let viewObserver = null
let areaObserver = null
let areaFrame = 0
let inView = true
let disposed = false
let cleanup3d = null
let run3d = 0 // 3D를 켤 때마다 1씩: 폭이 바뀌어 그사이 끈 3D가 뒤늦게 뜨지 않게
let wideList = null
let pressAnimations = []

function cancelPress() {
  pressAnimations.forEach((animation) => animation.cancel())
  pressAnimations = []
}

// 찰떡 누름: 가로로 퍼지며 눌림 → 반대로 한 번 작게 출렁 → 제자리. 다시 누르면 지금 보이는 모양에서 이어 간다
function press() {
  const img = poster.value
  if (media(REDUCE_QUERY) === true || typeof img?.animate !== 'function') return
  // 앞 애니메이션을 취소하면 none으로 돌아가므로 먼저 읽는다
  const from = window.getComputedStyle(img).transform || 'none'
  cancelPress()
  const keyframes = [
    { transform: from, easing: 'ease-out' },
    { transform: 'scale(1.06, 0.9)', offset: 0.25, easing: 'ease-in-out' },
    { transform: 'scale(0.98, 1.03)', offset: 0.6, easing: 'ease-in-out' },
    { transform: 'scale(1)' },
  ]
  pressAnimations = [img, body.value]
    .filter(Boolean)
    .map((el) => el.animate(keyframes, { duration: PRESS_MS }))
}

// 화면 안팎 · 탭 숨김에 맞춰 영상을 재생 · 멈추고, 뒤 빛도 멈춘다 (감시자는 하나: 이 컴포넌트 전체를 본다)
function applyView() {
  still.value = !inView || (typeof document !== 'undefined' && document.hidden)
  const el = video.value
  if (!el) return
  if (inView) {
    // 자동 재생이 막힌 브라우저에서는 poster가 그대로 보인다
    el.play()?.catch?.(() => {})
  } else {
    el.pause()
  }
}

function watchView() {
  if (!root.value || viewObserver || typeof window.IntersectionObserver !== 'function') return
  viewObserver = new window.IntersectionObserver(([entry]) => {
    inView = entry.isIntersecting
    applyView()
  })
  viewObserver.observe(root.value)
}

function onVisibility() {
  still.value = !inView || document.hidden
}

// 히어로 구역(section)이 이 컴포넌트 기준으로 어디 있는지 → --hero-area-l · t · w · h
function measureArea() {
  const el = root.value
  const section = el?.closest('section')
  if (!el || !section) return
  const box = el.getBoundingClientRect()
  const area = section.getBoundingClientRect()
  el.style.setProperty('--hero-area-l', `${area.left - box.left}px`)
  el.style.setProperty('--hero-area-t', `${area.top - box.top}px`)
  el.style.setProperty('--hero-area-w', `${area.width}px`)
  el.style.setProperty('--hero-area-h', `${area.height}px`)
}

// BUG-1694: 신호(감시 콜백 · window resize)는 바로 재지 않고 프레임 하나로 묶는다 (한 프레임에 한 번)
// 문서에 붙어 있지 않으면(떼어 낸 요소) 잴 것이 없어 예약하지 않는다
function scheduleMeasure() {
  if (areaFrame || !root.value?.isConnected) return
  areaFrame = window.requestAnimationFrame(() => {
    areaFrame = 0
    measureArea()
  })
}

function watchArea() {
  measureArea()
  if (typeof window.ResizeObserver === 'function') {
    areaObserver = new window.ResizeObserver(scheduleMeasure)
    areaObserver.observe(root.value)
    const section = root.value?.closest('section')
    // section은 좌우 여백이 커도 크기 변화를 받도록 border-box로 본다
    if (section) areaObserver.observe(section, { box: 'border-box' })
  }
  window.addEventListener('resize', scheduleMeasure)
}

function stopArea() {
  areaObserver?.disconnect()
  areaObserver = null
  window.removeEventListener('resize', scheduleMeasure)
  if (areaFrame) window.cancelAnimationFrame(areaFrame)
  areaFrame = 0
}

function stopView() {
  viewObserver?.disconnect()
  viewObserver = null
  document.removeEventListener('visibilitychange', onVisibility)
}

// 3D를 못 쓰게 되면 01.25 영상으로 바꾼다
async function fallBackToVideo() {
  if (disposed) return
  releasePoster()
  cleanup3d = null
  scene3d.value = 'failed'
  await nextTick()
  if (!inView) video.value?.pause()
}

async function start3d() {
  const run = ++run3d
  const stale = () => disposed || run !== run3d
  try {
    const { startHeroScene } = await import('./heroScene.js')
    if (stale() || !stage.value) return
    const cleanup = await startHeroScene({
      host: stage.value,
      frame: frame.value ?? stage.value,
      area: root.value?.closest('section') ?? root.value?.parentElement,
      guard: root.value?.closest('section')?.querySelector('.home-hero__text') ?? null,
      isCancelled: stale,
      onLost: fallBackToVideo,
    })
    if (!cleanup) return
    if (stale()) {
      cleanup()
      return
    }
    cleanup3d = cleanup
    holdPosterUntilStageShown()
    scene3d.value = 'ready'
  } catch {
    // 장면 코드 · three · 모델 불러오기나 첫 그리기 실패
    if (!stale()) fallBackToVideo()
  }
}

// 폭이 960px을 넘나들 때: 넓어지면 (움직임 줄이기가 아니고 WebGL이 되면) 3D, 좁아지면 3D를 끄고 poster
async function onWideChange(event) {
  if (disposed) return
  narrow.value = !event.matches
  if (event.matches) cancelPress()
  if (event.matches && posterOnly.value && !reduceMotion) {
    posterOnly.value = false
    if (!hasWebGL()) {
      scene3d.value = 'failed'
      return
    }
    scene3d.value = 'loading'
    await nextTick()
    start3d()
  } else if (!event.matches && !posterOnly.value) {
    run3d += 1
    releasePoster()
    cleanup3d?.()
    cleanup3d = null
    scene3d.value = 'off'
    posterOnly.value = true
  }
}

function watchWide() {
  const list = typeof window.matchMedia === 'function' ? window.matchMedia(WIDE_QUERY) : null
  if (typeof list?.addEventListener !== 'function') return
  wideList = list
  wideList.addEventListener('change', onWideChange)
}

onMounted(() => {
  watchArea()
  watchView()
  watchWide()
  document.addEventListener('visibilitychange', onVisibility)
  if (try3d) start3d()
})

onBeforeUnmount(() => {
  disposed = true
  cancelPress()
  releasePoster()
  wideList?.removeEventListener('change', onWideChange)
  wideList = null
  stopView()
  stopArea()
  cleanup3d?.()
  cleanup3d = null
})
</script>

<template>
  <div
    ref="root"
    class="hero-visual"
    :class="{ 'hero-visual--3d': scene3d === 'ready', 'hero-visual--still': still }"
    aria-hidden="true"
  >
    <!-- 뒤 빛: 옅은 빛 덩어리 셋 (3D를 못 쓰는 화면). 3D가 뜨면 같은 덩어리를 캔버스 안에서 그리고 이 층은 숨긴다 -->
    <div class="hero-visual__glow">
      <span class="hero-visual__blob hero-visual__blob--teal" />
      <span class="hero-visual__blob hero-visual__blob--sky" />
      <span class="hero-visual__blob hero-visual__blob--violet" />
    </div>
    <div ref="frame" class="hero-visual__frame">
      <svg
        v-if="narrow && posterLoaded"
        ref="body"
        class="hero-visual__body"
        viewBox="0 0 1600 900"
      >
        <path :d="BODY_PATH" />
      </svg>
      <img
        v-if="posterOnly || scene3d === 'loading' || (scene3d === 'ready' && posterHold)"
        ref="poster"
        :src="POSTER_SRC"
        alt=""
        width="1600"
        height="900"
        class="hero-visual__media"
        :class="{ 'hero-visual__media--breathe': scene3d === 'loading' }"
        @load="posterLoaded = true"
      />
      <video
        v-else-if="scene3d !== 'ready'"
        ref="video"
        class="hero-visual__media"
        autoplay
        muted
        loop
        playsinline
        preload="metadata"
        :poster="POSTER_SRC"
        tabindex="-1"
      >
        <source :src="VIDEO_SRC" type="video/mp4" />
      </video>
      <!-- BUG-1747: 장식이라(aria-hidden 안) button · tabindex를 두지 않는다 -->
      <span v-if="narrow" class="hero-visual__touch" @click="press" />
    </div>
    <!-- 3D 캔버스: 히어로 구역 전체. 찰떡은 frame 칸과 같은 자리 · 크기로 그린다 -->
    <div
      v-if="scene3d === 'loading' || scene3d === 'ready'"
      ref="stage"
      class="hero-visual__stage"
    />
  </div>
</template>

<style scoped>
.hero-visual {
  position: relative;
  pointer-events: none;
}

/* poster · 영상 · 3D 캔버스 · 프리즘이 함께 쓰는 16:9 칸 */
.hero-visual__frame {
  position: relative;
  width: 100%;
  aspect-ratio: 16 / 9;
}

/*
 * 뒤 빛 덩어리: 테두리 없이 흐려지는 원 셋이 각자 다른 길(26 · 34 · 43초에 한 바퀴)로 흘러 다닌다.
 * 움직임은 transform만 써서(합성만, 다시 그리기 없음) 가볍다. 글 쪽(왼쪽)으로 갈수록 마스크로 아주 옅게 한다.
 */
.hero-visual__glow {
  --hero-glow: 92vw;

  position: absolute;
  inset: -64px -16px -48px;
  z-index: 0;
  pointer-events: none;
}

.hero-visual__blob {
  --blob-x: 50%;
  --blob-y: 50%;

  position: absolute;
  left: var(--blob-x);
  top: var(--blob-y);
  width: var(--hero-glow);
  aspect-ratio: 1.25;
  border-radius: 50%;
  will-change: transform;
  animation: hero-glow-a 26s ease-in-out infinite;
}

.hero-visual__blob--teal {
  background: radial-gradient(
    closest-side,
    color-mix(in srgb, var(--accent-soft) 55%, var(--teal-100)),
    color-mix(in srgb, var(--teal-50) 60%, transparent) 55%,
    transparent
  );
}

.hero-visual__blob--sky {
  width: calc(var(--hero-glow) * 0.8);
  background: radial-gradient(closest-side, #e1eefb, rgb(232 242 252 / 0.55) 55%, transparent);
  animation-name: hero-glow-b;
  animation-duration: 34s;
}

.hero-visual__blob--violet {
  width: calc(var(--hero-glow) * 0.7);
  background: radial-gradient(closest-side, #ebe6fa, rgb(238 234 251 / 0.5) 55%, transparent);
  animation-name: hero-glow-c;
  animation-duration: 43s;
}

/* 화면 밖이거나 탭이 숨겨지면 멈춘다 */
.hero-visual--still .hero-visual__blob {
  animation-play-state: paused;
}

/* 3D가 뜨면 캔버스가 빛 덩어리까지 그린다(30fps): 이 층은 흐려 숨기고 멈춘다 (120Hz 합성을 줄인다) */
.hero-visual__glow {
  transition:
    opacity 0.4s ease,
    visibility 0s linear 0.4s;
}

.hero-visual--3d .hero-visual__glow {
  opacity: 0;
  visibility: hidden;
}

.hero-visual--3d .hero-visual__blob {
  animation-play-state: paused;
}

/* 움직임 줄이기: 멈춘 한 장면 (첫 자리) */
@media (prefers-reduced-motion: reduce) {
  .hero-visual__blob {
    animation: none;
    transform: translate(-50%, -50%) translate(-12%, 2%);
  }
}

@keyframes hero-glow-a {
  0%,
  100% {
    transform: translate(-50%, -50%) translate(-12%, 2%) scale(1);
  }
  35% {
    transform: translate(-50%, -50%) translate(6%, -10%) scale(1.08);
  }
  70% {
    transform: translate(-50%, -50%) translate(-4%, 12%) scale(0.94);
  }
}

@keyframes hero-glow-b {
  0%,
  100% {
    transform: translate(-50%, -50%) translate(24%, -18%) scale(1);
  }
  40% {
    transform: translate(-50%, -50%) translate(2%, 10%) scale(1.1);
  }
  75% {
    transform: translate(-50%, -50%) translate(30%, 14%) scale(0.92);
  }
}

@keyframes hero-glow-c {
  0%,
  100% {
    transform: translate(-50%, -50%) translate(10%, 26%) scale(1);
  }
  30% {
    transform: translate(-50%, -50%) translate(34%, 0%) scale(0.9);
  }
  65% {
    transform: translate(-50%, -50%) translate(-14%, -16%) scale(1.06);
  }
}

/* 영상 가장자리가 화면 바탕에 녹도록 둥글게 흐려 내고, 바탕(거의 흰색)은 곱하기로 섞어 뒤 빛이 비치게 한다 */
.hero-visual__media {
  position: relative;
  display: block;
  width: 100%;
  height: 100%;
  object-fit: cover;
  /* BUG-1747: 눌러도 찰떡 바닥(칸 높이의 78.8%)은 제자리. frame에 transform을 주면 multiply가 끊겨 img를 움직인다 */
  transform-origin: 50% 78.8%;
  mix-blend-mode: multiply;
  -webkit-mask-image: radial-gradient(ellipse 50% 50% at 50% 50%, #000 62%, transparent 100%);
  mask-image: radial-gradient(ellipse 50% 50% at 50% 50%, #000 62%, transparent 100%);
}

/* BUG-1747: poster(multiply) 뒤의 흰 바탕. 눌림 기준점은 img와 같다 */
.hero-visual__body {
  position: absolute;
  inset: 0;
  width: 100%;
  height: 100%;
  fill: var(--white);
  transform-origin: 50% 78.8%;
}

/* BUG-1747: 960 미만에서 poster의 찰떡이 보이는 자리만 터치를 받는다. 밀면 화면은 그대로 스크롤된다 */
.hero-visual__touch {
  position: absolute;
  left: 34.75%;
  top: 36.7%;
  width: 30.5%;
  height: 42.1%;
  border-radius: 50% / 65% 65% 35% 35%;
  pointer-events: auto;
  touch-action: manipulation;
  -webkit-tap-highlight-color: transparent;
  -webkit-touch-callout: none;
  -webkit-user-select: none;
  user-select: none;
}

/* BUG-1305: 3D를 불러오는 동안(약 1초, 느린 망에서는 더) poster가 멈춘 그림으로 보이지 않게 찰떡 바닥을 기준으로 아주 살짝 숨쉰다.
   크기 ±2% 안 · 3.2초 주기 · transform만 (합성만). 960 미만 · 동작 줄이기 poster(D-98)는 이 클래스가 없어 그대로 멈춘 그림이다 */
.hero-visual__media--breathe {
  transform-origin: 50% 78.5%;
  animation: hero-poster-breathe 3.2s ease-in-out infinite;
}

@keyframes hero-poster-breathe {
  0%,
  100% {
    transform: scale(1);
  }
  50% {
    transform: scale(1.02, 0.985);
  }
}

@media (prefers-reduced-motion: reduce) {
  .hero-visual__media--breathe {
    animation: none;
  }
}

/* 3D 캔버스 자리: 히어로 구역 전체(재기 전에는 이 컴포넌트). 준비되기 전에는 보이지 않는다 */
.hero-visual__stage {
  position: absolute;
  left: var(--hero-area-l, 0);
  top: var(--hero-area-t, 0);
  width: var(--hero-area-w, 100%);
  height: var(--hero-area-h, 100%);
  opacity: 0;
  transition: opacity 0.4s ease;
}

.hero-visual--3d .hero-visual__stage {
  opacity: 1;
}

.hero-visual__stage :deep(canvas) {
  display: block;
  width: 100%;
  height: 100%;
}

/*
 * 960 이상: 칸을 키워 찰떡이 오른쪽 칸을 거의 채운다.
 * - 칸 폭: 1920에서 1326px(찰떡 폭 = 칸의 29.7% ≈ 394px, 이전 180px의 약 2.2배), 좁은 화면은 화면 폭에 비례.
 * - 가로: 오른쪽 칸(이 요소) 가운데. 세로: 찰떡 바닥(칸 높이의 78.5%)이 검색창 가운데(글 묶음 아래에서 124px).
 */
@media (min-width: 960px) {
  .hero-visual {
    --hero-frame-w: min(69vw, 1326px);
    --hero-floor: 124px;

    align-self: stretch;
  }

  /*
   * 히어로 구역 전체(화면 폭 끝에서 끝, 헤더 아래 ~ 히어로 끝). 빛 덩어리는 화면 폭의 3분의 1 이상,
   * 찰떡 쪽(오른쪽)에 모아 글 · 검색창 쪽(왼쪽 절반)에는 가장자리만 아주 옅게 닿게 한다.
   * 바닥 240px만 마스크로 페이드한다 (BUG-1690: 구역 끝에서 잘려 둘째 구역과 경계가 보이던 것).
   * 3D가 뜨면 이 층은 숨으므로 3D를 못 쓰는 넓은 화면에서만 합성 비용이 든다.
   */
  .hero-visual__glow {
    --hero-glow: max(44vw, 560px);

    inset: auto;
    left: var(--hero-area-l, -50vw);
    top: var(--hero-area-t, -120px);
    width: var(--hero-area-w, 150vw);
    height: var(--hero-area-h, calc(100% + 216px));
    -webkit-mask-image: linear-gradient(
      to bottom,
      #000 calc(100% - 240px),
      rgb(0 0 0 / 0.957) calc(100% - 210px),
      rgb(0 0 0 / 0.844) calc(100% - 180px),
      rgb(0 0 0 / 0.684) calc(100% - 150px),
      rgb(0 0 0 / 0.5) calc(100% - 120px),
      rgb(0 0 0 / 0.316) calc(100% - 90px),
      rgb(0 0 0 / 0.156) calc(100% - 60px),
      rgb(0 0 0 / 0.043) calc(100% - 30px),
      transparent 100%
    );
    mask-image: linear-gradient(
      to bottom,
      #000 calc(100% - 240px),
      rgb(0 0 0 / 0.957) calc(100% - 210px),
      rgb(0 0 0 / 0.844) calc(100% - 180px),
      rgb(0 0 0 / 0.684) calc(100% - 150px),
      rgb(0 0 0 / 0.5) calc(100% - 120px),
      rgb(0 0 0 / 0.316) calc(100% - 90px),
      rgb(0 0 0 / 0.156) calc(100% - 60px),
      rgb(0 0 0 / 0.043) calc(100% - 30px),
      transparent 100%
    );
  }

  .hero-visual__blob--teal {
    --blob-x: 68%;
    --blob-y: 54%;
  }

  .hero-visual__blob--sky {
    --blob-x: 84%;
    --blob-y: 30%;
  }

  .hero-visual__blob--violet {
    --blob-x: 62%;
    --blob-y: 78%;
  }

  .hero-visual__frame {
    position: absolute;
    left: 50%;
    bottom: calc(var(--hero-floor) - var(--hero-frame-w) * 0.1209);
    width: var(--hero-frame-w);
    transform: translateX(-50%);
  }
}

/* 960~1199: 오른쪽 칸이 좁아 찰떡이 화면 밖으로 잘리지 않게, 오른쪽으로 넘치는 여백(120px)을 빼고 가운데를 잡고 조금 더 줄인다 */
@media (min-width: 960px) and (max-width: 1199.98px) {
  .hero-visual {
    --hero-frame-w: 66vw;
  }

  .hero-visual__frame {
    left: calc(50% - 60px);
  }
}
</style>
