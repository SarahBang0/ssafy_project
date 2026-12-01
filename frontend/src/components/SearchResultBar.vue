<script setup>
import { computed } from 'vue'

// FR-BID-02.11 결과 칸 맨 위: 왼쪽 「검색 결과 N건」 · 오른쪽 정렬 글자 탭.
// 주소·API는 모른다: 다른 탭을 누르면 update:sort만 올린다 (연결은 FR-BID-02.17).
const props = defineProps({
  // 지금 정렬: 'latest' | 'closeAt' | 'price'
  sort: { type: String, required: true },
  // 검색 결과 건수. 없으면(불러오기 전·실패) 건수 글자가 없다.
  totalCount: { type: Number, default: null },
})
const emit = defineEmits(['update:sort'])

// 탭 이름은 BID.md FR-BID-02 정한 것 49번
const SORT_TABS = [
  { value: 'latest', label: '최신 공고순' },
  { value: 'closeAt', label: '마감 임박순' },
  { value: 'price', label: '금액 높은순' },
]

const countText = computed(() =>
  props.totalCount === null || props.totalCount === undefined
    ? null
    : `검색 결과 ${props.totalCount.toLocaleString('ko-KR')}건`,
)

// 지금 탭을 다시 누르면 이벤트가 없다.
function onSelect(value) {
  if (value !== props.sort) emit('update:sort', value)
}
</script>

<template>
  <div class="d-flex flex-wrap align-center justify-space-between ga-2">
    <p v-if="countText" class="text-body-1 font-weight-bold">{{ countText }}</p>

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
