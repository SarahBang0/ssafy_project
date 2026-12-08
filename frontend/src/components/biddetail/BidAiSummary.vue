<script setup>
import { computed, ref, watch } from 'vue'

import { getBidSummary } from '@/api/bids'

// FR-BID-03.14 공고 3줄 요약 상자 (디자이너 검수 12/08, 시안 377:4808). 자격 검사 판정 상자 오른쪽에 놓인다.
// GET /api/bids/{bidNo}/summary(서버 FR-AI-02.5 #996)를 부른다. 로그인 없이 본다.
// summary가 null이거나 줄이 비었거나 요청이 실패하면(서버 없음 404 포함) 아무것도 그리지 않는다. 그러면 판정 상자가 줄을 다 쓴다.
const props = defineProps({
  bidNo: { type: String, required: true },
})

const lines = ref([])
let latest = 0

async function load(bidNo) {
  const seq = ++latest
  lines.value = []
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
}

watch(() => props.bidNo, load, { immediate: true })

const visible = computed(() => lines.value.length > 0)
</script>

<template>
  <section
    v-if="visible"
    class="bid-ai-summary"
    aria-labelledby="bid-ai-summary-title"
    data-testid="bid-ai-summary"
  >
    <h3 id="bid-ai-summary-title" class="bid-ai-summary__title">
      <v-icon icon="mdi-star-four-points" size="14" aria-hidden="true" />
      3줄 요약
      <span class="bid-ai-summary__ai">AI</span>
    </h3>
    <ol class="bid-ai-summary__lines">
      <li v-for="(line, index) in lines" :key="index" class="bid-ai-summary__line">
        <span class="bid-ai-summary__num ui-num" aria-hidden="true">{{ index + 1 }}</span>
        <span>{{ line }}</span>
      </li>
    </ol>
  </section>
</template>

<style scoped>
/* 판정 상자와 같은 미색 상자: 테두리 없음, 모서리 6 (디자이너 검수 FR-BID-06.13) */
.bid-ai-summary {
  min-width: 0;
  padding: 20px 24px;
  border-radius: var(--radius-md);
  background: var(--surface-soft);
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

.bid-ai-summary__num {
  flex: none;
  color: var(--sub);
}
</style>
