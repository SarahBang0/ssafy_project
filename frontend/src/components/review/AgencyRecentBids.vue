<script setup>
// FR-REVIEW-01 기관 상세 「최근 공고」 목록. 최대 10개이고, 「전체 공고에서 보기」는 기관명과 수요기관 코드로 검색한다 (BUG-1395).
// 줄은 공통 BidRow (마감된 공고는 「마감」 칩), 링크는 UiMoreLink (FR-REVIEW-01.11 4번).
import AgencyBidRows from '@/components/review/AgencyBidRows.vue'
import UiEmpty from '@/components/ui/UiEmpty.vue'
import UiMoreLink from '@/components/ui/UiMoreLink.vue'

defineProps({
  bids: { type: Array, required: true },
  agencyName: { type: String, required: true },
  agencyCode: { type: String, required: true },
  now: { type: Date, required: true },
})
</script>

<template>
  <UiEmpty v-if="bids.length === 0" message="최근 공고가 없습니다" />
  <template v-else>
    <AgencyBidRows :bids="bids" :now="now" />
    <div class="text-right mt-3">
      <UiMoreLink
        :to="{ path: '/bids', query: { agency: agencyName, agencyCode, includeClosed: 'true' } }"
        class="text-body-2"
        >전체 공고에서 보기</UiMoreLink
      >
    </div>
  </template>
</template>
