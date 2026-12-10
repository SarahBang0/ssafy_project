<script setup>
import { computed } from 'vue'

import { ddayUrgency, formatDday } from '@/utils/dateText'

// 마감 날수 칩 (BidCard·WatchCard 공통). D-day·D-3 이하는 청록(secondary, 디자인 시안 v2 FR-MYPAGE-01.10), D-4 이상은 검정 옅은 바탕, 「마감」은 회색.
const props = defineProps({
  closeAt: { type: String, default: null },
  // 현재 시각
  now: { type: Date, required: true },
  // 날수 앞에 붙일 글자 (예: 「의견 」)
  prefix: { type: String, default: '' },
})

const dday = computed(() => formatDday(props.closeAt, props.now))

const style = computed(() => {
  const urgency = ddayUrgency(dday.value)
  if (urgency === 'closed') return { color: 'grey', variant: 'tonal' }
  if (urgency === 'urgent') return { color: 'secondary', variant: 'flat' }
  return { color: 'primary', variant: 'tonal' }
})
</script>

<template>
  <v-chip
    v-if="dday"
    data-testid="dday-chip"
    size="x-small"
    label
    class="font-weight-bold"
    :color="style.color"
    :variant="style.variant"
  >
    {{ prefix }}{{ dday }}
  </v-chip>
</template>
