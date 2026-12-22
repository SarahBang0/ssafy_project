<script setup>
// FR-AI-01 챗봇 창 560×560 (와이어프레임 A3·A4). 좁은 화면에서는 화면 크기에 맞춘다.
// 위: 제목·대화 종료·닫기 → 연결한 대상 → 대화 → 추천 질문 한 줄(가로 스크롤) → 입력.
// 숫자(금액·마감)는 대상 요약에 서버 값을 그대로 쓰고, AI 답은 설명만 한다.
import { computed, nextTick, onBeforeUnmount, ref, watch } from 'vue'
import { useRoute } from 'vue-router'

import ChatAnswer from '@/components/chat/ChatAnswer.vue'
import UiButton from '@/components/ui/UiButton.vue'
import { useAuthStore } from '@/stores/auth'
import { useChatStore } from '@/stores/chat'
import { CircleAlert, Send, Sparkle, X } from '@lucide/vue'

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
const TARGET_LABEL = { BID: '이 공고에 묻는 중', PRE_SPEC: '이 사전규격에 묻는 중' }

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
    if (logRef.value) logRef.value.scrollTop = logRef.value.scrollHeight
  },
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
  <section class="chat" role="dialog" aria-label="AI에게 묻기" @keydown.esc="chat.close()">
    <header class="chat__head">
      <v-icon :icon="Sparkle" size="16" aria-hidden="true" />
      <h2 class="chat__title">AI에게 묻기</h2>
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
      <p class="chat__target-label">{{ TARGET_LABEL[chat.target.type] }}</p>
      <div class="d-flex justify-space-between ga-2">
        <p class="chat__target-title">{{ chat.target.title }}</p>
        <button type="button" class="chat__disconnect" @click="chat.disconnect()">연결 끊기</button>
      </div>
      <p v-if="chat.target.summary" class="chat__target-summary">{{ chat.target.summary }}</p>
    </div>

    <div ref="logRef" class="chat__log" role="log" aria-live="polite">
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
          <UiButton v-if="chat.pageTarget" small @click="chat.showWith(chat.pageTarget)">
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
  /* 디자인 시안 v2 A3 377:3874 (FR-USER-02.11): 1920 프레임 672 정사각, 떠 있는 창은 테두리 없이 그림자 */
  width: min(var(--chat-panel), calc(100vw - 24px));
  height: min(var(--chat-panel), calc(100dvh - 120px));
  overflow: hidden;
  border-radius: var(--radius-lg);
  background: var(--white);
  box-shadow: var(--shadow-float);
}

.chat__head {
  display: flex;
  align-items: center;
  gap: 8px;
  padding: 12px 14px 12px 20px;
  border-bottom: 1px solid var(--line);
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
  color: var(--accent-strong);
  font-size: var(--fs-meta);
  white-space: nowrap;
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
