<script setup>
import { computed, onMounted, ref } from 'vue'

import { getWatches } from '@/api/watches'
import UiButton from '@/components/ui/UiButton.vue'
import { useAuthStore } from '@/stores/auth'
import { useChatStore } from '@/stores/chat'
import { bidChatTarget, preSpecChatTarget } from '@/utils/chatTarget'

// FR-AI-01.14 로그인 메인 「AI에게 묻기」 상자.
// 찜한 공고·사전규격 하나를 골라 질문하면 오른쪽 아래 챗봇 창(FR-AI-01.13)을 그 대상으로 열고 질문을 넘긴다.
// 답은 창에서만 그린다 (D-92). 서버는 대상 하나에 대한 질문만 받아, 제안 질문도 사업 하나에 답할 수 있는 것만 둔다.
const WATCH_SIZE = 20
const QUESTION_MAX = 500
const SUGGESTIONS = [
  '사업 내용을 요약해 주십시오',
  '참가 자격 조건이 있습니까',
  '준비할 서류가 무엇입니까',
]
const KIND = { BID: '공고', PRE_SPEC: '사전규격' }

const auth = useAuthStore()
const chat = useChatStore()

const status = ref('loading') // loading · ready · error
const options = ref([])
const selectedKey = ref('')
const draft = ref('')
const notice = ref('')

const greeting = computed(() => {
  const name = auth.member?.name
  return name ? `${name} 님, 무엇을 도와 드릴까요?` : '무엇을 도와 드릴까요?'
})
const selected = computed(() => options.value.find((o) => o.key === selectedKey.value) ?? null)
const canType = computed(() => status.value === 'ready' && options.value.length > 0)

function toOption(item) {
  const now = new Date()
  if (item?.targetType === 'BID' && item.bid) {
    return { key: `BID:${item.bid.bidNoticeNo}`, kind: 'BID', target: bidChatTarget(item.bid, now) }
  }
  if (item?.targetType === 'PRE_SPEC' && item.preSpec) {
    return {
      key: `PRE_SPEC:${item.preSpec.preSpecNo}`,
      kind: 'PRE_SPEC',
      target: preSpecChatTarget(item.preSpec, now),
    }
  }
  return null
}

async function load() {
  status.value = 'loading'
  try {
    const page = await getWatches({ size: WATCH_SIZE })
    options.value = (page?.items ?? []).map(toOption).filter(Boolean)
    if (!options.value.some((o) => o.key === selectedKey.value)) selectedKey.value = ''
    status.value = 'ready'
  } catch {
    status.value = 'error'
  }
}

onMounted(load)

function onSelect(event) {
  selectedKey.value = event.target.value
  notice.value = ''
}

// 질문을 창으로 넘긴다. 고른 사업이 없으면 요청 없이 안내만 한다.
function send(text) {
  const question = text.trim()
  if (!canType.value || !question) return
  if (!selected.value) {
    notice.value = '물어볼 사업을 골라 주십시오'
    return
  }
  notice.value = ''
  chat.showWith(selected.value.target)
  if (chat.pending) return // 같은 사업의 앞 질문을 기다리는 중이면 창이 그 상태를 보인다
  chat.ask(question)
  if (text === draft.value) draft.value = ''
}

// 한글 조합 중 Enter는 글자를 확정하는 키라 보내지 않는다
function onEnter(event) {
  if (event.isComposing || event.keyCode === 229) return
  send(draft.value)
}

// 「크게 보기」: 고른 사업이 있으면 그 대상으로, 없으면 그냥 창을 연다
function openLarge() {
  if (selected.value) chat.showWith(selected.value.target)
  else chat.show()
}
</script>

