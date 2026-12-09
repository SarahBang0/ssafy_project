<script setup>
// FR-REVIEW-01 기관 상세 「진행 중 공고」 목록. bids: 07 BidSummary[] (최대 10개).
// 하트는 이 컴포넌트가 useWatchToggle로 처리하고, 비로그인이면 로그인 안내 창을 연다.
import { nextTick, ref, watch } from 'vue'

import UiChangedBadge from '@/components/ui/UiChangedBadge.vue'
import UiDday from '@/components/ui/UiDday.vue'
import UiEmpty from '@/components/ui/UiEmpty.vue'
import WatchLoginDialog from '@/components/watch/WatchLoginDialog.vue'
import { useChangedBids } from '@/composables/useChangedBids'
import { useWatchToggle } from '@/composables/useWatchToggle'
import { formatDeadline } from '@/utils/dateText'
import { formatPrice } from '@/utils/moneyText'
import { watchFailureMessage } from '@/utils/watchMessage'

const props = defineProps({
  bids: { type: Array, required: true },
  now: { type: Date, required: true },
})

const watchToggle = useWatchToggle('bid')
// FR-BID-05.7 「변경됨」: 이 목록의 공고 번호로 한 번 묻고, 실패하면 배지만 없다
const changedBids = useChangedBids(() => props.bids)
const messages = ref({}) // bidNoticeNo → 실패 문구
const loginMounted = ref(false)
const loginOpen = ref(false)

// 서버 값이 새로 오면 덮어쓴 하트를 비운다
watch(
  () => props.bids,
  () => {
    watchToggle.reset()
    messages.value = {}
  },
)

const isWatched = (bid) => watchToggle.isWatched(bid.bidNoticeNo, bid.watched)

async function toggle(bid) {
  messages.value = { ...messages.value, [bid.bidNoticeNo]: null }
  const result = await watchToggle.toggle(bid.bidNoticeNo, bid.watched)
  if (result === 'login-required') {
    loginMounted.value = true
    await nextTick()
    loginOpen.value = true
    return
  }
  messages.value = { ...messages.value, [bid.bidNoticeNo]: watchFailureMessage(result) }
}
</script>

<template>
  <UiEmpty v-if="bids.length === 0" message="진행 중인 공고가 없습니다" />
  <ul v-else class="agency-bids">
    <li v-for="bid in bids" :key="bid.bidNoticeNo" class="agency-bids__row">
      <UiDday :close-at="bid.closeAt" :now="now" />
      <div class="agency-bids__text">
        <div class="agency-bids__head">
          <router-link :to="`/bids/${bid.bidNoticeNo}`" class="ui-link font-weight-bold">
            {{ bid.title }}
          </router-link>
          <UiChangedBadge v-if="changedBids.has(bid.bidNoticeNo)" :bid-no="bid.bidNoticeNo" />
        </div>
        <p class="text-caption ui-sub">
          {{ formatPrice(bid.estimatedPrice, bid.budgetAmount) }} ·
          {{ formatDeadline(bid.closeAt, now) }}
        </p>
        <p v-if="messages[bid.bidNoticeNo]" role="alert" class="text-caption ui-danger">
          {{ messages[bid.bidNoticeNo] }}
        </p>
      </div>
      <v-btn
        :icon="isWatched(bid) ? 'mdi-heart' : 'mdi-heart-outline'"
        :aria-label="isWatched(bid) ? '찜 해제' : '찜하기'"
        :aria-busy="watchToggle.isPending(bid.bidNoticeNo) ? 'true' : undefined"
        variant="text"
        size="small"
        class="agency-bids__heart"
        @click="toggle(bid)"
      />
    </li>
  </ul>
  <WatchLoginDialog v-if="loginMounted" v-model="loginOpen" />
</template>

<style scoped>
.agency-bids {
  list-style: none;
  padding: 0;
}

.agency-bids__row {
  display: flex;
  align-items: center;
  gap: 12px;
  padding: 14px 6px;
  border-bottom: 1px solid var(--line);
}

.agency-bids__head {
  display: flex;
  align-items: flex-start;
  gap: 8px;
}

.agency-bids__text {
  flex: 1;
  min-width: 0;
  overflow-wrap: anywhere;
}

/* 디자인 시안 v2 D5 (FR-BOARD-02.7): 찜 하트는 청록 */
.agency-bids__heart {
  color: var(--accent-strong);
}
</style>
