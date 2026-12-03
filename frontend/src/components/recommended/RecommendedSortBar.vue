<script setup>
import { computed } from 'vue'

import { formatCollectedAt } from '@/utils/dateText'

// FR-MATCH-01.14 맞춤 공고 목록 맨 위 줄: 왼쪽 「N건」·「○시 기준」 알약, 오른쪽 정렬 글자 탭.
// 검색 SearchResultBar·SearchTopBar와 같은 모양이고(다른 ID 코드라 고치지 않는다) 정렬 값·글자만 다르다.
// 주소·API는 모른다: 다른 탭을 누르면 update:sort만 올린다.
const props = defineProps({
  // 지금 정렬: 'score' | 'closeAt' | 'price'
  sort: { type: String, required: true },
  // 맞춤 건수. 없으면(불러오기 전·실패) 건수 글자가 없다.
  totalCount: { type: Number, default: null },
  // 기준 시각(ISO 8601). 없으면 알약이 없다.
  collectedAt: { type: String, default: null },
})
const emit = defineEmits(['update:sort'])

// 탭 이름은 MATCH.md FR-MATCH-01 정한 것 21번
const SORT_TABS = [
  { value: 'score', label: '점수순' },
  { value: 'closeAt', label: '마감순' },
  { value: 'price', label: '금액순' },
]

const countText = computed(() =>
  props.totalCount === null || props.totalCount === undefined
    ? null
    : `${props.totalCount.toLocaleString('ko-KR')}건`,
)
const pillText = computed(() => formatCollectedAt(props.collectedAt))

// 지금 탭을 다시 누르면 이벤트가 없다.
function onSelect(value) {
  if (value !== props.sort) emit('update:sort', value)
}
</script>

<template>
  <div class="d-flex flex-wrap align-center justify-space-between ga-2">
    <div class="d-flex flex-wrap align-center ga-2">
      <p v-if="countText" class="text-body-1 font-weight-bold">{{ countText }}</p>
      <v-chip v-if="pillText" variant="outlined" size="small">{{ pillText }}</v-chip>
    </div>

    <v-tabs
      :model-value="sort"
      aria-label="정렬"
      class="ml-auto"
      density="comfortable"
      color="grey-darken-4"
      hide-slider
      @update:model-value="onSelect"
    >
      <v-tab
        v-for="tab in SORT_TABS"
        :key="tab.value"
        :value="tab.value"
        :class="tab.value === sort ? 'font-weight-bold' : 'text-medium-emphasis'"
        class="text-none"
      >
        {{ tab.label }}
      </v-tab>
    </v-tabs>
  </div>
</template>
