<script setup>
import { computed, ref, watch } from 'vue'

import { getBidSummary } from '@/api/bids'
import UiButton from '@/components/ui/UiButton.vue'

// FR-BID-03.14 공고 3줄 요약 상자 (디자이너 검수 12/08, 시안 377:4808). 자격 검사 판정 상자 오른쪽에 놓인다.
// GET /api/bids/{bidNo}/summary(서버 FR-AI-02.5 #996)를 부른다. 로그인 없이 본다.
// FR-BID-03.21 3번: 자리를 늘 둔다. 부르는 중이면 3줄 뼈대, summary가 null이거나 줄이 비었거나 요청이 실패하면(서버 없음 404 포함)
// 상자 안에 「요약을 만들지 못했습니다」와 「다시 시도」 한 줄 (null은 「만드는 중」과 「만들 수 없음」을 가르지 않는다).
const props = defineProps({
  bidNo: { type: String, required: true },
})

const lines = ref([])
const loading = ref(true)
let latest = 0

async function load(bidNo) {
  const seq = ++latest
  lines.value = []
  loading.value = true
  try {
    const data = await getBidSummary(bidNo)
    if (seq !== latest) return
    const got = data?.summary?.lines
    lines.value = Array.isArray(got)
      ? got.filter((line) => typeof line === 'string' && line.trim())
      : []
  } catch {
    if (seq === latest) lines.value = []
  }
  if (seq === latest) loading.value = false
}

watch(() => props.bidNo, load, { immediate: true })

const failed = computed(() => !loading.value && lines.value.length === 0)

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
    :aria-busy="loading"
    data-testid="bid-ai-summary"
  >
    <h3 id="bid-ai-summary-title" class="bid-ai-summary__title">
      <v-icon icon="mdi-star-four-points" size="14" aria-hidden="true" />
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
    <div v-else-if="failed" class="bid-ai-summary__failed" data-testid="bid-ai-summary-failed">
      <p class="bid-ai-summary__failed-text">요약을 만들지 못했습니다</p>
      <UiButton small class="bid-ai-summary__retry" @click="load(props.bidNo)">다시 시도</UiButton>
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

.bid-ai-summary__lines {
  margin-top: 10px;
  padding: 0;
  list-style: none;
  font-size: var(--fs-summary);
}

.bid-ai-summary__line {
  display: flex;
  gap: 10px;
  line-height: 1.6;
  word-break: keep-all;
  overflow-wrap: anywhere;
}

.bid-ai-summary__line + .bid-ai-summary__line {
  margin-top: 4px;
}

.bid-ai-summary__skeleton {
  margin-top: 6px;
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

.bid-ai-summary__name {
  font-weight: 700;
}

.bid-ai-summary__num {
  flex: none;
  color: var(--sub);
}
</style>
