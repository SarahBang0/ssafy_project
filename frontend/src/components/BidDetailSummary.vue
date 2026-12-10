<script setup>
import { computed } from 'vue'

import { ddayUrgency, formatCollectedShort, formatDateTime, formatDday } from '@/utils/dateText'
import { formatAmount } from '@/utils/moneyText'

// FR-BID-03.9 공고 상세 요약 칸.
// FR-BID-03.16 (디자이너 검수 2차, 시안 377:4893): 3칸 × 2줄. 추정가격 · 배정예산 · 입찰 방식(계약방법) /
// 입찰마감(D-day) · 개찰일시 · 기준 시각(수집 시각, 실시간 아님).
// FR-BID-03.18: 시안 자리(둘째 줄 첫 칸)에 공고일(noticedAt, 서버 BID-03.17)을 더한다. 형식은 다른 날짜 칸과 같은
// formatDateTime이고, null이거나 읽을 수 없으면 그 칸을 그리지 않는다(지금의 6칸 그대로).
// 7칸이면 마지막 기준 시각이 줄에 혼자 남으므로 그 줄을 다 쓴다 (CSS :last-child).
// 서버 BID-03.17(#1194) 응답으로 확인함 (+09:00, 12/10 로컬 서버).
// FR-BID-03.19 6번 (배포 검수 46, A안): 위에 입찰 방식 칩, 금액(추정가격 · 배정예산) 크게 한 줄, 그 줄 오른쪽 끝에 기준 시각(아래 끝 맞춤),
// 아래에 일정(공고일 · 입찰마감 · 개찰일시) 한 줄. 칸 순서(DOM · 읽는 순서)는 그대로 두고 자리만 grid-area로 옮긴다.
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

const noticedText = computed(() => formatDateTime(props.bid.noticedAt, props.now))

const cells = computed(() => [
  {
    key: 'price',
    label: '추정가격',
    value: formatAmount(props.bid.estimatedPrice),
    colorClass: null,
  },
  {
    key: 'budget',
    label: '배정예산',
    value: formatAmount(props.bid.budgetAmount),
    colorClass: null,
  },
  { key: 'method', label: '입찰 방식', value: props.bid.contractMethod || '-', colorClass: null },
  ...(noticedText.value
    ? [{ key: 'noticed', label: '공고일', value: noticedText.value, colorClass: null }]
    : []),
  {
    key: 'close',
    label: '입찰마감',
    value: deadline.value.text,
    colorClass: deadline.value.colorClass,
  },
  {
    key: 'open',
    label: '개찰일시',
    value: formatDateTime(props.bid.openAt, props.now) ?? '미정',
    colorClass: null,
  },
  { key: 'collected', label: '기준 시각', value: collectedText.value, colorClass: null },
])
</script>

<template>
  <!-- FR-BID-03.19 6번 A안: 흰 카드 하나. 입찰 방식 칩 / 금액 두 칸(크게) · 기준 시각 / 일정 칸 -->
  <div
    class="bid-detail-summary ui-card"
    :class="{ 'bid-detail-summary--noticed': Boolean(noticedText) }"
  >
    <div
      v-for="cell in cells"
      :key="cell.label"
      class="bid-detail-summary__cell"
      :class="`bid-detail-summary__cell--${cell.key}`"
    >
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
/* 6칸 격자: 1줄 입찰 방식 칩, 2줄 추정가격 · 배정예산(각 2칸) · 기준 시각(오른쪽 2칸), 3줄 일정(공고일 · 입찰마감 · 개찰일시 각 2칸,
   공고일이 없으면 입찰마감 · 개찰일시 각 3칸) */
.bid-detail-summary {
  display: grid;
  grid-template-columns: repeat(6, minmax(0, 1fr));
  grid-template-areas:
    'method method method method method method'
    'price price budget budget collected collected'
    'close close close open open open';
  padding: 20px 24px 0;
}

