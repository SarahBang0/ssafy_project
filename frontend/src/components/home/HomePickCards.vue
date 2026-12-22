<script setup>
import { computed, onBeforeUnmount, onMounted, ref, watch } from 'vue'

import pickMochi, { pickMochiPoster } from '@/components/home/pickMochi'
import { hasWebGL } from '@/components/home/webgl'
import UiDday from '@/components/ui/UiDday.vue'
import UiRailDots from '@/components/ui/UiRailDots.vue'
import { useChatStore } from '@/stores/chat'
import { bidChatTarget } from '@/utils/chatTarget'
import { formatDeadline } from '@/utils/dateText'
import { formatPrice } from '@/utils/moneyText'

// FR-BID-01.15 로그인 메인 오른쪽 맞춤 공고 카드 묶음 (디자인 시안 v2 F2 377:10797 · 찰떡 누름 377:11095).
// FR-BID-01.21 (C2 · C3): 앞 카드를 크게, 6초마다 찰떡이 뛰고 앞 카드가 오른쪽으로 밀려 나가며 뒤 카드가 앞으로 온다.
//   마우스 올림 · 초점 · 탭이 안 보일 때는 멈추고, 움직임 줄이기에서는 자동 넘김이 없다(첫 카드만).
//   카드 아래 가는 선 + 청록 원(FR-BID-01.45, UiRailDots)으로 직접 넘기고 멈춘다. 말풍선은 테두리 없는 길쭉한 청록 말풍선이다.
// FR-BID-01.31: 5초마다 넘기고, 앞 카드는 오른쪽으로 밀리며 돌고 사라지고(450ms ease-in) 뒤 카드가 커지며 온다(350ms ease-out).
//   멈춤은 마우스가 앞 카드 위에 있을 때만(FR-BID-01.29와 같은 규칙). 찰떡은 히어로와 같은 3D(heroScene.js 작은 찰떡 모드)로
//   늦게 불러오고, 못 쓰면 PNG 그대로. 찰떡을 누르고 있는 동안은 넘기지 않고, 끌었으면 놓아도 챗봇을 열지 않는다.
// 점수 글자 · 「오늘 새로 N」 배지는 서버 값이 없어 넣지 않는다 (01.15 수용 기준 2 · 3). 뒤 카드는 꾸밈이라 읽기 프로그램에서 감춘다.
const props = defineProps({
  // 맞춤 공고 (07 BidSummary) 앞에서부터 최대 3건. 처음 앞 카드는 첫 건이다.
  bids: { type: Array, required: true },
  now: { type: Date, default: () => new Date() },
  // FR-AI-01.21: 챗봇 창이 가리지 않을 왼쪽 글 · 버튼 덩어리 (HomeMain의 왼쪽 칸)
  leftEl: { type: Object, default: null },
})

const BUBBLE = '이 공고, AI에게 물어보기'
const AUTO_MS = 5000
// 찰떡이 뛰고 내려앉는 순간(450ms 뜀 중 마지막 눌림)에 앞 카드가 밀려 나가기 시작한다
const LAND_MS = 360
const LEAVE_MS = 450
const RECYCLE_MS = 500

const chat = useChatStore()
const stack = ref(null)
const current = ref(0)
// idle → jump(찰떡이 뜀) → leave(앞 카드가 밀려 사라짐) → 다음 카드 (current 증가)
const phase = ref('idle')
const recycled = ref(null)
const paused = ref(false)
const hovered = ref(false)
const focused = ref(false)
// 찰떡을 누르고 있는 중 (3D 찰떡을 잡아당기는 동안 넘기지 않는다)
const pressed = ref(false)
// 진행 막대를 끄는 동안 (FR-BID-01.50). 멈춤 버튼 상태(paused)와 따로라 놓으면 원래대로 돌아간다
const dotDragging = ref(false)
const hidden = ref(typeof document !== 'undefined' && document.hidden)

const count = computed(() => props.bids.length)
const front = computed(() => props.bids[current.value] ?? props.bids[0])
// FR-BID-01.41 6: 「추정가격 10억 400만원」을 라벨(「추정가격」)과 값으로 나눈다. 「금액 미공개」는 라벨 없이 값 한 덩어리다 (BidRow와 같다)
const price = (bid) => {
  const [label, ...rest] = formatPrice(bid.estimatedPrice, bid.budgetAmount).split(' ')
  return rest.length && label !== '금액'
    ? { label, amount: rest.join(' ') }
    : { label: null, amount: [label, ...rest].join(' ') }
}
const deadline = (bid) => formatDeadline(bid.closeAt, props.now)
const offsetOf = (index) => (index - current.value + count.value) % count.value

