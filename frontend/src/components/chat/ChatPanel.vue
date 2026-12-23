<script setup>
// FR-AI-01 챗봇 창 560×560 (와이어프레임 A3·A4). 좁은 화면에서는 화면 크기에 맞춘다.
// 위: 제목·대화 종료·닫기 → 연결한 대상 → 대화 → 추천 질문 한 줄(가로 스크롤) → 입력.
// 숫자(금액·마감)는 대상 요약에 서버 값을 그대로 쓰고, AI 답은 설명만 한다.
// FR-AI-01.21: 기본은 오른쪽 아래, anchor가 있으면 그 자리가 가운데. 왼쪽 위 손잡이로 크기를 바꾼다(960 이상).
// FR-MYPAGE-01.33: 대상 이름 윗줄 문구는 그 상세를 보는 중인지로 갈린다. 제목 앞 그림은 찰떡(올리면 띠용).
import { computed, nextTick, onBeforeUnmount, onMounted, ref, watch } from 'vue'
import { useRoute } from 'vue-router'

import ChatAnswer from '@/components/chat/ChatAnswer.vue'
import UiButton from '@/components/ui/UiButton.vue'
import { useAuthStore } from '@/stores/auth'
import { useChatStore } from '@/stores/chat'
import {
  CHAT_GAP,
  CHAT_HEIGHT_ROOM,
  CHAT_STEP,
  centeredCorner,
  chatSafeTop,
  clampSize,
  keepInside,
} from '@/utils/chatWindow'
import { ArrowRight, CircleAlert, Send, X } from '@lucide/vue'

// 제목 앞 찰떡 그림. 템플릿에 주소를 바로 적으면 Windows에서 이 파일을 쓰는 테스트가 시작하지 못해 ChatWidget처럼 변수로 둔다 (FR-BID-01.71)
const chaltteokFace = '/hero/hero-mochi-alpha.png'

const QUESTION_MAX = 500
// FR-AI-01.18: 추천 질문은 사용자가 보내는 말이라 사용자 말투(해요체 물음)로 쓴다. 안내 문구는 하십시오체 그대로
// FR-AI-01.19: 챗봇은 회사 정보를 받지 않으므로 공고문만으로 답할 수 있는 질문만 둔다(「우리 회사」 질문 X)
const SUGGESTIONS = {
  BID: [
    '참가 자격이 어떻게 되나요?',
    '마감까지 뭘 준비해야 하나요?',
    '지역 제한이 있나요?',
    '공동수급도 되나요?',
    '평가는 어떻게 하나요?',
  ],
  PRE_SPEC: [
    '참가 조건이 어떻게 되나요?',
    '어떤 서류를 준비해야 하나요?',
    '투입 인력 조건이 있나요?',
    '사업 내용을 요약해 주세요',
  ],
}
// FR-MYPAGE-01.33: away = 다른 화면을 보는 중, here = 바로 그 상세를 보는 중
const TARGET_LABEL = {
  BID: { away: '대화 중인 공고', here: '현재 보고 있는 공고' },
  PRE_SPEC: { away: '대화 중인 사전규격', here: '현재 보고 있는 사전규격' },
}
const TARGET_PATH = { BID: '/bids', PRE_SPEC: '/pre-specs' }

const chat = useChatStore()
const auth = useAuthStore()
const route = useRoute()

const draft = ref('')
const inputRef = ref(null)
const logRef = ref(null)

const canAsk = computed(() => auth.isLoggedIn && Boolean(chat.target))
const suggestions = computed(() => SUGGESTIONS[chat.target?.type] ?? [])
const placeholder = computed(() => {
  if (chat.pending) return '답변이 끝나면 입력할 수 있습니다'
  return '질문을 입력해 주십시오'
})

function send(text = draft.value) {
  if (!canAsk.value || chat.pending || !text.trim()) return
  if (text === draft.value) draft.value = ''
  chat.ask(text)
}

// 한글 조합 중 Enter는 글자를 확정하는 키라 보내지 않는다
function onEnter(event) {
  if (event.isComposing || event.keyCode === 229) return
  send()
}

watch(
  () => [chat.messages.length, chat.pending],
  async () => {
    await nextTick()
    if (!logRef.value) return
    scrollAnchor = null
    logRef.value.scrollTop = logRef.value.scrollHeight
  },
)