.bid-detail-summary--noticed {
  grid-template-areas:
    'method method method method method method'
    'price price budget budget collected collected'
    'noticed noticed close close open open';
}

.bid-detail-summary__cell {
  min-width: 0;
}

.bid-detail-summary__cell--price {
  grid-area: price;
}

.bid-detail-summary__cell--budget {
  grid-area: budget;
}

.bid-detail-summary__cell--method {
  grid-area: method;
}

.bid-detail-summary__cell--noticed {
  grid-area: noticed;
}

.bid-detail-summary__cell--close {
  grid-area: close;
}

.bid-detail-summary__cell--open {
  grid-area: open;
}

.bid-detail-summary__cell--collected {
  grid-area: collected;
}

/* 입찰 방식: 「입찰 방식 일반경쟁」 칩 하나 */
.bid-detail-summary__cell--method {
  display: inline-flex;
  justify-self: start;
  align-items: baseline;
  gap: 8px;
  margin-bottom: 16px;
  padding: 4px 10px;
  border-radius: var(--radius-sm);
  background: var(--teal-50);
}

.bid-detail-summary__cell--method .bid-detail-summary__value {
  margin-top: 0;
  font-size: var(--fs-small);
  color: var(--accent-deep);
}

/* 금액: 크게 */
.bid-detail-summary__cell--price,
.bid-detail-summary__cell--budget {
  padding-bottom: 18px;
}

.bid-detail-summary__cell--price .bid-detail-summary__value,
.bid-detail-summary__cell--budget .bid-detail-summary__value {
  font-size: var(--fs-page-title);
  line-height: 1.3;
}

/* 기준 시각: 금액 줄 오른쪽 끝, 아래 끝을 금액과 맞춘다. 작은 연한 글자 한 줄 */
.bid-detail-summary__cell--collected {
  display: flex;
  flex-wrap: wrap;
  justify-content: flex-end;
  align-items: baseline;
  align-self: end;
  gap: 0 6px;
  padding-bottom: 22px;
  text-align: right;
}

.bid-detail-summary__cell--collected .bid-detail-summary__value {
  margin-top: 0;
  font-size: var(--fs-meta);
  font-weight: 500;
  color: var(--sub);
}

/* 일정: 한 줄, 칸 사이 연한 선 */
.bid-detail-summary__cell--noticed,
.bid-detail-summary__cell--close,
.bid-detail-summary__cell--open {
  padding: 16px 20px 18px;
  border-top: 1px solid var(--line);
  border-left: 1px solid var(--line);
}

.bid-detail-summary--noticed .bid-detail-summary__cell--noticed,
.bid-detail-summary:not(.bid-detail-summary--noticed) .bid-detail-summary__cell--close {
  padding-left: 0;
  border-left: 0;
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

/* 600 미만: 금액은 위아래로, 기준 시각은 금액 아래 왼쪽, 일정은 한 칸씩 */
@media (max-width: 599.98px) {
  .bid-detail-summary,
  .bid-detail-summary--noticed {
    grid-template-columns: minmax(0, 1fr);
    grid-template-areas:
      'method'
      'price'
      'budget'
      'collected'
      'noticed'
      'close'
      'open';
    padding: 16px 16px 0;
  }

  .bid-detail-summary__cell--price,
  .bid-detail-summary__cell--budget {
    padding-bottom: 10px;
  }

  .bid-detail-summary__cell--collected {
    justify-content: flex-start;
    padding-bottom: 14px;
    text-align: left;
  }

  .bid-detail-summary__cell--noticed,
  .bid-detail-summary__cell--close,
  .bid-detail-summary__cell--open,
  .bid-detail-summary--noticed .bid-detail-summary__cell--noticed,
  .bid-detail-summary:not(.bid-detail-summary--noticed) .bid-detail-summary__cell--close {
    padding: 12px 0;
    border-left: 0;
  }
}
</style>