const motion =
  typeof window !== 'undefined' ? window.matchMedia?.('(prefers-reduced-motion: reduce)') : null
// 움직임 줄이기면 자동 넘김 없이 첫 카드만 보이고, 재생 버튼을 눌러야 넘어간다
paused.value = Boolean(motion?.matches)

const running = computed(
  () =>
    count.value > 1 &&
    !paused.value &&
    !hovered.value &&
    !focused.value &&
    !hidden.value &&
    !pressed.value &&
    !dotDragging.value,
)

function cardClass(index) {
  const offset = offsetOf(index)
  return {
    'pick__card--front': offset === 0,
    'pick__card--leave': offset === 0 && phase.value === 'leave',
    'pick__card--back': offset > 0,
    [`pick__card--back-${offset}`]: offset > 0,
    'pick__card--recycled': recycled.value === props.bids[index].bidNoticeNo,
  }
}

let stepTimer = null
let recycleTimer = null

function stopStep() {
  clearTimeout(stepTimer)
  stepTimer = null
  phase.value = 'idle'
}

function advance() {
  phase.value = 'jump'
  stepTimer = setTimeout(() => {
    phase.value = 'leave'
    stepTimer = setTimeout(finish, LEAVE_MS)
  }, LAND_MS)
}

function finish() {
  recycled.value = front.value.bidNoticeNo
  clearTimeout(recycleTimer)
  recycleTimer = setTimeout(() => (recycled.value = null), RECYCLE_MS)
  current.value = (current.value + 1) % count.value
}

// 멈춤 조건이 바뀌거나 카드가 바뀔 때마다 6초를 새로 센다
watch(
  [running, current],
  () => {
    stopStep()
    if (running.value) stepTimer = setTimeout(advance, AUTO_MS)
  },
  { immediate: true },
)

function select(index) {
  stopStep()
  current.value = index
}

function onFocusIn(event) {
  // 마우스로 누른 초점은 세지 않는다 (재생 버튼을 누른 뒤에도 넘어가야 한다)
  try {
    focused.value = event.target.matches(':focus-visible')
  } catch {
    focused.value = true
  }
}

// 마우스(펜 포함)가 앞 카드 위에 있을 때만 멈춘다. 손가락 · 뒤 카드는 세지 않는다
function onCardEnter(index, event) {
  if (event.pointerType === 'touch' || offsetOf(index) !== 0) return
  hovered.value = true
}

function onCardLeave(index, event) {
  if (event.pointerType === 'touch') return
  hovered.value = false
}

function onVisibility() {
  hidden.value = document.hidden
}

// 3D 찰떡 (heroScene.js 작은 찰떡 모드): off(PNG만) → loading(PNG) → ready(캔버스) 또는 failed(PNG)
const scene3d = ref('off')
const stage = ref(null)
const mochiImg = ref(null)
const mochiBox = ref(null)
let cleanup3d = null
let disposed = false
let startTimer = null

function media(query) {
  return typeof window.matchMedia === 'function' ? window.matchMedia(query).matches : false
}

async function start3d() {
  scene3d.value = 'loading'
  try {
    const { startHeroScene } = await import('./heroScene.js')
    if (disposed || !stage.value) return
    const cleanup = await startHeroScene({
      host: stage.value,
      frame: mochiImg.value,
      area: mochiBox.value,
      mini: true,
      isCancelled: () => disposed,
      onLost: () => {
        cleanup3d = null
        scene3d.value = 'failed'
      },
    })
    if (!cleanup) return
    if (disposed) {
      cleanup()
      return
    }
    cleanup3d = cleanup
    scene3d.value = 'ready'
  } catch {
    if (!disposed) scene3d.value = 'failed'
  }
}

// 3D 찰떡을 누른 뒤 끌었으면 놓아도 챗봇을 열지 않는다. 마우스·펜은 1px이라도, 손가락은 8px 이상 움직여야 끌기다 (PNG는 끌기를 세지 않는다)
const TOUCH_DRAG_PX = 8
let pressAt = null
let dragged = false

function onMochiDown(event) {
  if (event.button !== undefined && event.button !== 0) return
  pressAt = { x: event.clientX, y: event.clientY, touch: event.pointerType === 'touch' }
  dragged = false
  pressed.value = true
  window.addEventListener('pointermove', onPressMove)
  window.addEventListener('pointerup', onPressEnd)
  window.addEventListener('pointercancel', onPressEnd)
}

