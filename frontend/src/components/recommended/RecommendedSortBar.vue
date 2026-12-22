<script setup>
import { computed } from 'vue'

import UiSelect from '@/components/ui/UiSelect.vue'

// FR-MATCH-01.14 맞춤 공고 정렬 칸. FR-BID-01.66 2차-1: 탭 줄 오른쪽 끝에 놓고(RecommendedView) 왼쪽 「N건」은 없앴다.
// FR-MATCH-01.26: 정렬은 고르기 「점수순 ▾」 (확정 시안 공통 규칙, D-94 4절). 「점수순」 이름은 「일치 많은순」으로 바꿨다 (FR-BID-01.64 바뀜 3).
// 검색 SearchResultBar·SearchTopBar와 같은 모양이고(다른 ID 코드라 고치지 않는다) 정렬 값·글자만 다르다.
// 주소·API는 모른다: 다른 탭을 누르면 update:sort만 올린다.
const props = defineProps({
  // 지금 정렬: 'score' | 'closeAt' | 'price' (사전규격은 'latest'도)
  sort: { type: String, required: true },
  // 사전규격 탭이면 「최신순」이 더 있다 (FR-BID-01.66 15번. 입찰 서버는 latest를 받지 않는다)
  preSpec: { type: Boolean, default: false },
})
const emit = defineEmits(['update:sort'])

// 탭 이름은 MATCH.md FR-MATCH-01 정한 것 21번. 정렬 이름은 SearchResultBar와 같다: 「마감 임박순」 · 「금액 높은순」 (FR-BID-01.64 1번, FR-MATCH-02.7 R3를 바꿈. 값 closeAt은 그대로)
const SORT_TABS = [
  { value: 'score', label: '일치 많은순' },
  { value: 'closeAt', label: '마감 임박순' },
  { value: 'price', label: '금액 높은순' },
]
// 「최신순」 이름은 전체 공고의 사전규격 탭과 같다. 순서는 일치 많은순 · 최신순 · 마감 임박순 · 금액 높은순
const [score, ...rest] = SORT_TABS
const options = computed(() =>
  props.preSpec ? [score, { value: 'latest', label: '최신순' }, ...rest] : SORT_TABS,
)

// 지금 정렬을 다시 고르면 이벤트가 없다.
function onSelect(value) {
  if (value !== props.sort) emit('update:sort', value)
}
</script>

<template>
  <UiSelect
    variant="outlined"
    :model-value="sort"
    :options="options"
    @update:model-value="onSelect"
  />
</template>
