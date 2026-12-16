<script setup>
import { computed } from 'vue'

import BidCardSkeleton from '@/components/BidCardSkeleton.vue'
import RetryNotice from '@/components/RetryNotice.vue'
import WatchCard from '@/components/watch/WatchCard.vue'

// FR-MYPAGE-01.2 요약 ② 찜한 공고(마감순): 진행 중인 찜(closed === false, gaveUpAt 없음)만 서버 순서 그대로 앞 3건을 읽기 전용 카드로 보인다.
// closed는 서버 값이다 (화면이 closeAt으로 다시 계산하지 않는다). 다시 정렬하지 않는다.
const props = defineProps({
  status: {
    type: String,
    required: true,
    validator: (value) => ['loading', 'error', 'ready'].includes(value),
  },
  // 07 GET /api/watches 응답 data. 불러오기 전·실패면 null.
  data: { type: Object, default: null },
  // 카드의 마감 계산 기준 (화면이 열 때 한 번 만든 값)
  now: { type: Date, required: true },
  retrying: { type: Boolean, default: false },
  // FR-MYPAGE-01.15: 보드 응답 data(GET /api/plans). 줄 오른쪽 체크리스트 막대에 쓴다. 없으면 막대 없음
  board: { type: Object, default: null },
})

const emit = defineEmits(['retry'])

const MAX_CARDS = 3
const SKELETON_COUNT = 2

const checklistById = computed(() => {
  const map = new Map()
  for (const card of props.board?.items ?? []) {
    map.set(card.watchId, { done: card.checklistDone ?? 0, total: card.checklistTotal ?? 0 })
  }
  return map
})

const showing = computed(() => props.status === 'ready' && props.data !== null)
const cards = computed(() =>
  (props.data?.items ?? [])
    .filter((item) => item.closed === false && (item.gaveUpAt ?? null) === null)
    .slice(0, MAX_CARDS),
)
</script>

<template>
  <section data-testid="summary-watches" class="mb-8">
    <div class="d-flex align-center justify-space-between flex-wrap ga-2 mb-3">
      <h2 class="summary-watches__title">찜한 공고 · 마감 임박순</h2>
      <v-btn variant="text" size="small" class="font-weight-bold" to="/me/watches">
        전체 보기 ›
      </v-btn>
    </div>

    <RetryNotice
      v-if="status === 'error'"
      message="찜한 공고를 불러오지 못했습니다"
      :retrying="retrying"
      @retry="emit('retry')"
    />

    <template v-else-if="!showing">
      <div role="status">
        <span class="d-sr-only">찜한 공고를 불러오는 중입니다</span>
      </div>
      <v-row aria-hidden="true">
        <v-col v-for="n in SKELETON_COUNT" :key="n" cols="12">
          <BidCardSkeleton />
        </v-col>
      </v-row>
    </template>

    <p v-else-if="cards.length === 0" class="text-body-1 text-medium-emphasis py-4">
      진행 중인 찜한 공고가 없습니다
    </p>

    <!-- 확정 시안 C1: 굵은 윗선 + 줄 목록 -->
    <div v-else class="summary-watches__rows">
      <div v-for="item in cards" :key="item.watchId">
        <!-- FR-MYPAGE-01.15 (디자이너 검수 2차): 찜한 공고 화면(10번)과 같은 3칸 줄. 줄마다 있던 「보드에서 보기」는 빼고
             보드 가는 길은 위 「찜한 공고 진행」의 「입찰 진행 보드 열기 ›」 하나 -->
        <WatchCard
          :item="item"
          :now="now"
          :checklist="checklistById.get(item.watchId) ?? null"
          readonly
        />
      </div>
    </div>
  </section>
</template>

<style scoped>
.summary-watches__title {
  font-size: var(--fs-section);
  font-weight: 700;
  color: var(--ink);
}

.summary-watches__rows {
  border-top: 1px solid var(--line);
}
</style>