function onPressMove(event) {
  if (!pressAt || scene3d.value !== 'ready') return
  const dx = event.clientX - pressAt.x
  const dy = event.clientY - pressAt.y
  if (pressAt.touch ? Math.hypot(dx, dy) >= TOUCH_DRAG_PX : dx !== 0 || dy !== 0) dragged = true
}

function onPressEnd() {
  // 놓은 자리에서 오는 click 다음에 지운다 (버튼 밖에서 놓아 click이 안 오면 다음 키보드 누름까지 막지 않게)
  if (pressAt) setTimeout(() => (dragged = false), 0)
  pressAt = null
  pressed.value = false
  window.removeEventListener('pointermove', onPressMove)
  window.removeEventListener('pointerup', onPressEnd)
  window.removeEventListener('pointercancel', onPressEnd)
}

onMounted(() => {
  document.addEventListener('visibilitychange', onVisibility)
  // 3D는 960px 이상 · 동작 줄이기 아님 · WebGL 될 때만, 카드가 먼저 그려진 뒤 늦게 불러온다
  if (media('(min-width: 960px)') && !motion?.matches && hasWebGL()) {
    const idle = window.requestIdleCallback ?? ((run) => setTimeout(run, 200))
    startTimer = idle(() => {
      startTimer = null
      start3d()
    })
  }
})
onBeforeUnmount(() => {
  disposed = true
  document.removeEventListener('visibilitychange', onVisibility)
  clearTimeout(stepTimer)
  clearTimeout(recycleTimer)
  if (startTimer !== null) (window.cancelIdleCallback ?? clearTimeout)(startTimer)
  onPressEnd()
  cleanup3d?.()
  cleanup3d = null
})

function ask() {
  if (dragged) {
    dragged = false
    return
  }
  // FR-AI-01.21: 창 가운데를 앞 카드 가운데에 둔다. 카드가 겹친 칸은 넘어가는 중에도 transform이 없다
  const rect = stack.value.getBoundingClientRect()
  chat.showWith(bidChatTarget(front.value, props.now), {
    x: rect.left + rect.width / 2,
    y: rect.top + rect.height / 2,
    left: props.leftEl?.getBoundingClientRect().right,
  })
}
</script>

<template>
  <div class="pick" data-testid="home-pick" @focusin="onFocusIn" @focusout="focused = false">
    <!-- 찰떡은 앞 카드 윗변 오른쪽에 앉고, 말풍선은 그 왼쪽에 뜬다. 한 버튼이다.
         FR-BID-01.69 9b: 600 미만에서 보이는 순서(말풍선 → 카드 → 위치 선)와 DOM 순서가 같게 카드 앞에 둔다 -->
    <button type="button" class="pick__ask" data-testid="home-pick-ask" @click="ask">
      <span :key="front.bidNoticeNo" class="pick__bubble">{{ BUBBLE }}</span>
      <span
        ref="mochiBox"
        class="pick__mochi"
        :class="{ 'pick__mochi--jump': phase !== 'idle', 'pick__mochi--3d': scene3d === 'ready' }"
        aria-hidden="true"
        data-testid="home-pick-mochi"
        @pointerdown="onMochiDown"
      >
        <img ref="mochiImg" :src="pickMochi" alt="" width="800" height="679" />
        <img :src="pickMochiPoster" alt="" class="pick__poster" width="732" height="590" />
        <span v-if="scene3d === 'loading' || scene3d === 'ready'" ref="stage" class="pick__stage" />
      </span>
    </button>

    <div ref="stack" class="pick__stack">
      <article
        v-for="(bid, index) in bids"
        :key="bid.bidNoticeNo"
        class="pick__card"
        :class="cardClass(index)"
        :aria-hidden="offsetOf(index) === 0 ? undefined : 'true'"
        @pointerenter="onCardEnter(index, $event)"
        @pointerleave="onCardLeave(index, $event)"
      >
        <p class="pick__top">
          <UiDday :close-at="bid.closeAt" :now="now" />
          <span v-if="bid.demandAgencyName" class="pick__agency">{{ bid.demandAgencyName }}</span>
        </p>
        <h2 v-if="offsetOf(index) === 0" class="pick__title">
          <router-link :to="`/bids/${bid.bidNoticeNo}`" class="pick__link">{{
            bid.title
          }}</router-link>
        </h2>
        <p v-else class="pick__title">{{ bid.title }}</p>
        <p class="pick__meta ui-num">
          <span class="pick__price"
            ><span v-if="price(bid).label" class="pick__price-label">{{
              price(bid).label + ' '
            }}</span
            ><span class="pick__price-amount">{{ price(bid).amount }}</span></span
          >
          <span class="pick__bar" aria-hidden="true" />
          <span class="pick__deadline">{{ deadline(bid) }}</span>
        </p>
      </article>
    </div>

    <!-- FR-BID-01.45: 가는 선 + 청록 원 (마감 임박 아래와 같은 부품) -->
    <UiRailDots
      v-if="count > 1"
      class="pick__dots"
      :count="count"
      :index="current"
      :paused="paused"
      label="추천 공고 카드 위치"
      @select="select"
      @toggle="paused = !paused"
      @drag-start="dotDragging = true"
      @drag-end="dotDragging = false"
    />
  </div>
