<script setup>
import { computed } from 'vue'

import UiSelect from '@/components/ui/UiSelect.vue'

// FR-MATCH-01.14 맞춤 공고 목록 맨 위 줄: 왼쪽 「N건」, 오른쪽 정렬. 기준 시각은 LNB 아래 상자로 옮겼다 (FR-MYPAGE-01.11).
// FR-MATCH-01.26: 정렬은 고르기 「점수순 ▾」 (확정 시안 공통 규칙, D-94 4절). 「점수순」 이름은 「일치 많은순」으로 바꿨다 (FR-BID-01.64 바뀜 3).
// 검색 SearchResultBar·SearchTopBar와 같은 모양이고(다른 ID 코드라 고치지 않는다) 정렬 값·글자만 다르다.
// 주소·API는 모른다: 다른 탭을 누르면 update:sort만 올린다.
const props = defineProps({
  // 지금 정렬: 'score' | 'closeAt' | 'price'
  sort: { type: String, required: true },
  // 맞춤 건수. 없으면(불러오기 전·실패) 건수 글자가 없다.
  totalCount: { type: Number, default: null },
})
const emit = defineEmits(['update:sort'])

// 탭 이름은 MATCH.md FR-MATCH-01 정한 것 21번. 정렬 이름은 SearchResultBar와 같다: 「마감 임박순」 · 「금액 높은순」 (FR-BID-01.64 1번, FR-MATCH-02.7 R3를 바꿈. 값 closeAt은 그대로)
const SORT_TABS = [
  { value: 'score', label: '일치 많은순' },
  { value: 'closeAt', label: '마감 임박순' },
  { value: 'price', label: '금액 높은순' },
]

const countText = computed(() =>
  props.totalCount === null || props.totalCount === undefined
    ? null
    : `${props.totalCount.toLocaleString('ko-KR')}건`,
)

// 지금 정렬을 다시 고르면 이벤트가 없다.
function onSelect(value) {
  if (value !== props.sort) emit('update:sort', value)
}
</script>

<template>
  <div class="d-flex flex-wrap align-center justify-space-between ga-2">
    <div class="d-flex flex-wrap align-center ga-2">
      <p v-if="countText" class="recommended-sort__count">{{ countText }}</p>
    </div>

    <UiSelect
      class="ml-auto"
      variant="outlined"
      :model-value="sort"
      :options="SORT_TABS"
      @update:model-value="onSelect"
    />
  </div>
</template>

<style scoped>
.recommended-sort__count {
  font-size: var(--fs-body);
  font-weight: 700;
  color: var(--ink);
}
</style>
