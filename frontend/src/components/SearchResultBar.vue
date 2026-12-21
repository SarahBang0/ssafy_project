<script setup>
import { computed } from 'vue'

import UiSelect from '@/components/ui/UiSelect.vue'

// FR-BID-02.11 결과 칸 맨 위: 왼쪽 「검색 결과 N건」 · 오른쪽 정렬.
// FR-BID-02.22: 정렬은 목록 오른쪽 위 고르기 「최신순 ▾」 (확정 시안 공통 규칙, D-94 4절).
// 주소·API는 모른다: 다른 탭을 누르면 update:sort만 올린다 (연결은 FR-BID-02.17).
const props = defineProps({
  // 지금 정렬: 'latest' | 'closeAt' | 'price'
  sort: { type: String, required: true },
  // 검색 결과 건수. 없으면(불러오기 전·실패) 건수 글자가 없다.
  totalCount: { type: Number, default: null },
})
const emit = defineEmits(['update:sort'])

// 이름은 BID.md FR-BID-02.22 (옛 탭 이름은 정한 것 49번)
const SORT_OPTIONS = [
  { value: 'latest', label: '최신순' },
  { value: 'closeAt', label: '마감 임박순' },
  { value: 'price', label: '금액 높은순' },
]

const countText = computed(() =>
  props.totalCount === null || props.totalCount === undefined
    ? null
    : `검색 결과 ${props.totalCount.toLocaleString('ko-KR')}건`,
)

// 지금 정렬을 다시 고르면 이벤트가 없다.
function onSelect(value) {
  if (value !== props.sort) emit('update:sort', value)
}
</script>

<template>
  <div class="d-flex flex-wrap align-center justify-space-between ga-2">
    <p v-if="countText" class="search-result-bar__count ui-num">
      검색 결과 <strong>{{ countText.replace('검색 결과 ', '') }}</strong>
    </p>
    <span v-else />
    <UiSelect
      variant="outlined"
      :model-value="sort"
      :options="SORT_OPTIONS"
      @update:model-value="onSelect"
    />
  </div>
</template>

<style scoped>
/* 디자인 시안 v2 목록 머리 377:4209 (FR-BID-02.23): 「검색 결과 n건」 본문 크기 */
.search-result-bar__count {
  font-size: var(--fs-body);
  color: var(--ink);
}
</style>
