<script setup>
// FR-AI-01 챗봇 창 560×560 (와이어프레임 A3·A4). 좁은 화면에서는 화면 크기에 맞춘다.
// 위: 제목·대화 종료·닫기 → 연결한 대상 → 대화 → 추천 질문 한 줄(가로 스크롤) → 입력.
// 숫자(금액·마감)는 대상 요약에 서버 값을 그대로 쓰고, AI 답은 설명만 한다.
import { computed, nextTick, ref, watch } from 'vue'
import { useRoute } from 'vue-router'

import ChatAnswer from '@/components/chat/ChatAnswer.vue'
import UiButton from '@/components/ui/UiButton.vue'
import { useAuthStore } from '@/stores/auth'
import { useChatStore } from '@/stores/chat'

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
        <v-icon icon="mdi-send" size="16" class="mr-1" aria-hidden="true" />
        답변 중지
      </UiButton>
      <UiButton
        v-else
        type="submit"
        variant="primary"
        class="chat__send"
        :disabled="!canAsk || !draft.trim()"
      >
        <v-icon icon="mdi-send" size="16" class="mr-1" aria-hidden="true" />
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
.chat__suggest {
  display: flex;
  flex: 0 0 auto;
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
  /* FR-BID-02.31 2번: G2 입력 칸 모양. 바탕 --bg · 테두리 없음 · 모서리 6, 초점이면 브라우저 테두리 대신 청록 1px */
  border: 1px solid transparent;
  border-radius: var(--radius-md);
  background: var(--bg);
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
