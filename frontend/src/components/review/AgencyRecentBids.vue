<script setup>
// FR-REVIEW-01 기관 상세 「최근 공고」 목록. 최대 10개이고, 「전체 공고에서 보기」는 기관명과 수요기관 코드로 검색한다 (BUG-1395).
import UiChangedBadge from '@/components/ui/UiChangedBadge.vue'
import UiEmpty from '@/components/ui/UiEmpty.vue'
import { useChangedBids } from '@/composables/useChangedBids'
import { formatDeadline } from '@/utils/dateText'

const props = defineProps({
  bids: { type: Array, required: true },
  agencyName: { type: String, required: true },
  agencyCode: { type: String, required: true },
  now: { type: Date, required: true },
})

// FR-BID-05.7 「변경됨」: 이 목록의 공고 번호로 한 번 묻고, 실패하면 배지만 없다
const changedBids = useChangedBids(() => props.bids)
</script>

<template>
  <UiEmpty v-if="bids.length === 0" message="최근 공고가 없습니다" />
  <template v-else>
    <ul class="agency-recent">
      <li v-for="bid in bids" :key="bid.bidNoticeNo" class="agency-recent__row">
        <span class="agency-recent__head">
          <router-link :to="`/bids/${bid.bidNoticeNo}`" class="ui-link agency-recent__title">
            {{ bid.title }}
          </router-link>
          <UiChangedBadge v-if="changedBids.has(bid.bidNoticeNo)" :bid-no="bid.bidNoticeNo" />
        </span>
        <span class="text-caption ui-sub text-no-wrap">
          {{ formatDeadline(bid.closeAt, now) }}
        </span>
      </li>
    </ul>
    <div class="text-right mt-3">
      <router-link
        :to="{ path: '/bids', query: { agency: agencyName, agencyCode, includeClosed: 'true' } }"
        class="ui-link text-body-2 font-weight-bold"
      >
        전체 공고에서 보기<v-icon icon="mdi-chevron-right" size="16" aria-hidden="true" />
      </router-link>
    </div>
  </template>
</template>

<style scoped>
.agency-recent {
  list-style: none;
  padding: 0;
}

.agency-recent__row {
  display: flex;
  justify-content: space-between;
  gap: 12px;
  padding: 12px 6px;
  border-bottom: 1px solid var(--line);
  font-size: var(--fs-small);
}

.agency-recent__head {
  display: flex;
  align-items: flex-start;
  gap: 8px;
  min-width: 0;
}

.agency-recent__title {
  min-width: 0;
  overflow-wrap: anywhere;
}
</style>
