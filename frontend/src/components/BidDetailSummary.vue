<script setup>
import { computed } from 'vue'

import { ddayUrgency, formatCollectedShort, formatDateTime, formatDday } from '@/utils/dateText'
import { formatAmount } from '@/utils/moneyText'

// FR-BID-03.9 공고 상세 요약 칸.
// FR-BID-03.16 (디자이너 검수 2차, 시안 377:4893): 3칸 × 2줄. 추정가격 · 배정예산 · 입찰 방식(계약방법) /
// 입찰마감(D-day) · 개찰일시 · 기준 시각(수집 시각, 실시간 아님). 시안의 「공고일」은 상세 응답에 공고일 필드가 없어
// 그 자리에 있던 개찰일시를 그대로 둔다.
const props = defineProps({
  bid: { type: Object, required: true },
  // 현재 시각. 화면이 열 때 한 번 정해 내려보낸다 (BID.md FR-BID-03 정한 것 33번).
  now: { type: Date, required: true },
})

const isCanceled = computed(() => props.bid.status === 'CANCELED')

// 입찰마감 칸: 「12/03 (목) 17:00 · D-day」. 취소면 날짜만, 읽을 수 없으면 「마감일 미정」.
const deadline = computed(() => {
  const date = formatDateTime(props.bid.closeAt, props.now)
  if (date === null) return { text: '마감일 미정', colorClass: null }
  if (isCanceled.value) return { text: date, colorClass: null }

  const dday = formatDday(props.bid.closeAt, props.now)
  const urgency = ddayUrgency(dday)
  return {
    text: `${date} · ${dday}`,
    colorClass: urgency === 'urgent' ? 'text-error' : urgency === 'closed' ? 'text-grey' : null,
  }
})

// 「12/04 09:00 수집 · 실시간 아님」. 수집 이력이 없으면 「-」
const collectedText = computed(() => {
  const short = formatCollectedShort(props.bid.collectedAt)
  return short ? `${short} 수집 · 실시간 아님` : '-'
})

const cells = computed(() => [
  { label: '추정가격', value: formatAmount(props.bid.estimatedPrice), colorClass: null },
  { label: '배정예산', value: formatAmount(props.bid.budgetAmount), colorClass: null },
  { label: '입찰 방식', value: props.bid.contractMethod || '-', colorClass: null },
  { label: '입찰마감', value: deadline.value.text, colorClass: deadline.value.colorClass },
  {
    label: '개찰일시',
    value: formatDateTime(props.bid.openAt, props.now) ?? '미정',
    colorClass: null,
  },
  { label: '기준 시각', value: collectedText.value, colorClass: null },
])
</script>

<template>
  <!-- FR-BID-03.13 디자인 시안 v2 B3: 흰 카드 하나에 칸을 나란히(360은 두 칸씩), 칸 사이는 연한 선 -->
  <div class="bid-detail-summary ui-card">
    <div v-for="cell in cells" :key="cell.label" class="bid-detail-summary__cell">
      <div class="bid-detail-summary__label">
        {{ cell.label }}
      </div>
      <!-- 「날짜 · D-1」은 「 · 」에서만 줄을 바꾼다 (360에서 「D-」 / 「1」로 갈리지 않게) -->
      <div class="bid-detail-summary__value ui-num" :class="cell.colorClass">
        <template v-for="(part, index) in cell.value.split(' · ')" :key="index"
          ><template v-if="index"> · </template
          ><span class="bid-detail-summary__part">{{ part }}</span></template
        >
      </div>
    </div>
  </div>
</template>

<style scoped>
.bid-detail-summary {
  display: grid;
  grid-template-columns: repeat(3, minmax(0, 1fr));
  overflow: hidden;
}

.bid-detail-summary__cell {
  min-width: 0;
  padding: 17px 20px;
  border-left: 1px solid var(--line);
}

.bid-detail-summary__cell:nth-child(3n + 1) {
  border-left: 0;
}

.bid-detail-summary__cell:nth-child(n + 4) {
  border-top: 1px solid var(--line);
}

.bid-detail-summary__label {
  font-size: var(--fs-chip);
  color: var(--mute);
}

/* 한글은 띄어쓰기에서 줄을 바꾸고(「마감」이 「마 / 감」으로 갈리지 않게), 너무 긴 덩어리만 아무 데서나 자른다 */
.bid-detail-summary__part {
  display: inline-block;
}

.bid-detail-summary__value {
  margin-top: 4px;
  font-size: var(--fs-body);
  font-weight: 700;
  word-break: keep-all;
  overflow-wrap: anywhere;
}

@media (max-width: 959.98px) {
  .bid-detail-summary {
    grid-template-columns: repeat(2, minmax(0, 1fr));
  }

  .bid-detail-summary__cell:nth-child(3n + 1) {
    border-left: 1px solid var(--line);
  }

  .bid-detail-summary__cell:nth-child(odd) {
    border-left: 0;
  }

  .bid-detail-summary__cell:nth-child(n + 3) {
    border-top: 1px solid var(--line);
  }
}
</style>
