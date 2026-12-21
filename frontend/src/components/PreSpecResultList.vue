<script setup>
import { computed } from 'vue'

import BidCardSkeleton from '@/components/BidCardSkeleton.vue'
import PreSpecRow from '@/components/recommended/PreSpecRow.vue'
import RetryNotice from '@/components/RetryNotice.vue'

// FR-BID-02.37 사전규격 탭 목록: 줄 · 로딩 · 빈 · 오류. 주소·API·라우터는 모른다 (연결은 BidSearchView).
// SearchResultList(공고)와 같은 상태 규칙에 사전규격 문구를 쓴다. 하트는 watched만 보이고 누름 동작은 없다 (FR-BID-02.38).
const props = defineProps({
  // 07 「사전규격 검색」 items 배열. 불러오기 전·실패면 null.
  items: { type: Array, default: null },
  // 조건에 맞는 전체 건수. 빈 쪽이 0건인지 쪽 초과인지 가른다.
  totalCount: { type: Number, default: null },
  status: {
    type: String,
    required: true,
    validator: (value) => ['loading', 'error', 'ready'].includes(value),
  },
  // 다시 부르는 중인가. true면 「다시 시도」 버튼이 막힌다.
  retrying: { type: Boolean, default: false },
  // 현재 시각. 안 주면 줄을 그리는 때의 시각.
  now: { type: Date, default: () => new Date() },
  // 패널에 (분류·협상을 뺀) 조건이 있는가. 0건일 때만 「필터 초기화」 버튼이 보인다.
  hasFilter: { type: Boolean, default: false },
})

const emit = defineEmits(['retry', 'reset-filter', 'first-page'])

const SKELETON_COUNT = 4 // 공고 목록과 같은 개수

const view = computed(() => {
  if (props.status === 'error') return 'error'
  if (props.status !== 'ready' || !props.items) return 'loading'
  if (props.items.length > 0) return 'rows'
  return props.totalCount > 0 ? 'past-end' : 'empty'
})
</script>

<template>
  <div class="pre-spec-result-list">
    <template v-if="view === 'loading'">
      <div role="status">
        <span class="d-sr-only">사전규격을 불러오는 중입니다</span>
      </div>
      <v-row aria-hidden="true">
        <v-col v-for="n in SKELETON_COUNT" :key="n" cols="12">
          <BidCardSkeleton />
        </v-col>
      </v-row>
    </template>

    <RetryNotice
      v-else-if="view === 'error'"
      message="사전규격을 불러오지 못했습니다"
      :retrying="retrying"
      @retry="emit('retry')"
    />

    <div v-else-if="view === 'rows'" class="pre-spec-result-list__rows">
      <div v-for="preSpec in items" :key="preSpec.preSpecNo">
        <PreSpecRow :pre-spec="preSpec" :now="now" />
      </div>
    </div>

    <div v-else-if="view === 'past-end'" class="text-center py-8">
      <p class="text-body-1 mb-4">이 쪽에는 사전규격이 없습니다</p>
      <v-btn color="grey-darken-4" @click="emit('first-page')">첫 쪽으로</v-btn>
    </div>

    <div v-else class="text-center py-8">
      <p class="text-body-1" :class="hasFilter ? 'mb-4' : undefined">
        조건에 맞는 사전규격이 없습니다
      </p>
      <v-btn v-if="hasFilter" color="grey-darken-4" @click="emit('reset-filter')">
        필터 초기화
      </v-btn>
    </div>
  </div>
</template>

<style scoped>
.pre-spec-result-list {
  /* 공고 검색 목록과 같은 줄 높이 100 · 위아래 여백 8 (FR-BID-02.25) */
  --bid-row-min: 100px;
  --bid-row-pad-y: 8px;

  min-width: 0;
}

.pre-spec-result-list__rows {
  /* PreSpecRow(BidRow와 같은 칸 배치) 위 굵은 윗선 */
  border-top: 1px solid var(--line);
}
</style>
