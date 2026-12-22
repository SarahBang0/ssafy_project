<script setup>
import { computed } from 'vue'

import BidCardSkeleton from '@/components/BidCardSkeleton.vue'
import DdayChip from '@/components/DdayChip.vue'
import RetryNotice from '@/components/RetryNotice.vue'
import WatchCard from '@/components/watch/WatchCard.vue'

// FR-BID-08.4 입찰 현황 「최근 본 공고」: 서버 순서 그대로 앞 3건을 찜한 공고와 같은 읽기 전용 줄로 보인다. 「전체 보기」는 없다.
// 마감·취소 공고도 빼지 않는다. closed·canceled는 서버 값이다.
// 상태는 왼쪽 칸에 하나만 둔다: 취소됨 > 마감 > D-day. 줄 높이가 상태와 관계없이 같도록 제목 위 배지는 없다 (12/22 바뀜).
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
// item은 WatchCard가 받는 모양(WatchItem)이다. closed·canceled를 item에 넣으면 제목 위 배지가 생기므로 따로 둔다.
const rows = computed(() =>
  (props.data?.items ?? []).slice(0, MAX_ROWS).map(({ bid, closed, canceled }) => ({
    item: { targetType: 'BID', bid, closeAt: bid.closeAt },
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
      class="summary-recent-bids__body"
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

    <p
      v-else-if="rows.length === 0"
      class="summary-recent-bids__body text-body-1 text-medium-emphasis text-center py-8"
    >
      최근 본 공고가 없습니다
    </p>

    <div v-else class="summary-recent-bids__body">
      <div v-for="{ item, closed, canceled } in rows" :key="item.bid.bidNoticeNo">
        <WatchCard :item="item" :now="now" readonly>
          <template #left>
            <v-chip
              v-if="canceled"
              data-testid="recent-status"
              size="x-small"
              label
              color="error"
              variant="outlined"
              class="summary-recent-bids__canceled font-weight-bold"
              >취소됨</v-chip
            >
            <!-- DdayChip의 「마감」과 같은 모양. 브라우저 시계가 아니라 서버 closed를 따른다 -->
            <v-chip
              v-else-if="closed"
              data-testid="recent-status"
              size="x-small"
              label
              color="grey"
              variant="tonal"
              class="font-weight-bold"
              >마감</v-chip
            >
            <DdayChip v-else :close-at="item.closeAt" :now="now" />
          </template>
        </WatchCard>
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

/* 목록 · 빈 칸 · 실패가 같은 윗선을 쓴다 */
.summary-recent-bids__body {
  border-top: 1px solid var(--line);
}

/* 같은 칸의 D-day 배지와 글자 옆 여백(8px)을 맞춘다: 테두리 1px만큼 안쪽 여백을 줄인다 */
.v-chip.summary-recent-bids__canceled {
  padding-inline: 7px;
}
</style>
