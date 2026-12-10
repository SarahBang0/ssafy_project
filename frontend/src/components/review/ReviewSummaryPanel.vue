<script setup>
// FR-REVIEW-03 리뷰 요약 (기관 상세 오른쪽, 와이어프레임 D5). summary: 07 reviewSummary. 값은 서버가 계산한 것을 쓴다.
// 서버는 합친 분포를 주지 않으므로 막대는 세 항목 분포의 합이다.
// FR-BID-03.18 3번: 큰 숫자는 화면 계산 대신 서버 averages.overall(REVIEW-03.4)이다. 수가 아니면 「-」.
//   공고 상세 기관 카드의 「리뷰 평균」과 같은 값이라 같은 기관이 두 화면에서 같은 숫자로 보인다.
import { computed } from 'vue'

import UiButton from '@/components/ui/UiButton.vue'
import UiStars from '@/components/ui/UiStars.vue'
import { RATING_FIELDS } from '@/utils/reviewText'

const props = defineProps({
  summary: { type: Object, required: true },
})
defineEmits(['write'])

const overall = computed(() => {
  const value = props.summary.averages?.overall
  return Number.isFinite(value) ? value : null
})

const bars = computed(() => {
  const counts = [5, 4, 3, 2, 1].map((point) => ({
    point,
    count: RATING_FIELDS.reduce(
      (sum, field) => sum + (props.summary.distributions?.[field.summaryKey]?.[point] ?? 0),
      0,
    ),
  }))
  const max = Math.max(...counts.map((bar) => bar.count), 1)
  return counts.map((bar) => ({ ...bar, width: `${(bar.count / max) * 100}%` }))
})

const score = (value) => (value === null || value === undefined ? '-' : value.toFixed(1))
</script>

<template>
  <aside class="review-summary" aria-label="리뷰 요약">
    <h2 class="review-summary__title">리뷰 요약</h2>
    <div class="d-flex align-center ga-3 my-2">
      <strong class="review-summary__overall">{{ score(overall) }}</strong>
      <div>
        <UiStars :value="overall" />
        <p class="text-caption ui-sub">리뷰 {{ summary.reviewCount.toLocaleString('ko-KR') }}</p>
      </div>
    </div>

    <template v-if="summary.reviewCount > 0">
      <ul class="review-summary__bars" aria-label="별점 분포">
        <li v-for="bar in bars" :key="bar.point">
          <span class="review-summary__point">{{ bar.point }}점</span>
          <span class="review-summary__track" aria-hidden="true">
            <span class="review-summary__fill" :style="{ width: bar.width }" />
          </span>
          <span class="review-summary__count">{{ bar.count }}</span>
        </li>
      </ul>
      <p class="text-caption ui-mute mt-1">세 항목의 별점을 모두 더한 분포입니다</p>
    </template>

    <dl class="review-summary__items">
      <div v-for="field in RATING_FIELDS" :key="field.key">
        <dt>{{ field.label }}</dt>
        <dd>{{ score(summary.averages?.[field.summaryKey]) }}</dd>
      </div>
    </dl>

    <UiButton block class="mt-3" @click="$emit('write')">
      <v-icon icon="mdi-pencil-outline" size="16" class="mr-1" aria-hidden="true" />리뷰 쓰기
    </UiButton>
    <p class="text-caption ui-sub mt-3">
      이 기관과 일해 본 경험을 남겨 주십시오. 리뷰는 기관마다 1개를 쓸 수 있습니다.
    </p>
  </aside>
</template>

<style scoped>
.review-summary {
  padding: 18px;
  border: 1px solid var(--border);
  border-radius: var(--radius-md);
}

.review-summary__title {
  font-size: var(--fs-small);
}

.review-summary__overall {
  font-size: var(--fs-score);
}

.review-summary__bars {
  list-style: none;
  padding: 0;
}

.review-summary__bars li {
  display: flex;
  align-items: center;
  gap: 8px;
  color: var(--sub);
  font-size: var(--fs-chip);
  line-height: 2;
}

.review-summary__track {
  flex: 1;
  height: 6px;
  overflow: hidden;
  border-radius: var(--radius-sm);
  background: var(--line);
}

.review-summary__fill {
  display: block;
  height: 100%;
  background: var(--ink);
}

.review-summary__count {
  min-width: 2ch;
}

.review-summary__items {
  margin: 12px 0 0;
  padding-top: 8px;
  border-top: 1px solid var(--line);
  font-size: var(--fs-meta);
}

.review-summary__items div {
  display: flex;
  justify-content: space-between;
  line-height: 2;
}

.review-summary__items dd {
  margin: 0;
  font-weight: 700;
}
</style>