</template>

<style scoped>
.pick {
  position: relative;
  min-width: 0;
  padding-top: 130px;
}

/* 카드는 한 칸에 겹쳐 쌓는다. 높이는 가장 큰 카드를 따라 모두 같다 */
.pick__stack {
  display: grid;
}

/* 선(높이 30) 가운데가 카드 아래 30px이 되게 위 여백 15 */
.pick__dots {
  margin-top: 15px;
}

.pick__card {
  display: flex;
  flex-direction: column;
  grid-area: 1 / 1;
  min-width: 0;
  min-height: 250px;
  padding: 38px 48px;
  border: 1px solid var(--white);
  border-radius: var(--radius-md);
  background: var(--white);
  box-shadow: var(--shadow-float);
  /* ③ 뒤 카드가 커지며 앞 자리로 온다 (01.31) */
  transition:
    transform 350ms ease-out,
    opacity 350ms ease-out,
    filter 350ms ease-out;
}

.pick__card--front {
  position: relative;
  z-index: 3;
}

.pick__card--back {
  overflow: hidden;
  pointer-events: none;
}

/* 뒤 카드는 꾸밈이라 글자는 감춘다 (말풍선 뒤에서 글자가 겹쳐 지저분해 보이지 않게). 앞으로 올 때 글자가 나타난다 */
.pick__card > * {
  transition: opacity 350ms ease-out;
}

.pick__card--back > * {
  opacity: 0;
}

.pick__card--back-1 {
  z-index: 2;
  opacity: 0.7;
  transform: translate(-3%, -52px) rotate(-3deg) scale(0.94);
}

.pick__card--back-2 {
  z-index: 1;
  opacity: 0.45;
  filter: blur(1px);
  transform: translate(-6%, -100px) rotate(-6deg) scale(0.88);
}

/* ② 앞 카드가 오른쪽으로 밀리며 살짝 돌고 사라진다 (01.31) */
.pick__card--leave {
  opacity: 0;
  pointer-events: none;
  transform: translateX(40%) rotate(4deg);
  transition:
    transform 450ms ease-in,
    opacity 450ms ease-in;
}

/* 밀려 나간 카드가 맨 뒤에 다시 들어올 때: 자리로 곧장 가서 살짝 나타난다 */
.pick__card--recycled {
  transition: none;
  animation: pick-arrive 400ms ease-out;
}

@keyframes pick-arrive {
  from {
    opacity: 0;
  }
}

.pick__top {
  display: flex;
  align-items: center;
  gap: 10px;
  min-width: 0;
  font-size: 16px;
}

/* D-day 배지 15px */
.pick__top :deep(.ui-chip) {
  font-size: 15px;
}

