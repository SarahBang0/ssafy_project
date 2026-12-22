<script setup>
// FR-REVIEW-03 리뷰 요약 (기관 상세 오른쪽, 와이어프레임 D5). summary: 07 reviewSummary. 값은 서버가 계산한 것을 쓴다.
// 서버는 합친 분포를 주지 않으므로 막대는 세 항목 분포의 합이다.
// FR-REVIEW-01.11 7 · 9번: 세부 점수 3개는 청록 막대(값 / 5)와 숫자, 요약은 흰 바탕 + 그림자(테두리 없음). 「리뷰 쓰기」는 머리줄에만 있다.
// FR-BID-03.18 3번: 큰 숫자는 화면 계산 대신 서버 averages.overall(REVIEW-03.4)이다. 수가 아니면 「-」.
//   공고 상세 기관 카드의 「리뷰 평균」과 같은 값이라 같은 기관이 두 화면에서 같은 숫자로 보인다.
// FR-REVIEW-04.10 (D-106): 점수는 참가가 확인된 리뷰(verifiedCount)만 센다. 키가 있으면 안내를 보이고,
//   확인된 리뷰가 0개면 분포를 숨긴다. 키가 없으면(서버 머지 전) 예전 화면 그대로다.
import { computed } from 'vue'

import UiInfoNote from '@/components/ui/UiInfoNote.vue'
import UiStars from '@/components/ui/UiStars.vue'
import { RATING_FIELDS } from '@/utils/reviewText'

const props = defineProps({
  summary: { type: Object, required: true },
})

const overall = computed(() => {
  const value = props.summary.averages?.overall
  return Number.isFinite(value) ? value : null
})

const verifiedCount = computed(() => {
  const value = props.summary.verifiedCount
  return Number.isFinite(value) ? value : null
})
const hasVerified = computed(() => verifiedCount.value !== null && verifiedCount.value > 0)
const noVerified = computed(() => verifiedCount.value === 0 && props.summary.reviewCount > 0)
const showBars = computed(() =>
  verifiedCount.value === null ? props.summary.reviewCount > 0 : verifiedCount.value > 0,
)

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

// 세부 점수 막대 너비: 값 / 5. 값이 없으면 빈 막대
const items = computed(() =>
  RATING_FIELDS.map((field) => {
    const value = props.summary.averages?.[field.summaryKey]
    const rate = Number.isFinite(value) ? Math.min(1, Math.max(0, value / 5)) : 0
    return {
      key: field.key,
      label: field.label,
      text: score(value),
      width: `${Math.round(rate * 10000) / 100}%`,
    }
  }),
)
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

    <UiInfoNote v-if="hasVerified" data-testid="review-verified-note">
      점수는 입찰 참가가 확인된 리뷰 {{ verifiedCount.toLocaleString('ko-KR') }}개로 계산했습니다
      (전체 리뷰 {{ summary.reviewCount.toLocaleString('ko-KR') }}개)
    </UiInfoNote>
    <UiInfoNote v-else-if="noVerified" data-testid="review-verified-note">
      아직 입찰 참가가 확인된 리뷰가 없어 점수를 보여 드리지 않습니다
    </UiInfoNote>

    <template v-if="showBars">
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
      <div v-for="item in items" :key="item.key" class="review-summary__item">
        <dt>{{ item.label }}</dt>
        <dd class="ui-num">{{ item.text }}</dd>
        <span class="review-summary__item-track" aria-hidden="true">
          <span class="review-summary__item-fill" :style="{ width: item.width }" />
        </span>
      </div>
    </dl>
  </aside>
</template>

<style scoped>
.review-summary {
  padding: 18px;
  border-radius: var(--radius-md);
  background: var(--white);
  box-shadow: var(--shadow-card);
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
  border-radius: var(--radius-xs);
  background: var(--accent-soft);
}

.review-summary__fill {
  display: block;
  height: 100%;
  border-radius: var(--radius-xs);
  background: var(--accent);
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

.review-summary__item {
  display: grid;
  grid-template-columns: minmax(0, 1fr) auto;
  align-items: center;
  column-gap: 8px;
  padding: 4px 0;
  line-height: 1.8;
}

.review-summary__item dd {
  margin: 0;
  font-weight: 700;
}

/* 값 / 5 길이의 청록 막대, 바탕은 옅은 청록 */
.review-summary__item-track {
  grid-column: 1 / -1;
  height: 6px;
  overflow: hidden;
  border-radius: var(--radius-xs);
  background: var(--accent-soft);
}

.review-summary__item-fill {
  display: block;
  height: 100%;
  border-radius: var(--radius-xs);
  background: var(--accent);
}
</style>
