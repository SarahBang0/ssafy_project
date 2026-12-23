<script setup>
import { computed, onBeforeUnmount, ref, watch } from 'vue'

import { getBidSummary, requestBidSummary } from '@/api/bids'
import UiButton from '@/components/ui/UiButton.vue'
import UiSpinner from '@/components/ui/UiSpinner.vue'
import { Sparkle } from '@lucide/vue'

// FR-BID-03.14 공고 3줄 요약 상자 (디자이너 검수 12/08, 시안 377:4808). 자격 검사 판정 상자 오른쪽에 놓인다.
// GET /api/bids/{bidNo}/summary(서버 FR-AI-02.5 #996)를 먼저 부른다. 로그인 없이 본다.
// FR-BID-03.21 3번: 자리를 늘 둔다. 부르는 중이면 3줄 뼈대, 요약이 없거나 요청이 실패하면(서버 없음 404 포함)
// 상자 안에 「요약을 만들지 못했습니다」와 「다시 시도」 한 줄.
// FR-AI-02.9: 조회에 요약이 없으면 만들기(POST, 서버 FR-AI-02.7)를 한 번 부른다. 200이면 바로, 202면 「만드는 중」으로
// 3초마다 조회하고 202를 받은 때부터 60초가 지나도 없으면 실패. 마감·취소 공고(closed)는 만들기를 부르지 않는다.
// 'loading'(조회·만들기 요청 중) | 'making'(202) | 'ready' | 'failed' | 'busy'(429) | 'unavailable'(마감·취소)
const props = defineProps({
  bidNo: { type: String, required: true },
  closed: { type: Boolean, default: false },
})

const POLL_MS = 3000
const GIVE_UP_MS = 60000

const lines = ref([])
const state = ref('loading')
let latest = 0
let pollTimer = null
let giveUpTimer = null

function clearTimers() {
  clearTimeout(pollTimer)
  clearTimeout(giveUpTimer)
  pollTimer = null
  giveUpTimer = null
}

// 새 흐름을 시작한다: 앞 흐름의 타이머를 끄고 앞 요청의 응답은 버리게 순번을 올린다
function begin() {
  clearTimers()
  return ++latest
}

function linesOf(data) {
  const got = data?.summary?.lines
  return Array.isArray(got) ? got.filter((line) => typeof line === 'string' && line.trim()) : []
}

function show(found) {
  lines.value = found
  state.value = 'ready'
}

async function load(bidNo) {
  const seq = begin()
  lines.value = []
  state.value = 'loading'
  let found
  try {
    found = linesOf(await getBidSummary(bidNo))
  } catch {
    if (seq === latest) state.value = 'failed'
    return
  }
  if (seq !== latest) return
  if (found.length) return show(found)
  if (props.closed) {
    state.value = 'unavailable'
    return
  }
  await create(bidNo, seq)
}

async function create(bidNo, current = begin()) {
  const seq = current
  lines.value = []
  state.value = 'loading'
  let result
  try {
    result = await requestBidSummary(bidNo)
  } catch (error) {
    if (seq !== latest) return
    if (error?.status === 409 || error?.code === 'SUMMARY_NOT_AVAILABLE') {
      state.value = 'unavailable'
    } else if (error?.status === 429 || error?.code === 'TOO_MANY_REQUESTS') {
      state.value = 'busy'
    } else {
      state.value = 'failed'
    }
    return
  }
  if (seq !== latest) return
  const found = linesOf(result?.data)
  if (result?.status === 200 && found.length) return show(found)
  if (result?.status === 202) return startMaking(bidNo, seq)
  state.value = 'failed'
}

function startMaking(bidNo, seq) {
  state.value = 'making'
  giveUpTimer = setTimeout(() => {
    if (seq !== latest) return
    latest++ // 아직 오지 않은 조회 응답은 버린다
    clearTimers()
    state.value = 'failed'
  }, GIVE_UP_MS)
  schedulePoll(bidNo, seq)
}

function schedulePoll(bidNo, seq) {
  pollTimer = setTimeout(async () => {
    let found
    try {
      found = linesOf(await getBidSummary(bidNo))
    } catch {
      found = [] // 폴링 중 오류는 아직 없는 것으로 보고 계속한다
    }
    if (seq !== latest) return
    if (found.length) {
      clearTimers()
      return show(found)
    }
    schedulePoll(bidNo, seq)
  }, POLL_MS)
}

// 「다시 시도」: 마감·취소가 아니면 만들기부터, 마감인데 첫 조회가 실패했을 때만 조회부터
function retry() {
  return props.closed ? load(props.bidNo) : create(props.bidNo)
}

watch(() => props.bidNo, load, { immediate: true })
onBeforeUnmount(() => {
  latest++
  clearTimers()
})

const loading = computed(() => state.value === 'loading')
const busy = computed(() => state.value === 'loading' || state.value === 'making')
const failedText = computed(() =>
  state.value === 'busy' ? '요청이 많아 요약을 만들지 못했습니다' : '요약을 만들지 못했습니다',
)

