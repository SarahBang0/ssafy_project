<script setup>
// FR-REVIEW-01.11 4번: 기관 상세 진행 중 · 최근 공고 목록이 같이 쓰는 줄 목록. 공고 한 줄은 공통 BidRow다.
// 하트(찜)는 useWatchToggle로 처리하고, 비로그인이면 로그인 안내 창을 연다. bids: 07 BidSummary[].
import { nextTick, ref, watch } from 'vue'

import BidRow from '@/components/BidRow.vue'
import WatchLoginDialog from '@/components/watch/WatchLoginDialog.vue'
import { useChangedBids } from '@/composables/useChangedBids'
import { useWatchToggle } from '@/composables/useWatchToggle'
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
  <ul class="agency-bids">
    <li v-for="bid in bids" :key="bid.bidNoticeNo">
      <BidRow
        :bid="bid"
        :now="now"
        :changed="changedBids.has(bid.bidNoticeNo)"
        :watched="watchToggle.isWatched(bid.bidNoticeNo, bid.watched)"
        :watch-busy="watchToggle.isPending(bid.bidNoticeNo)"
        :watch-message="messages[bid.bidNoticeNo] ?? null"
        @toggle-watch="toggle(bid)"
      />
    </li>
  </ul>
  <WatchLoginDialog v-if="loginMounted" v-model="loginOpen" />
</template>

<style scoped>
.agency-bids {
  /* BidRow가 줄 폭을 보고 좁은 모양으로 바뀌게 한다 (BUG-1716) */
  container-type: inline-size;
  list-style: none;
  margin: 0;
  padding: 0;
}
</style>
