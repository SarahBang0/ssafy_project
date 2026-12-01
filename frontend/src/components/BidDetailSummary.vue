<script setup>
import { computed } from 'vue'

import { ddayUrgency, formatDateTime, formatDday } from '@/utils/dateText'
import { formatAmount } from '@/utils/moneyText'

// FR-BID-03.9 공고 상세 4칸. 추정가격·배정예산·입찰마감(D-day)·개찰일시를 그린다.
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

const cells = computed(() => [
  { label: '추정가격', value: formatAmount(props.bid.estimatedPrice), colorClass: null },
  { label: '배정예산', value: formatAmount(props.bid.budgetAmount), colorClass: null },
  { label: '입찰마감', value: deadline.value.text, colorClass: deadline.value.colorClass },
  {
    label: '개찰일시',
    value: formatDateTime(props.bid.openAt, props.now) ?? '미정',
    colorClass: null,
  },
])
</script>

<template>
  <v-row class="bid-detail-summary" dense>
    <v-col v-for="cell in cells" :key="cell.label" cols="6" md="3" class="bid-detail-summary__col">
      <v-sheet color="grey-lighten-4" rounded="lg" class="bid-detail-summary__cell pa-3 h-100">
        <div class="bid-detail-summary__label text-caption text-grey-darken-1">
          {{ cell.label }}
        </div>
        <div
          class="bid-detail-summary__value text-subtitle-1 font-weight-bold"
          :class="cell.colorClass"
        >
          {{ cell.value }}
        </div>
      </v-sheet>
    </v-col>
  </v-row>
</template>

<style scoped>
.bid-detail-summary__col {
  min-width: 0;
}

/* 한글은 띄어쓰기에서 줄을 바꾸고(「마감」이 「마 / 감」으로 갈리지 않게), 너무 긴 덩어리만 아무 데서나 자른다 */
.bid-detail-summary__value {
  word-break: keep-all;
  overflow-wrap: anywhere;
}
</style>