// FR-AI-02.6: 「이름 · 내용」이고 첫 「 · 」 앞이 1~8자(문자 단위)이면 이름만 굵게. 아니면 줄 그대로
const NAME_MAX = 8
const SEPARATOR = ' · '
function splitLine(line) {
  const text = line.trim()
  const at = text.indexOf(SEPARATOR)
  if (at < 0) return { name: '', rest: text }
  const name = text.slice(0, at).trim()
  const rest = text.slice(at + SEPARATOR.length).trim()
  if (!name || !rest || [...name].length > NAME_MAX) return { name: '', rest: text }
  return { name, rest }
}
const parts = computed(() => lines.value.map(splitLine))
</script>

<template>
  <section
    class="bid-ai-summary"
    aria-labelledby="bid-ai-summary-title"
    :aria-busy="busy"
    data-testid="bid-ai-summary"
  >
    <h3 id="bid-ai-summary-title" class="bid-ai-summary__title">
      <v-icon :icon="Sparkle" size="16" aria-hidden="true" />
      3줄 요약
      <span class="bid-ai-summary__ai">AI</span>
    </h3>
    <div v-if="loading" data-testid="bid-ai-summary-skeleton">
      <span class="d-sr-only" role="status">요약을 불러오는 중입니다</span>
      <v-skeleton-loader
        boilerplate
        type="text, text, text"
        color="transparent"
        class="bid-ai-summary__skeleton"
        aria-hidden="true"
      />
    </div>
    <div v-else-if="state === 'making'" data-testid="bid-ai-summary-making">
      <!-- FR-PRESPEC-01.11: 회색 줄 뼈대 대신 도는 아이콘(36) + 문구, 가운데 -->
      <div class="bid-ai-summary__making" role="status">
        <UiSpinner :size="36" />
        <p class="bid-ai-summary__making-text">요약을 만드는 중입니다</p>
      </div>
    </div>
    <div
      v-else-if="state === 'unavailable'"
      class="bid-ai-summary__failed"
      data-testid="bid-ai-summary-unavailable"
    >
      <p class="bid-ai-summary__failed-text">마감되거나 취소된 공고는 요약을 만들지 않습니다</p>
    </div>
    <div
      v-else-if="state === 'failed' || state === 'busy'"
      class="bid-ai-summary__failed"
      data-testid="bid-ai-summary-failed"
    >
      <p class="bid-ai-summary__failed-text">{{ failedText }}</p>
      <UiButton small class="bid-ai-summary__retry" @click="retry">다시 시도</UiButton>
    </div>
    <ol v-else class="bid-ai-summary__lines">
      <li v-for="(part, index) in parts" :key="index" class="bid-ai-summary__line">
        <span class="bid-ai-summary__num ui-num" aria-hidden="true">{{ index + 1 }}</span>
        <span
          ><template v-if="part.name"
            ><strong class="bid-ai-summary__name">{{ part.name }}</strong
            >{{ SEPARATOR }}</template
          >{{ part.rest }}</span
        >
      </li>
    </ol>
  </section>
</template>

<style scoped>
/* AI 상자: 연한 청록 바탕 · 테두리 없음 · 연한 청록 그림자, 모서리 6 (FR-BID-01.38 P1) */
.bid-ai-summary {
  min-width: 0;
  padding: 20px 24px;
  border-radius: var(--radius-md);
  background: var(--teal-50);
  box-shadow: var(--shadow-ai);
}

.bid-ai-summary__title {
  display: flex;
  align-items: center;
  gap: 6px;
  color: var(--ink);
  font-size: var(--fs-verdict);
  font-weight: 700;
  line-height: 1.4;
}

.bid-ai-summary__ai {
  padding: 0 6px;
  border-radius: var(--radius-sm);
  background: var(--white);
  color: var(--sub);
  font-size: var(--fs-chip);
  font-weight: 500;
}

/* 행간: 제목 아래 14 · 줄 높이 1.7 · 항목 사이 8 (FR-BID-01.75) */
.bid-ai-summary__lines {
  margin-top: 14px;
  padding: 0;
  list-style: none;
  font-size: var(--fs-summary);
}

.bid-ai-summary__line {
  display: flex;
  gap: 10px;
  line-height: 1.7;
  word-break: keep-all;
  overflow-wrap: anywhere;
}

.bid-ai-summary__line + .bid-ai-summary__line {
  margin-top: 8px;
}

.bid-ai-summary__skeleton {
  margin-top: 6px;
}

.bid-ai-summary__making {
  display: flex;
  flex-direction: column;
  align-items: center;
  gap: 10px;
  margin-top: 14px;
  padding-bottom: 6px;
}

.bid-ai-summary__making-text {
  margin: 0;
  color: var(--sub);
  font-size: var(--fs-summary);
}

.bid-ai-summary__failed {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  gap: 8px 12px;
  margin-top: 10px;
}

.bid-ai-summary__failed-text {
  margin: 0;
  color: var(--sub);
  font-size: var(--fs-summary);
}

/* FR-BID-01.66 5차-7: 민트 바탕 위라 이 버튼만 흰 바탕 (공용 UiButton은 그대로) */
.bid-ai-summary__retry.ui-btn.v-btn {
  background: var(--white) !important;
}

.bid-ai-summary__retry.ui-btn.v-btn:hover {
  background: var(--teal-100) !important;
}

.bid-ai-summary__name {
  font-weight: 700;
}

.bid-ai-summary__num {
  flex: none;
  color: var(--sub);
}
</style>