// FR-AI-01.21: 창 크기가 바뀌거나 안내 줄이 생겨 대화 칸이 바뀌어도 보던 자리를 지킨다.
// scrollAnchor가 null이면 맨 아래, 아니면 보고 있던 맨 위 말풍선과 그 안의 비율 자리다
let scrollAnchor = null
let restoredTop = null
let logSize = ''
let logObserver = null
const sizeOfLog = () => `${logRef.value.clientWidth}x${logRef.value.clientHeight}`

function rememberScroll() {
  const log = logRef.value
  // 스스로 옮긴 것은 다시 기억하지 않는다 (끄는 동안 자리가 밀리지 않게)
  const own = restoredTop !== null && Math.abs(log.scrollTop - restoredTop) < 1
  restoredTop = null
  // 칸 크기가 바뀌며 브라우저가 옮긴 것은 버린다. 아래 observer가 되돌린다
  if (own || sizeOfLog() !== logSize) return
  if (log.scrollHeight - log.clientHeight - log.scrollTop <= 1) {
    scrollAnchor = null
    return
  }
  const top = log.getBoundingClientRect().top
  const item = [...log.children].find((child) => child.getBoundingClientRect().bottom > top)
  if (!item) return
  const rect = item.getBoundingClientRect()
  scrollAnchor = { item, ratio: (top - rect.top) / rect.height }
}

function restoreScroll() {
  const log = logRef.value
  // 크기가 그대로면(observer가 처음 부를 때) 두지 않는다. 다시 연 창의 자리는 지금 그대로다
  if (!log || sizeOfLog() === logSize) return
  logSize = sizeOfLog()
  const before = log.scrollTop
  if (scrollAnchor?.item.isConnected) {
    const rect = scrollAnchor.item.getBoundingClientRect()
    log.scrollTop += rect.top - log.getBoundingClientRect().top + scrollAnchor.ratio * rect.height
  } else {
    log.scrollTop = log.scrollHeight
  }
  if (log.scrollTop !== before) restoredTop = log.scrollTop
}

onMounted(() => {
  logSize = sizeOfLog()
  rememberScroll()
  if (typeof window.ResizeObserver !== 'function') return
  logObserver = new window.ResizeObserver(restoreScroll)
  logObserver.observe(logRef.value)
})
onBeforeUnmount(() => logObserver?.disconnect())

// FR-AI-01.21 창 자리: corner(오른쪽 아래 모서리)가 null이면 지금처럼 오른쪽 아래
const panelRef = ref(null)
const corner = ref(null)
const readViewport = () => ({
  width: document.documentElement.clientWidth || window.innerWidth,
  height: document.documentElement.clientHeight || window.innerHeight,
})
const viewport = ref(readViewport())
const headerHeight = () =>
  parseFloat(getComputedStyle(document.documentElement).getPropertyValue('--header-h')) || 0
const panelBox = () => ({
  width: panelRef.value.offsetWidth,
  height: panelRef.value.offsetHeight,
})

function place() {
  viewport.value = readViewport()
  corner.value = chat.anchor
    ? centeredCorner(chat.anchor, panelBox(), viewport.value, headerHeight())
    : null
}

function onWindowResize() {
  viewport.value = readViewport()
  if (corner.value) {
    corner.value = keepInside(corner.value, panelBox(), viewport.value, headerHeight())
  }
}

// onMounted는 첫 화면이 그려지기 전이라 오른쪽 아래가 깜빡 보이지 않는다
onMounted(() => {
  place()
  window.addEventListener('resize', onWindowResize)
})
watch(() => chat.anchor, place, { flush: 'post' })
onBeforeUnmount(() => window.removeEventListener('resize', onWindowResize))

const panelStyle = computed(() => {
  const style = {}
  if (chat.size.width !== null) style['--chat-w'] = `${chat.size.width}px`
  if (chat.size.height !== null) style['--chat-h'] = `${chat.size.height}px`
  if (corner.value) {
    style['--chat-right'] = `${viewport.value.width - corner.value.x}px`
    style['--chat-bottom'] = `${viewport.value.height - corner.value.y}px`
  }
  return style
})

