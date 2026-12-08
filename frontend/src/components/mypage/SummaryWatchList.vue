<script setup>
import { computed } from 'vue'

import BidCardSkeleton from '@/components/BidCardSkeleton.vue'
import RetryNotice from '@/components/RetryNotice.vue'
import UiButton from '@/components/ui/UiButton.vue'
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
})

const emit = defineEmits(['retry'])

const MAX_CARDS = 3
const SKELETON_COUNT = 2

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
        <WatchCard :item="item" :now="now" readonly>
          <template #actions>
            <!-- 보조 버튼, 위 글자 줄과 왼쪽 선이 맞다 (FR-MYPAGE-01.12) -->
            <UiButton small to="/plans">보드에서 보기</UiButton>
          </template>
        </WatchCard>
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
  border-top: 2px solid var(--ink);
}
</style>
