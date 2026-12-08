<script setup>
// D-day 칩 (새 화면용). D-3 이내(D-day 포함)는 --accent, 그 외 남은 날은 --ink, 지났으면 「마감」 테두리.
import { computed } from 'vue'

import UiChip from '@/components/ui/UiChip.vue'
import { ddayUrgency, formatDday } from '@/utils/dateText'

const props = defineProps({
  closeAt: { type: String, default: null },
  now: { type: Date, required: true },
  prefix: { type: String, default: '' },
})

const dday = computed(() => formatDday(props.closeAt, props.now))
const tone = computed(() => {
  const urgency = ddayUrgency(dday.value)
  if (urgency === 'closed') return 'line'
  return urgency === 'urgent' ? 'accent' : 'ink'
})
</script>

<template>
  <UiChip v-if="dday" :tone="tone">{{ prefix }}{{ dday }}</UiChip>
</template>
