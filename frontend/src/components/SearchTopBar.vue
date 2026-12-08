<script setup>
import { computed, ref, watch } from 'vue'

import SearchBox from '@/components/SearchBox.vue'
import { formatCollectedAt } from '@/utils/dateText'

// FR-BID-02.11 검색 화면 맨 위: 제목 · 기준 시각 알약 · 검색창.
// FR-BID-02.22: 제목 「전체 공고」, 검색창과 그 아래 슬롯(조건 검색)을 회색 상자에 담는다 (확정 시안 B1).
// 주소·API·라우터는 모른다: 검색하면 update:keyword만 올린다 (연결은 FR-BID-02.17).
const props = defineProps({
  // 지금 적용된 검색어. 칸의 처음 값이며 바뀌면 칸도 바뀐다.
  keyword: { type: String, default: undefined },
  // 기준 시각(ISO 8601). 없으면(불러오기 전·실패) 알약이 없다.
  collectedAt: { type: String, default: null },
})
const emit = defineEmits(['update:keyword'])

const text = ref(props.keyword ?? '')
watch(
  () => props.keyword,
  (keyword) => {
    text.value = keyword ?? ''
  },
)

const pillText = computed(() => formatCollectedAt(props.collectedAt))

// SearchBox는 앞뒤 공백을 지운 글자를 준다. 비면 검색어 없음(undefined).
function onSearch(trimmed) {
  emit('update:keyword', trimmed || undefined)
}
</script>

<template>
  <div>
    <div class="d-flex flex-wrap align-center ga-3 mb-4">
      <h1 class="search-top__title">전체 공고</h1>
      <v-chip v-if="pillText" variant="outlined" size="small" label>{{ pillText }}</v-chip>
    </div>

    <div class="search-top__box">
      <SearchBox v-model="text" @search="onSearch" />
      <slot />
    </div>
  </div>
</template>

<style scoped>
.search-top__title {
  font-size: 1.375rem;
  font-weight: 700;
  color: var(--ink);
}

.search-top__box {
  padding: 16px;
  border-radius: var(--radius-sm);
  background: var(--bg);
}
</style>