// FR-AI-01.21 크기 조절. 바꾼 축만 스토어에 남긴다. base는 조절을 시작할 때 화면에 보이는 크기
function resizeTo(wanted, base) {
  const view = readViewport()
  const fit = corner.value
    ? {
        width: corner.value.x - CHAT_GAP,
        height: corner.value.y - chatSafeTop(view, headerHeight()),
      }
    : { width: view.width - CHAT_GAP, height: view.height - CHAT_HEIGHT_ROOM }
  for (const axis of ['width', 'height']) {
    const next = clampSize(wanted[axis], fit[axis])
    const shown = chat.size[axis] === null ? base[axis] : Math.min(chat.size[axis], fit[axis])
    if (next !== shown) chat.size[axis] = next
  }
}

let drag = null
function onResizeDown(event) {
  if (event.button !== 0) return
  drag = { x: event.clientX, y: event.clientY, ...panelBox() }
  // 손잡이가 포인터를 잡아 끄는 동안 뒤 화면이 반응하지 않는다
  event.currentTarget.setPointerCapture?.(event.pointerId)
}
function onResizeMove(event) {
  if (!drag) return
  resizeTo(
    {
      width: drag.width + drag.x - event.clientX,
      height: drag.height + drag.y - event.clientY,
    },
    drag,
  )
}
function endResize() {
  drag = null
}

// 손잡이가 화살표 방향으로 움직인다 (왼쪽 · 위로 가면 커진다)
const RESIZE_KEYS = {
  ArrowLeft: ['width', 1],
  ArrowRight: ['width', -1],
  ArrowUp: ['height', 1],
  ArrowDown: ['height', -1],
}
function onResizeKey(event) {
  const step = RESIZE_KEYS[event.key]
  if (!step) return
  event.preventDefault()
  const [axis, direction] = step
  const base = panelBox()
  resizeTo({ ...base, [axis]: base[axis] + direction * CHAT_STEP }, base)
}

// FR-AI-01.21 공고 이름 링크. 이미 그 상세면 글자만 보인다
const targetPath = computed(() =>
  chat.target
    ? `${TARGET_PATH[chat.target.type]}/${encodeURIComponent(chat.target.no)}`
    : undefined,
)
const onTargetPage = computed(() => route.path === targetPath.value)
// 이동하면 누른 링크가 글자로 바뀌어 초점이 빠진다(Esc가 안 듣는다). 이 watch는 화면을 고치기 전에 돌아, 링크에 있던 초점을 입력칸으로 옮긴다
watch(onTargetPage, (now) => {
  if (!now || !document.activeElement?.classList.contains('chat__target-link')) return
  nextTick(() => inputRef.value?.focus({ preventScroll: true }))
})
// 960 미만은 창이 화면을 덮으니 이동하며 닫는다(대화는 남는다). 새 탭으로 여는 누름은 그대로 둔다
function onTargetClick(event) {
  if (event.button !== 0 || event.ctrlKey || event.metaKey || event.shiftKey || event.altKey) return
  if (window.matchMedia?.('(max-width: 959.98px)').matches) chat.close()
}

const qualifying = computed(
  () => chat.target?.type === 'BID' && chat.target.no === chat.explainingBidNo,
)
// BUG-1587: 추천 질문 줄은 스크롤 막대를 숨겨, 넘치면 마우스로 넘길 방법이 없었다.
// 넘칠 때만 양끝 화살표를 두고(시작에서는 왼쪽 · 끝에서는 오른쪽이 없다), 누르면 보이는 폭의 80%만큼 넘긴다.
// 터치는 지금처럼 밀어서 넘기고, 키보드는 ← →로 앞 · 뒤 질문에 초점을 옮긴다(초점이 가면 브라우저가 그 질문을 줄 안으로 들인다).
const SUGGEST_STEP = 0.8
const suggestRef = ref(null)
const canPrev = ref(false)
const canNext = ref(false)
let suggestObserver = null

function updateSuggestArrows() {
  const el = suggestRef.value
  if (!el) {
    canPrev.value = false
    canNext.value = false
    return
  }
  canPrev.value = el.scrollLeft > 1
  canNext.value = el.scrollWidth - el.clientWidth - el.scrollLeft > 1
}

function scrollSuggest(direction) {
  const el = suggestRef.value
  if (!el) return
  const reduce = window.matchMedia?.('(prefers-reduced-motion: reduce)').matches === true
  el.scrollBy({
    left: direction * Math.round(el.clientWidth * SUGGEST_STEP),
    behavior: reduce ? 'auto' : 'smooth',
  })
}

