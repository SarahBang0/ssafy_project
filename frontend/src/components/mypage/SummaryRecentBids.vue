<script setup>
import { computed } from 'vue'

import BidCardSkeleton from '@/components/BidCardSkeleton.vue'
import RetryNotice from '@/components/RetryNotice.vue'
import WatchCard from '@/components/watch/WatchCard.vue'

// FR-BID-08.4 입찰 현황 「최근 본 공고」: 서버 순서 그대로 앞 3건을 찜한 공고와 같은 읽기 전용 줄로 보인다. 「전체 보기」는 없다.
// 마감·취소 공고도 빼지 않는다. closed·canceled는 서버 값이다.
const props = defineProps({
  status: {
    type: String,
    required: true,
    validator: (value) => ['loading', 'error', 'ready'].includes(value),
  },
  // GET /api/members/me/recent-bids 응답 data. 불러오기 전·실패면 null.
  data: { type: Object, default: null },
  // 줄의 마감 계산 기준 (화면이 열 때 한 번 만든 값)
  now: { type: Date, required: true },
  retrying: { type: Boolean, default: false },
})

const emit = defineEmits(['retry'])

const MAX_ROWS = 3
const SKELETON_COUNT = 2

const showing = computed(() => props.status === 'ready' && props.data !== null)
// WatchCard가 받는 모양(WatchItem)으로 맞춘다. 보드 단계(stage)는 없다.
const rows = computed(() =>
  (props.data?.items ?? []).slice(0, MAX_ROWS).map(({ bid, closed, canceled }) => ({
    targetType: 'BID',
    bid,
    closeAt: bid.closeAt,
    closed,
    canceled,
  })),
)
</script>

<template>
  <section data-testid="summary-recent-bids" class="mb-8">
    <div class="d-flex align-center justify-space-between flex-wrap ga-2 mb-3">
      <h2 class="summary-recent-bids__title">최근 본 공고</h2>
    </div>

    <RetryNotice
      v-if="status === 'error'"
      message="최근 본 공고를 불러오지 못했습니다"
      :retrying="retrying"
      @retry="emit('retry')"
    />

    <template v-else-if="!showing">
      <div role="status">
        <span class="d-sr-only">최근 본 공고를 불러오는 중입니다</span>
      </div>
      <v-row aria-hidden="true">
        <v-col v-for="n in SKELETON_COUNT" :key="n" cols="12">
          <BidCardSkeleton />
        </v-col>
      </v-row>
    </template>

    <p v-else-if="rows.length === 0" class="text-body-1 text-medium-emphasis py-4">
      최근 본 공고가 없습니다
    </p>

    <div v-else class="summary-recent-bids__rows">
      <div v-for="item in rows" :key="item.bid.bidNoticeNo">
        <WatchCard :item="item" :now="now" readonly />
      </div>
    </div>
  </section>
</template>

<style scoped>
.summary-recent-bids__title {
  font-size: var(--fs-section);
  font-weight: 700;
  color: var(--ink);
}

.summary-recent-bids__rows {
  border-top: 1px solid var(--line);
}
</style>
