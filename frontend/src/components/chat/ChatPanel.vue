<script setup>
// FR-AI-01 챗봇 창 560×560 (와이어프레임 A3·A4). 좁은 화면에서는 화면 크기에 맞춘다.
// 위: 제목·대화 종료·닫기 → 연결한 대상 → 대화 → 추천 질문 한 줄(가로 스크롤) → 입력.
// 숫자(금액·마감)는 대상 요약에 서버 값을 그대로 쓰고, AI 답은 설명만 한다.
import { computed, nextTick, ref, watch } from 'vue'
import { useRoute } from 'vue-router'

import UiButton from '@/components/ui/UiButton.vue'
import { useAuthStore } from '@/stores/auth'
import { useChatStore } from '@/stores/chat'

const QUESTION_MAX = 500
const SUGGESTIONS = {
  BID: [
    '제출 서류가 무엇입니까',
    '지역 제한이 있습니까',
    '공동수급이 가능합니까',
    '평가 기준을 알려 주십시오',
    '3줄로 요약해 주십시오',
  ],
  PRE_SPEC: [
    '준비할 서류가 무엇입니까',
    '투입 인력 조건이 있습니까',
    '수행 실적 조건이 있습니까',
    '사업 내용을 요약해 주십시오',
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

const sourceText = (citations) =>
  citations.map((cite) => [cite.title, cite.location].filter(Boolean).join(' ')).join(' · ')

watch(
  () => [chat.messages.length, chat.pending],
  async () => {
    await nextTick()
    if (logRef.value) logRef.value.scrollTop = logRef.value.scrollHeight
  },
)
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
      <v-icon icon="mdi-star-four-points" size="16" aria-hidden="true" />
      <h2 class="chat__title">AI에게 묻기</h2>
      <UiButton small class="chat__end ml-auto" @click="chat.end()">대화 종료</UiButton>
      <v-btn
        icon="mdi-close"
        variant="text"
        size="small"
        density="comfortable"
        class="chat__close"
        aria-label="닫기"
        @click="chat.close()"
      />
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
            공고 상세나 사전규격 상세에서 「AI와 분석하기」를 누르면 그 문서에 대해 질문할 수
            있습니다
          </p>
          <UiButton v-if="chat.pageTarget" small @click="chat.showWith(chat.pageTarget)">
            지금 보는 문서 연결
          </UiButton>
        </div>
      </template>

      <template v-for="message in chat.messages" :key="message.id">
        <!-- 실패는 답 말풍선과 다른 모양의 안내와 「다시 시도」다 (#965) -->
        <div v-if="message.failed" class="chat__failed" role="alert">
          <v-icon icon="mdi-alert-circle-outline" size="16" aria-hidden="true" />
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
          <p class="chat__text" :class="{ 'ui-sub': message.error }">{{ message.text }}</p>
          <p v-if="message.citations?.length" class="chat__source">
            근거 · {{ sourceText(message.citations) }}
          </p>
          <p v-for="notice in message.notices" :key="notice" class="chat__source">{{ notice }}</p>
          <p v-if="message.aiNotice" class="chat__source chat__ai-notice">{{ message.aiNotice }}</p>
        </div>
      </template>

      <div v-if="chat.pending" class="chat__bubble chat__bubble--ai chat__pending" role="status">
        답변을 준비하고 있습니다
        <span class="chat__dots" aria-hidden="true"><i /><i /><i /></span>
      </div>
    </div>

    <ul v-if="canAsk && !chat.pending" class="chat__suggest" aria-label="추천 질문">
      <li v-for="text in suggestions" :key="text">
        <button type="button" @click="send(text)">{{ text }}</button>
      </li>
    </ul>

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
        답변 중지
      </UiButton>
      <UiButton
        v-else
        type="submit"
        variant="primary"
        class="chat__send"
        :disabled="!canAsk || !draft.trim()"
      >
        보내기
      </UiButton>
    </form>
  </section>
</template>

<style scoped>
.chat {
  display: flex;
  flex-direction: column;
  width: min(560px, calc(100vw - 24px));
  height: min(560px, calc(100dvh - 120px));
  overflow: hidden;
  border: 1px solid var(--ink);
  border-radius: var(--radius-md);
  background: var(--white);
  box-shadow: 0 8px 24px rgb(0 0 0 / 12%);
}

.chat__head {
  display: flex;
  align-items: center;
  gap: 8px;
  padding: 10px 12px 10px 16px;
  border-bottom: 1px solid var(--line);
}

.chat__title {
  font-size: 0.9375rem;
}

.chat__target {
  padding: 10px 16px;
  background: var(--bg);
  font-size: 0.75rem;
}

.chat__target-label,
.chat__target-summary {
  color: var(--sub);
}

.chat__target-title {
  min-width: 0;
  font-size: 0.8125rem;
  font-weight: 700;
  overflow-wrap: anywhere;
}

.chat__disconnect {
  flex: 0 0 auto;
  color: var(--sub);
}

.chat__log {
  display: flex;
  flex: 1;
  flex-direction: column;
  gap: 12px;
  min-height: 0;
  overflow-y: auto;
  padding: 16px;
}

.chat__guide {
  margin: auto;
  color: var(--sub);
  font-size: 0.8125rem;
  text-align: center;
}

.chat__bubble {
  max-width: 330px;
  padding: 10px 12px;
  border: 1px solid var(--border);
  border-radius: var(--radius-md);
  font-size: 0.8125rem;
  overflow-wrap: anywhere;
}

.chat__bubble--user {
  align-self: flex-end;
}

.chat__bubble--ai {
  align-self: flex-start;
  border-color: var(--line);
  background: var(--bg2);
}

/* 답변 중 표시는 대화 맨 아래(입력창 바로 위)에 둔다 */
.chat__pending {
  margin-top: auto;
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
  font-size: 0.8125rem;
}

.chat__failed-text {
  flex: 1 1 160px;
  overflow-wrap: anywhere;
}

.chat__source {
  margin-top: 6px;
  color: var(--sub);
  font-size: 0.75rem;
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

/* 추천 질문: 입력창 바로 위 한 줄, 넘치면 가로로 넘긴다 */
.chat__suggest {
  display: flex;
  flex: 0 0 auto;
  gap: 6px;
  overflow-x: auto;
  padding: 4px 16px 8px;
  list-style: none;
  scrollbar-width: thin;
}

.chat__suggest button {
  padding: 4px 10px;
  border-radius: var(--radius-sm);
  background: var(--accent-soft);
  color: var(--accent-strong);
  font-size: 0.75rem;
  white-space: nowrap;
}

.chat__form {
  display: flex;
  gap: 8px;
  padding: 12px 16px;
  border-top: 1px solid var(--line);
}

.chat__input {
  flex: 1;
  min-width: 0;
  padding: 8px 12px;
  border: 1px solid var(--border);
  border-radius: var(--radius-sm);
  font-size: 0.8125rem;
}

.chat__input::placeholder {
  color: var(--placeholder);
}

.chat__input:disabled {
  background: var(--bg2);
}
</style>
