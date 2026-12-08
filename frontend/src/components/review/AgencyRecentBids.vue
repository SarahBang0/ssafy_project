<script setup>
// FR-REVIEW-01 기관 상세 「최근 공고」 목록. 최대 10개이고, 「전체 공고에서 보기」는 기관명 검색으로 간다.
import UiEmpty from '@/components/ui/UiEmpty.vue'
import { formatDeadline } from '@/utils/dateText'

defineProps({
  bids: { type: Array, required: true },
  agencyName: { type: String, required: true },
  now: { type: Date, required: true },
})
</script>

<template>
  <UiEmpty v-if="bids.length === 0" message="최근 공고가 없습니다" />
  <template v-else>
    <ul class="agency-recent">
      <li v-for="bid in bids" :key="bid.bidNoticeNo" class="agency-recent__row">
        <router-link :to="`/bids/${bid.bidNoticeNo}`" class="ui-link agency-recent__title">
          {{ bid.title }}
        </router-link>
        <span class="text-caption ui-sub text-no-wrap">
          {{ formatDeadline(bid.closeAt, now) }}
        </span>
      </li>
    </ul>
    <div class="text-right mt-3">
      <router-link
        :to="{ path: '/bids', query: { agency: agencyName } }"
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
  font-size: 0.875rem;
}

.agency-recent__title {
  min-width: 0;
  overflow-wrap: anywhere;
}
</style>
