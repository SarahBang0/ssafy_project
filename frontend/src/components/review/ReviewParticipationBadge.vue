<script setup>
// FR-REVIEW-04.9 리뷰 카드 배지 「입찰 참가 · 공고명 (외 n건)」. 서버가 participation(확인됨이면
// { bidNo, bidTitle, otherCount }, 아니면 null)을 내리면 그릴 뿐이고, 없거나 null이면 아무것도 그리지 않는다.
// 긴 공고명은 한 줄에서 말줄임(…)하고 「외 n건」은 말줄임에 가려지지 않는다. 전체 문구는 title로 보인다.
import { computed } from 'vue'

import UiChip from '@/components/ui/UiChip.vue'
import { Check } from '@lucide/vue'

const props = defineProps({
  participation: { type: Object, default: null },
})

const more = computed(() => {
  const count = props.participation?.otherCount
  return count > 0 ? `외 ${count}건` : ''
})
const fullText = computed(() =>
  props.participation
    ? `입찰 참가 · ${props.participation.bidTitle}${more.value ? ` ${more.value}` : ''}`
    : '',
)
</script>

<template>
  <UiChip v-if="participation" tone="ok" class="participation-badge" :title="fullText">
    <v-icon :icon="Check" size="16" aria-hidden="true" class="participation-badge__icon" />
    <span class="participation-badge__title">입찰 참가 · {{ participation.bidTitle }}</span>
    <span v-if="more" class="participation-badge__more">{{ more }}</span>
  </UiChip>
</template>

<style scoped>
/* UiChip은 줄바꿈 없는 한 줄 칩이라, 긴 공고명이 칸을 넘지 않게 칩 폭을 칸에 맞추고 공고명만 말줄임한다.
   FR-REVIEW-04.13: 이 배지만 테두리 선을 없앤다. 색만 투명하게 해 1px 자리(크기)는 그대로 둔다 */
.participation-badge.ui-chip {
  max-width: 100%;
  min-width: 0;
  border-color: transparent;
}

.participation-badge__icon {
  flex: none;
}

.participation-badge__title {
  min-width: 0;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.participation-badge__more {
  flex: none;
}
</style>