function onSuggestKey(event) {
  if (event.key !== 'ArrowRight' && event.key !== 'ArrowLeft') return
  const buttons = [...(suggestRef.value?.querySelectorAll('button') ?? [])]
  const index = buttons.indexOf(event.target)
  if (index < 0) return
  event.preventDefault()
  const next = buttons[index + (event.key === 'ArrowRight' ? 1 : -1)]
  if (!next) return
  next.focus()
  next.scrollIntoView?.({ inline: 'nearest', block: 'nearest' })
}

// 줄이 생기거나 바뀔 때(대상 연결 · 답변 끝) 다시 재고, 창 크기가 바뀌면 ResizeObserver로 다시 잰다
watch(suggestRef, (el) => {
  suggestObserver?.disconnect()
  suggestObserver = null
  if (el && typeof window.ResizeObserver === 'function') {
    suggestObserver = new window.ResizeObserver(updateSuggestArrows)
    suggestObserver.observe(el)
  }
  updateSuggestArrows()
})
// BUG-1613: 초점이 있던 화살표가 v-if로 사라지면 초점이 문서 처음으로 빠진다.
// 이 watch는 화면을 고치기 전에 돌아 그때 초점이 화살표에 있었는지 볼 수 있다. 있었으면 줄의 끝(처음) 질문으로 옮긴다.
// 줄이 다시 스크롤되지 않게 preventScroll로 옮긴다.
function moveFocusFromArrow(label, pick) {
  const arrow = document.activeElement
  if (
    arrow?.getAttribute?.('aria-label') !== label ||
    !suggestRef.value?.parentElement?.contains(arrow)
  )
    return
  nextTick(() => {
    const buttons = suggestRef.value?.querySelectorAll('button') ?? []
    pick(buttons)?.focus({ preventScroll: true })
  })
}
watch(canNext, (now) => {
  if (!now) moveFocusFromArrow('다음 추천 질문', (buttons) => buttons[buttons.length - 1])
})
watch(canPrev, (now) => {
  if (!now) moveFocusFromArrow('이전 추천 질문', (buttons) => buttons[0])
})
watch(suggestions, async () => {
  await nextTick()
  updateSuggestArrows()
})
onBeforeUnmount(() => suggestObserver?.disconnect())

watch(
  () => chat.open,
  async (open) => {
    if (!open) return
    await nextTick()
    inputRef.value?.focus()
  },
  { immediate: true },
)
</script>