<template>
  <section class="home-ai" aria-labelledby="home-ai-title" data-testid="home-ai">
    <header class="home-ai__head">
      <h2 id="home-ai-title" class="home-ai__title">
        <v-icon icon="mdi-creation" size="18" aria-hidden="true" />
        입찰떡 AI
      </h2>
      <UiButton variant="text" small @click="openLarge">크게 보기</UiButton>
    </header>

    <div class="home-ai__body">
      <div class="home-ai__bubble">
        <p class="home-ai__bubble-title">{{ greeting }}</p>
        <p class="home-ai__bubble-text">
          찜한 공고·사전규격을 골라 물어보십시오. 답은 오른쪽 아래 창에서 드립니다
        </p>
      </div>

      <p v-if="status === 'loading'" class="home-ai__state" role="status">
        찜한 사업을 불러오는 중입니다
      </p>
      <div v-else-if="status === 'error'" class="home-ai__state" role="alert">
        <p class="home-ai__state-text">찜한 사업을 불러오지 못했습니다</p>
        <UiButton small @click="load">다시 시도</UiButton>
      </div>
      <div v-else-if="options.length === 0" class="home-ai__state" data-testid="home-ai-empty">
        <p class="home-ai__state-text">
          찜한 사업이 없습니다. 공고를 찜하면 여기서 바로 물어볼 수 있습니다
        </p>
        <UiButton small to="/bids">공고 검색</UiButton>
      </div>
      <label v-else class="home-ai__pick">
        <span class="home-ai__label">물어볼 사업</span>
        <select
          class="home-ai__select"
          :value="selectedKey"
          data-testid="home-ai-select"
          @change="onSelect"
        >
          <option value="">사업을 골라 주십시오</option>
          <option v-for="option in options" :key="option.key" :value="option.key">
            [{{ KIND[option.kind] }}] {{ option.target.title }}
          </option>
        </select>
      </label>
    </div>

    <div class="home-ai__suggestions">
      <button
        v-for="text in SUGGESTIONS"
        :key="text"
        type="button"
        class="home-ai__suggestion"
        :disabled="!canType"
        @click="send(text)"
      >
        {{ text }}
      </button>
    </div>

    <p v-if="notice" class="home-ai__notice" role="alert">{{ notice }}</p>

    <form class="home-ai__form" @submit.prevent="send(draft)">
      <input
        v-model="draft"
        class="home-ai__input"
        type="text"
        :maxlength="QUESTION_MAX"
        :disabled="!canType"
        placeholder="공고에 대해 물어보십시오"
        aria-label="AI에게 물을 질문"
        @keydown.enter.prevent="onEnter"
      />
      <UiButton variant="primary" :disabled="!canType" aria-label="보내기" @click="send(draft)">
        <v-icon icon="mdi-send" size="18" aria-hidden="true" />
      </UiButton>
    </form>
  </section>
</template>

<style scoped>
.home-ai {
  display: flex;
  flex-direction: column;
  min-width: 0;
  border: 1px solid var(--border);
  border-radius: var(--radius-md);
  background: var(--white);
}

.home-ai__head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 8px;
  padding: 10px 12px 10px 16px;
  border-bottom: 1px solid var(--line);
}

.home-ai__title {
  display: flex;
  align-items: center;
  gap: 6px;
  margin: 0;
  color: var(--ink);
  font-size: 15px;
  font-weight: 700;
}

.home-ai__body {
  display: flex;
  flex-direction: column;
  gap: 12px;
  min-height: 180px;
  padding: 16px;
}

.home-ai__bubble {
  max-width: 100%;
  padding: 10px 12px;
  border-radius: var(--radius-md);
  background: var(--bg);
}

.home-ai__bubble-title {
  margin: 0 0 4px;
  color: var(--ink);
  font-size: 14px;
  font-weight: 700;
  overflow-wrap: anywhere;
}

.home-ai__bubble-text,
.home-ai__state-text,
.home-ai__state {
  margin: 0;
  color: var(--sub);
  font-size: 13px;
  overflow-wrap: anywhere;
}

.home-ai__state {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  gap: 8px;
}

.home-ai__pick {
  display: flex;
  flex-direction: column;
  gap: 6px;
  min-width: 0;
}

.home-ai__label {
  color: var(--ink);
  font-size: 13px;
  font-weight: 700;
}

.home-ai__select {
  width: 100%;
  min-width: 0;
  height: 40px;
  padding: 0 10px;
  border: 1px solid var(--border);
  border-radius: var(--radius-sm);
  background: var(--white);
  color: var(--ink);
  font-size: 14px;
  text-overflow: ellipsis;
}

.home-ai__suggestions {
  display: flex;
  flex-wrap: wrap;
  gap: 6px;
  padding: 0 16px 12px;
}

.home-ai__suggestion {
  max-width: 100%;
  padding: 6px 10px;
  border-radius: var(--radius-sm);
  background: var(--accent-soft);
  color: var(--accent-strong);
  font-size: 13px;
  text-align: left;
  overflow-wrap: anywhere;
}

.home-ai__suggestion:disabled {
  background: var(--bg2);
  color: var(--mute);
  cursor: not-allowed;
}

.home-ai__notice {
  margin: 0;
  padding: 0 16px 8px;
  color: var(--danger);
  font-size: 13px;
}

.home-ai__form {
  display: flex;
  gap: 8px;
  padding: 12px 16px;
  border-top: 1px solid var(--line);
}

.home-ai__input {
  flex: 1;
  min-width: 0;
  height: 40px;
  padding: 0 12px;
  border: 1px solid var(--border);
  border-radius: var(--radius-sm);
  color: var(--ink);
  font-size: 14px;
}

.home-ai__input::placeholder {
  color: var(--placeholder);
}

.home-ai__input:disabled {
  background: var(--bg2);
}

@media (max-width: 599.98px) {
  .home-ai__form {
    flex-direction: column;
  }
}
</style>