.pick__agency {
  min-width: 0;
  color: var(--sub);
  font-size: 16px;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.pick__title {
  display: -webkit-box;
  margin-top: 20px;
  color: var(--ink);
  font-size: 22px;
  font-weight: 600;
  line-height: 1.4;
  word-break: keep-all;
  overflow: hidden;
  overflow-wrap: anywhere;
  -webkit-box-orient: vertical;
  -webkit-line-clamp: 2;
}

.pick__link {
  color: inherit;
  text-decoration: none;
}

/* 카드 어디를 눌러도 공고 상세로 간다 (링크를 카드 전체로 늘린다) */
.pick__link::after {
  position: absolute;
  inset: 0;
  content: '';
}

.pick__link:hover {
  text-decoration: underline;
}

.pick__link:focus-visible {
  outline: none;
}

.pick__card:has(.pick__link:focus-visible) {
  outline: 2px solid var(--accent-strong);
  outline-offset: 2px;
}

.pick__meta {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  gap: 6px 12px;
  margin-top: auto;
  padding-top: 20px;
  color: var(--sub);
  font-size: 16px;
}

/* FR-BID-01.41 6: 라벨(--sub 보통 굵기)과 값(--ink 600)을 나눈다 */
.pick__price-label {
  margin-right: 2px;
  color: var(--sub);
  font-weight: 400;
}

.pick__price-amount {
  color: var(--ink);
  font-weight: 600;
}

.pick__bar {
  width: 1px;
  height: 12px;
  background: var(--border);
}

/* 찰떡은 앞 카드 윗변 오른쪽에 걸터앉고(아래 일부가 카드 위로 겹침), 말풍선은 그 왼쪽 위에 뜬다 */
.pick__ask {
  position: absolute;
  z-index: 5;
  top: 58px;
  right: 7%;
  display: flex;
  align-items: flex-end;
  gap: 12px;
  max-width: calc(100% - 8px);
  text-align: left;
}

/* 테두리 없는 길쭉한 말풍선. 꼬리는 찰떡 쪽(오른쪽) */
.pick__bubble {
  position: relative;
  /* FR-BID-01.69 9d: 모든 폭에서 한 줄, 글자 폭에 맞춘다 */
  flex: none;
  white-space: nowrap;
  margin-bottom: 30px;
  padding: 12px 20px;
  /* FR-BID-01.38 P1: AI 말풍선은 베벨 대신 연한 청록 그림자만, 모서리 4 */
  border-radius: var(--radius-sm);
  background: var(--fab-bg);
  box-shadow: var(--shadow-ai);
  color: var(--accent-deep);
  font-size: 15px;
  font-weight: 600;
  line-height: 1.4;
  word-break: keep-all;
  animation: pick-fade 400ms ease-out;
}

.pick__bubble::after {
  position: absolute;
  top: 50%;
  right: -7px;
  width: 8px;
  height: 12px;
  background: var(--fab-bg);
  clip-path: polygon(0 0, 100% 50%, 0 100%);
  content: '';
  transform: translateY(-50%);
}

@keyframes pick-fade {
  from {
    opacity: 0;
  }
}

/* 투명 배경 찰떡: 폭만 정하고 높이는 그림 비율(800×679)을 따른다 */
.pick__mochi {
  position: relative;
  flex: none;
  width: 122px;
  transform-origin: 50% 100%;
}

.pick__mochi img {
  display: block;
  width: 100%;
  height: auto;
}

/* 칸 크기 · 3D 자리 기준 그림(예전 PNG)은 보이지 않고 자리만 지킨다 (FR-BID-01.37 L1) */
.pick__mochi img:not(.pick__poster) {
  visibility: hidden;
}

/* 3D와 같은 모습으로 찍은 그림. 3D 캔버스 칸과 같은 자리 · 크기 */
.pick__mochi .pick__poster {
  position: absolute;
  inset: -60% -50% -30%;
  width: 200%;
  height: 190%;
  pointer-events: none;
  transition: opacity var(--pick-swap-ms) ease;
}

/* 3D 찰떡 캔버스 칸: 잡아당긴 모양이 잘리지 않게 그림 칸보다 넓다. 눌림은 그림 칸(.pick__mochi)이 받는다 */
.pick__stage {
  position: absolute;
  inset: -60% -50% -30%;
  pointer-events: none;
  opacity: 0;
  transition: opacity var(--pick-swap-ms) ease;
}

.pick__stage :deep(canvas) {
  display: block;
  width: 100%;
  height: 100%;
}

/* FR-BID-01.37 L1: 새로고침하면 3D가 준비될 때까지(약 0.6초) 예전 PNG 찰떡(회색 테두리)이 보이다가 한순간에 3D로 바뀌어,
   다른 찰떡으로 갈아 끼운 것처럼 보였다. 이제 3D와 같은 모습으로 찍은 그림을 같은 자리 · 크기에 두고,
   3D가 뜨면 그림은 흐려지고 3D는 짙어지게 겹쳐 바꾼다. 준비 중(loading)에는 캔버스가 먼저 그려져도 보이지 않는다 */
.pick__mochi {
  --pick-swap-ms: 450ms;
}
.pick__mochi--3d .pick__poster {
  opacity: 0;
}
.pick__mochi--3d .pick__stage {
  opacity: 1;
}

/* ① 찰떡이 눌렸다가 8px 튀고 내려앉는다 (450ms, squash-stretch) */
.pick__mochi--jump {
  animation: pick-jump 450ms ease-out;
}

@keyframes pick-jump {
  0% {
    transform: translateY(0) scale(1, 1);
  }

  20% {
    transform: translateY(2px) scale(1.1, 0.86);
  }

  50% {
    transform: translateY(-8px) scale(0.94, 1.08);
  }

  80% {
    transform: translateY(0) scale(1.06, 0.92);
  }

  100% {
    transform: translateY(0) scale(1, 1);
  }
}

.pick__ask:hover .pick__bubble,
.pick__ask:focus-visible .pick__bubble {
  background: var(--accent-soft);
}

.pick__ask:hover .pick__bubble::after,
.pick__ask:focus-visible .pick__bubble::after {
  background: var(--accent-soft);
}

.pick__ask:focus-visible {
  outline: 2px solid var(--accent-strong);
  outline-offset: 4px;
  border-radius: var(--radius-md);
}

@media (prefers-reduced-motion: reduce) {
  .pick__card,
  .pick__card > *,
  .pick__card--leave {
    transition: none;
  }

  .pick__card--recycled,
  .pick__bubble,
  .pick__mochi--jump {
    animation: none;
  }
}

/* 좁은 화면: 말풍선 · 찰떡을 카드 위에 한 줄로 두고, 뒤 카드는 바로 뒤 한 장만 위로 살짝 보인다 */
@media (max-width: 599.98px) {
  .pick {
    display: flex;
    flex-direction: column;
    padding-top: 0;
    /* FR-BID-01.41 7: 넘기는 중 앞 카드(pick__card--leave)가 오른쪽으로 밀려 화면 밖(약 466px)까지 나가 가로 스크롤이 생기지 않게 묶음 바깥을 자른다.
       FR-BID-01.69 9a: 자르는 자리는 본문 폭이 아니라 화면 끝이다 (그림자 · 밀려 나가는 카드 · 찰떡 그림자가 뚝 잘리지 않게) */
    margin-inline: calc(var(--page-gutter) * -1);
    padding-inline: var(--page-gutter);
    overflow-x: clip;
  }

  /* FR-BID-01.69 9a: 앞 카드 위로 10px 보인다. 3%는 가운데 기준 축소(0.94)로 내려간 윗변을 되돌리는 값 */
  .pick__card--back-1,
  .pick__card--back-2 {
    transform: translateY(calc(-10px - 3%)) scale(0.94);
  }

  /* 맨 뒤 카드는 안 보여도 자리는 차지한다: 제목 줄 수가 달라도 묶음 높이가 같아 넘길 때 아래 내용이 움직이지 않는다 */
  .pick__card--back-2 {
    visibility: hidden;
    opacity: 0;
    filter: none;
  }

  .pick__ask {
    position: relative;
    inset: auto;
    justify-content: flex-end;
    width: 100%;
    margin-bottom: -18px;
  }

  /* FR-BID-01.69 9e: 카드 줄이기 */
  .pick__bubble {
    margin-bottom: 34px;
    padding: 9px 16px;
  }

  .pick__mochi {
    width: 80px;
  }

  .pick__card {
    min-height: 0;
    padding: 18px 18px 16px;
    box-shadow: var(--shadow-card-compact);
  }

  .pick__top,
  .pick__agency {
    font-size: 14px;
  }

  .pick__top :deep(.ui-chip) {
    font-size: 13px;
  }

  .pick__title {
    margin-top: 10px;
    font-size: 18px;
  }

  /* 사이 17 = 8 + 세로선 1 + 8. 마감이 다음 줄로 내려가면 선은 왼쪽 밖이라 잘려 안 보인다 */
  .pick__meta {
    gap: 4px 17px;
    padding-top: 12px;
    overflow-x: clip;
    font-size: 14px;
  }

  .pick__bar {
    display: none;
  }

  /* 카드 전체 누름(.pick__link::after) 위에 그려지므로 누름은 통과시킨다 */
  .pick__deadline {
    position: relative;
    pointer-events: none;
  }

  .pick__deadline::before {
    position: absolute;
    top: 50%;
    left: -9px;
    width: 1px;
    height: 12px;
    background: var(--border);
    content: '';
    transform: translateY(-50%);
  }
}
</style>
