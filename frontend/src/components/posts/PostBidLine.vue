<script setup>
// 「관련 공고」의 공고 한 줄 (FR-BOARD-03.4 · 03.9): 「마감」 칩 + 제목 + 「수요기관 · 금액 · 마감」.
// 검색 결과와 찜한 공고 창이 같이 쓴다. 버튼 안에도 들어가므로 span으로만 그린다.
import { computed } from 'vue'

import UiChip from '@/components/ui/UiChip.vue'
import { bidLineParts, isClosedBid } from '@/utils/bidPickText'

const props = defineProps({
  bid: { type: Object, required: true },
  now: { type: Date, required: true },
})

const parts = computed(() => bidLineParts(props.bid, props.now))
</script>

<template>
  <span class="post-bid-picker__option-head">
    <UiChip v-if="isClosedBid(bid.closeAt, now)" tone="mute">마감</UiChip>
    <span class="post-bid-picker__title">{{ bid.title }}</span>
  </span>
  <span v-if="parts.length" class="post-bid-picker__meta">
    <template v-for="(part, index) in parts" :key="index"
      ><span v-if="index > 0" class="post-bid-picker__dot" aria-hidden="true">·</span
      ><span>{{ part }}</span></template
    >
  </span>
</template>

<style scoped>
.post-bid-picker__option-head {
  display: flex;
  align-items: center;
  gap: 6px;
  min-width: 0;
}

.post-bid-picker__title {
  min-width: 0;
  overflow: hidden;
  font-size: var(--fs-small);
  font-weight: 700;
  color: var(--ink);
  text-overflow: ellipsis;
  white-space: nowrap;
}

.post-bid-picker__meta {
  display: flex;
  flex-wrap: wrap;
  column-gap: 6px;
  margin-top: 2px;
  font-size: var(--fs-meta);
  color: var(--sub);
}

.post-bid-picker__dot {
  color: var(--placeholder);
}
</style>
