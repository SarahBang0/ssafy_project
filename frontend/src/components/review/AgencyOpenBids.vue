<script setup>
// FR-REVIEW-01 기관 상세 「진행 중 공고」 목록. bids: 07 BidSummary[] (최대 10개).
// 줄 · 하트 · 「변경됨」은 AgencyBidRows (공통 BidRow, FR-REVIEW-01.11 4번).
import AgencyBidRows from '@/components/review/AgencyBidRows.vue'
import UiEmpty from '@/components/ui/UiEmpty.vue'

defineProps({
  bids: { type: Array, required: true },
  now: { type: Date, required: true },
})
</script>

<template>
  <UiEmpty v-if="bids.length === 0" message="진행 중인 공고가 없습니다" />
  <AgencyBidRows v-else :bids="bids" :now="now" />
</template>