<template>
  <section
    ref="panelRef"
    class="chat"
    :class="{ 'chat--placed': corner }"
    :style="panelStyle"
    role="dialog"
    aria-label="AI에게 묻기"
    @keydown.esc="chat.close()"
  >
    <button
      type="button"
      class="chat__resize"
      aria-label="챗봇 창 크기 조절"
      @pointerdown="onResizeDown"
      @mousedown.prevent
      @pointermove="onResizeMove"
      @pointerup="endResize"
      @pointercancel="endResize"
      @lostpointercapture="endResize"
      @keydown="onResizeKey"
    >
      <svg width="24" height="24" viewBox="0 0 24 24" aria-hidden="true" focusable="false">
        <path
          d="M6 12 12 6M6 17 17 6"
          fill="none"
          stroke="currentColor"
          stroke-width="1.6"
          stroke-linecap="round"
        />
      </svg>
    </button>
    <header class="chat__head">
      <div class="chat__name">
        <img :src="chaltteokFace" alt="" class="chat__face" width="24" height="24" />
        <h2 class="chat__title">AI에게 묻기</h2>
      </div>
      <UiButton small class="chat__end ml-auto" @click="chat.end()">대화 종료</UiButton>
      <v-btn
        icon
        variant="text"
        size="small"
        density="comfortable"
        class="chat__close"
        aria-label="닫기"
        @click="chat.close()"
      >
        <v-icon :icon="X" size="20" aria-hidden="true" />
      </v-btn>
    </header>

    <div v-if="chat.target" class="chat__target">
      <p class="chat__target-label">
        {{ TARGET_LABEL[chat.target.type][onTargetPage ? 'here' : 'away'] }}
      </p>
      <div class="d-flex justify-space-between ga-2">
        <p v-if="onTargetPage" class="chat__target-title">{{ chat.target.title }}</p>
        <p v-else class="chat__target-title">
          <router-link
            :to="targetPath"
            class="chat__target-link"
            :title="chat.target.title"
            @click="onTargetClick"
          >
            <span class="chat__target-name">{{ chat.target.title }}</span>
            <v-icon :icon="ArrowRight" size="16" aria-hidden="true" />
          </router-link>
        </p>
        <button type="button" class="chat__disconnect" @click="chat.disconnect()">연결 끊기</button>
      </div>
      <p v-if="chat.target.summary" class="chat__target-summary">{{ chat.target.summary }}</p>
    </div>

    <div
      ref="logRef"
      class="chat__log"
      role="log"
      aria-live="polite"
      @scroll.passive="rememberScroll"
    >
      <div v-if="!auth.isLoggedIn" class="chat__guide">
        <p class="mb-3">로그인하면 AI에게 질문할 수 있습니다</p>
        <UiButton
          small
          :to="{ path: '/login', query: { redirect: route.fullPath } }"
          @click="chat.close()"
        >
          로그인
        </UiButton>
      </div>
      <template v-else-if="!chat.target">
        <div class="chat__guide">
          <p class="mb-3">
            공고 상세나 사전규격 상세에서 「AI 분석」을 누르면 그 문서에 대해 질문할 수 있습니다
          </p>
          <UiButton
            v-if="chat.pageTarget"
            small
            @click="chat.showWith(chat.pageTarget, chat.anchor)"
          >
            지금 보는 문서 연결
          </UiButton>
        </div>
      </template>

      <template v-for="message in chat.messages" :key="message.id">
        <!-- 실패는 답 말풍선과 다른 모양의 안내와 「다시 시도」다 (#965) -->
        <div v-if="message.failed" class="chat__failed" role="alert">
          <v-icon :icon="CircleAlert" size="16" aria-hidden="true" />
          <p class="chat__failed-text">{{ message.text }}</p>
          <UiButton
            small
            class="chat__retry"
            :disabled="!canAsk || chat.pending"
            @click="chat.retry(message.id)"
          >
            다시 시도
          </UiButton>
        </div>
        <div v-else class="chat__bubble" :class="`chat__bubble--${message.role}`">
          <!-- FR-AI-01.15: AI 답은 마크다운 일부와 근거 번호를 그린다. 내 질문은 글자 그대로 -->
          <ChatAnswer
            v-if="message.role === 'ai' && !message.error"
            :text="message.text"
            :citations="message.citations ?? []"
          />
          <p v-else class="chat__text" :class="{ 'ui-sub': message.error }">{{ message.text }}</p>
          <p v-for="notice in message.notices" :key="notice" class="chat__source">{{ notice }}</p>
          <p v-if="message.aiNotice" class="chat__source chat__ai-notice">{{ message.aiNotice }}</p>
        </div>
      </template>

      <div v-if="chat.pending" class="chat__bubble chat__bubble--ai chat__pending" role="status">
        답변을 준비하고 있습니다
        <span class="chat__dots" aria-hidden="true"><i /><i /><i /></span>
      </div>
    </div>

    <!-- BUG-1587: 넘칠 때만 양끝 화살표. 화살표는 추천 질문 목록(ul) 밖에 둔다 -->
    <div
      v-if="canAsk && !chat.pending"
      class="chat__suggest-wrap"
      :class="{ 'chat__suggest-wrap--prev': canPrev, 'chat__suggest-wrap--next': canNext }"
    >
      <ul
        ref="suggestRef"
        class="chat__suggest"
        aria-label="추천 질문"
        @scroll.passive="updateSuggestArrows"
        @keydown="onSuggestKey"
      >
        <li v-for="text in suggestions" :key="text">
          <button type="button" @click="send(text)">{{ text }}</button>
        </li>
      </ul>
      <button
        v-if="canPrev"
        type="button"
        class="chat__suggest-arrow chat__suggest-arrow--prev"
        aria-label="이전 추천 질문"
        @click="scrollSuggest(-1)"
      >
        <svg width="16" height="16" viewBox="0 0 20 20" aria-hidden="true" focusable="false">
          <polyline
            points="13 4 7 10 13 16"
            fill="none"
            stroke="currentColor"
            stroke-width="2.2"
            stroke-linecap="round"
            stroke-linejoin="round"
          />
        </svg>
      </button>
      <button
        v-if="canNext"
        type="button"
        class="chat__suggest-arrow chat__suggest-arrow--next"
        aria-label="다음 추천 질문"
        @click="scrollSuggest(1)"
      >
        <svg width="16" height="16" viewBox="0 0 20 20" aria-hidden="true" focusable="false">
          <polyline
            points="7 4 13 10 7 16"
            fill="none"
            stroke="currentColor"
            stroke-width="2.2"
            stroke-linecap="round"
            stroke-linejoin="round"
          />
        </svg>
      </button>
    </div>

    <!-- FR-AI-01.21: 읽기 프로그램이 알림을 읽도록 칸은 늘 두고 글자만 넣고 뺀다 -->
    <div role="status" data-testid="chat-qualifying">
      <p v-if="qualifying" class="chat__qualifying">
        자격 검사 중입니다. 끝나면 질문할 수 있습니다
      </p>
    </div>

    <form class="chat__form" @submit.prevent="send()">
      <input
        ref="inputRef"
        v-model="draft"
        type="text"
        class="chat__input"
        :maxlength="QUESTION_MAX"
        :placeholder="placeholder"
        aria-label="질문"
        autocomplete="off"
        :disabled="!canAsk || chat.pending"
        @keydown.enter.prevent="onEnter"
      />
      <UiButton v-if="chat.pending" variant="primary" class="chat__stop" @click="chat.stop()">
        <v-icon :icon="Send" size="16" class="mr-1" aria-hidden="true" />
        답변 중지
      </UiButton>
      <UiButton
        v-else
        type="submit"
        variant="primary"
        class="chat__send"
        :disabled="!canAsk || !draft.trim()"
      >
        <v-icon :icon="Send" size="16" class="mr-1" aria-hidden="true" />
        보내기
      </UiButton>
    </form>
  </section>
</template>

<style scoped>
.chat {
  display: flex;
  flex-direction: column;
  /* 디자인 시안 v2 A3 377:3874 (FR-USER-02.11): 1920 프레임 672 정사각.
     바뀜(FR-AI-01.21, 12/22 예진): 테두리 없이 회색 그림자 → 1px 연한 민트 테두리 + 옅은 청록 그림자. 테두리는 창 크기 안에 든다 */
  width: min(var(--chat-panel), calc(100vw - 24px));
  height: min(var(--chat-panel), calc(100dvh - 120px));
  overflow: hidden;
  box-sizing: border-box;
  border: 1px solid var(--chat-line);
  border-radius: var(--radius-lg);
  background: var(--white);
  box-shadow: var(--shadow-chat);
  position: relative;
}

/* FR-AI-01.21: 폰에서는 창만 좌우 12px씩. 높이 자리와 챗봇 버튼은 그대로라 버튼 위 10px(.chat-widget의 gap)에 띄운다 */
@media (max-width: 599.98px) {
  .chat {
    position: fixed;
    right: 12px;
    bottom: calc(var(--chatbot-edge) + var(--chatbot-size) + 10px);
    left: 12px;
    width: auto;
  }
}

/* FR-AI-01.21: 바꾼 크기와 카드 가운데 자리는 960 이상에서만 쓴다. 미만은 지금 그대로 */
@media (min-width: 960px) {
  .chat {
    width: min(var(--chat-w, var(--chat-panel)), calc(100vw - 24px));
    height: min(var(--chat-h, var(--chat-panel)), calc(100dvh - 120px));
  }

  /* 챗봇 버튼과 겹치면 창이 위다 */
  .chat--placed {
    position: fixed;
    right: var(--chat-right);
    bottom: var(--chat-bottom);
    z-index: 1;
  }
}

/* FR-AI-01.21 크기 조절 손잡이: 왼쪽 위 모서리. 마우스를 쓰는 960 이상에서만 */
.chat__resize {
  position: absolute;
  top: 0;
  left: 0;
  z-index: 1;
  display: none;
  width: 24px;
  height: 24px;
  padding: 0;
  border-radius: var(--radius-lg) 0 var(--radius-sm) 0;
  color: var(--sub);
  cursor: nwse-resize;
  touch-action: none;
}

.chat__resize svg {
  display: block;
}

.chat__resize:hover {
  background: var(--accent-soft);
  color: var(--accent-strong);
}

.chat__resize:focus-visible {
  color: var(--accent-strong);
  outline: 2px solid var(--accent-strong);
  outline-offset: -2px;
}

@media (min-width: 960px) and (hover: hover) and (pointer: fine) {
  .chat__resize {
    display: block;
  }
}

.chat__head {
  display: flex;
  align-items: center;
  gap: 8px;
  padding: 12px 14px 12px 20px;
  border-bottom: 1px solid var(--line);
}

/* 손잡이가 제목 아이콘과 겹치지 않게 */
@media (min-width: 960px) and (hover: hover) and (pointer: fine) {
  .chat__head {
    padding-left: 24px;
  }
}

.chat__name {
  display: flex;
  align-items: center;
  gap: 8px;
}

.chat__face {
  object-fit: contain;
}

/* FR-MYPAGE-01.33: 그림 · 제목에 올리면 찰떡만 띠용 (mochi-boing은 styles/tokens.css) */
@media (hover: hover) and (prefers-reduced-motion: no-preference) {
  .chat__name:hover .chat__face {
    animation: mochi-boing 600ms ease-out;
    transform-origin: 50% 90%;
  }
}

.chat__title {
  font-size: var(--fs-card-title);
  font-weight: 700;
}

.chat__target {
  padding: 14px 20px;
  background: var(--bg);
  font-size: var(--fs-meta);
}

.chat__target-label,
.chat__target-summary {
  color: var(--sub);
}

.chat__target-title {
  min-width: 0;
  margin: 2px 0;
  font-size: var(--fs-body);
  font-weight: 700;
  overflow-wrap: anywhere;
}

/* FR-AI-01.21 공고 이름 링크: 이름만 말줄임하고 화살표는 줄이지 않는다 */
.chat__target-link {
  display: inline-flex;
  align-items: center;
  gap: 4px;
  max-width: 100%;
  color: inherit;
  text-decoration: none;
}

.chat__target-name {
  min-width: 0;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.chat__target-link .v-icon {
  flex: 0 0 auto;
}

.chat__target-link:hover .chat__target-name,
.chat__target-link:focus-visible .chat__target-name {
  text-decoration: underline;
}

.chat__target-link:focus-visible {
  outline: 2px solid var(--accent-strong);
  outline-offset: 2px;
  border-radius: var(--radius-sm);
}

.chat__disconnect {
  flex: 0 0 auto;
  color: var(--sub);
}

.chat__log {
  /* FR-AI-01.15: 답 안 「이름: 값」 두 칸을 창 폭으로 위아래로 바꾼다 */
  container: chat / inline-size;
  display: flex;
  flex: 1;
  flex-direction: column;
  gap: 12px;
  min-height: 0;
  overflow-y: auto;
  padding: 18px 20px;
}

.chat__guide {
  margin: auto;
  color: var(--sub);
  font-size: var(--fs-small);
  text-align: center;
}

.chat__bubble {
  max-width: min(400px, 85%);
  padding: 12px 14px;
  border: 1px solid var(--border);
  border-radius: var(--radius-md);
  background: var(--white);
  /* FR-AI-01.15: 본문 14px 이상 · 줄 간격 1.65 · 낱말 단위 줄바꿈 · 자간 0 */
  font-size: max(14px, var(--fs-body));
  line-height: 1.65;
  letter-spacing: 0;
  word-break: keep-all;
  overflow-wrap: anywhere;
}

.chat__bubble--user {
  align-self: flex-end;
  border: 0;
  background: var(--chat-user-bg);
  font-weight: 500;
}

.chat__bubble--ai {
  align-self: flex-start;
  max-width: 100%;
  border-color: var(--line);
  box-shadow: var(--shadow-card);
}

/* 답변 중 표시는 대화 맨 아래(입력창 바로 위)에 둔다. 시안 A4: 회색 바탕 */
.chat__pending {
  margin-top: auto;
  background: var(--bg);
  box-shadow: none;
}

.chat__text {
  white-space: pre-wrap;
}

.chat__failed {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  gap: 8px;
  align-self: stretch;
  padding: 10px 12px;
  border: 1px dashed var(--danger);
  border-radius: var(--radius-md);
  color: var(--danger);
  font-size: var(--fs-small);
}

.chat__failed-text {
  flex: 1 1 160px;
  overflow-wrap: anywhere;
}

.chat__source {
  margin-top: 6px;
  color: var(--sub);
  font-size: var(--fs-meta);
}

.chat__dots i {
  display: inline-block;
  width: 4px;
  height: 4px;
  margin-left: 4px;
  border-radius: 50%;
  background: var(--sub);
  animation: chat-dot 1.2s infinite ease-in-out;
}

.chat__dots i:nth-child(2) {
  animation-delay: 0.2s;
}

.chat__dots i:nth-child(3) {
  animation-delay: 0.4s;
}

@keyframes chat-dot {
  0%,
  100% {
    opacity: 0.2;
  }

  50% {
    opacity: 1;
  }
}

@media (prefers-reduced-motion: reduce) {
  .chat__dots i {
    animation: none;
  }
}

/* 추천 질문: 입력창 바로 위 한 줄, 넘치면 가로로 넘긴다. 스크롤 막대는 숨긴다 (FR-AI-01.15) */
/* BUG-1587: 줄을 감싸 양끝에 화살표 · 흐림을 얹는다. 흐림은 화살표가 있는 쪽 끝에만 */
.chat__suggest-wrap {
  position: relative;
  flex: 0 0 auto;
}

.chat__suggest-wrap::before,
.chat__suggest-wrap::after {
  position: absolute;
  top: 0;
  bottom: 4px;
  z-index: 1;
  width: 56px;
  pointer-events: none;
  content: '';
  opacity: 0;
  transition: opacity 0.2s ease;
}

.chat__suggest-wrap::before {
  left: 0;
  background: linear-gradient(to right, var(--white) 45%, transparent);
}

.chat__suggest-wrap::after {
  right: 0;
  background: linear-gradient(to left, var(--white) 45%, transparent);
}

.chat__suggest-wrap--prev::before,
.chat__suggest-wrap--next::after {
  opacity: 1;
}

/* 원 32px = 누르는 자리 32px. 흰 원 + 연한 청록 그림자, 꺾쇠는 --accent-deep (홈 카드 줄 화살표와 같은 SVG) */
.chat__suggest-arrow {
  position: absolute;
  top: calc(50% - 2px);
  z-index: 2;
  display: grid;
  place-items: center;
  width: 32px;
  height: 32px;
  padding: 0;
  border-radius: 50%;
  background: var(--white);
  box-shadow: var(--shadow-ai);
  color: var(--accent-deep);
  transform: translateY(-50%);
}

.chat__suggest-arrow:hover {
  background-color: var(--accent-soft);
}

.chat__suggest-arrow:focus-visible {
  outline: 2px solid var(--accent-strong);
  outline-offset: -2px;
}

.chat__suggest-arrow--prev {
  left: 8px;
}

.chat__suggest-arrow--next {
  right: 8px;
}

@media (prefers-reduced-motion: reduce) {
  .chat__suggest-wrap::before,
  .chat__suggest-wrap::after {
    transition: none;
  }
}

.chat__suggest {
  display: flex;
  gap: 6px;
  overflow-x: auto;
  padding: 4px 20px 8px;
  list-style: none;
  scrollbar-width: none;
}

.chat__suggest::-webkit-scrollbar {
  display: none;
}

.chat__suggest button {
  padding: 4px 10px;
  border-radius: var(--radius-sm);
  background: var(--accent-soft);
  color: var(--accent-deep);
  font-size: var(--fs-meta);
  font-weight: 700;
  white-space: nowrap;
}

/* FR-AI-01.21 자격 검사 중 미리 안내 (입력칸 위 회색 한 줄) */
.chat__qualifying {
  padding: 4px 20px 8px;
  color: var(--sub);
  font-size: var(--fs-meta);
}

.chat__form {
  display: flex;
  gap: 8px;
  padding: 12px 20px 14px;
  border-top: 1px solid var(--line);
}

.chat__input {
  flex: 1;
  min-width: 0;
  height: var(--ctl-h);
  padding: 0 14px;
  /* FR-BID-02.31 2번: G2 입력 칸 모양. 바탕 --field-bg · 테두리 없음 · 모서리 6, 초점이면 브라우저 테두리 대신 청록 1px */
  border: 1px solid transparent;
  border-radius: var(--radius-md);
  background: var(--field-bg);
  color: var(--ink);
  font-size: var(--fs-body);
}

.chat__input:focus {
  outline: none;
  border-color: var(--accent-strong);
}

.chat__send,
.chat__stop {
  height: var(--ctl-h);
}

.chat__input::placeholder {
  color: var(--placeholder);
}

.chat__input:disabled {
  background: var(--bg2);
}
</style>
