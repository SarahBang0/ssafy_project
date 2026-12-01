<script setup>
import { computed } from 'vue'

import { formatDday, formatDeadline } from '@/utils/dateText'
import { formatPrice } from '@/utils/moneyText'

// FR-BID-01.8 공고 카드. 07 BidSummary 하나를 그린다 (홈·검색·맞춤·찜 공통).
const props = defineProps({
  bid: { type: Object, required: true },
  // 현재 시각. 안 주면 카드를 그리는 때의 시각.
  now: { type: Date, default: () => new Date() },
  // 하트 표시 (FR-WATCH-01.7). 동작은 부모가 한다. watched를 안 주면 bid.watched를 따른다.
  watched: { type: Boolean, default: undefined },
  // 찜 요청 중 (하트 aria-busy)
  watchBusy: { type: Boolean, default: false },
  // 찜 실패 문구. 없으면 null (문구 자리는 늘 둔다)
  watchMessage: { type: String, default: null },
})

const emit = defineEmits(['toggle-watch'])

const dday = computed(() => formatDday(props.bid.closeAt, props.now))
const deadline = computed(() => formatDeadline(props.bid.closeAt, props.now))
const isWatched = computed(() => props.watched ?? props.bid.watched)
const price = computed(() => formatPrice(props.bid.estimatedPrice, props.bid.budgetAmount))

// 마감 임박 = D-3 이내 (BID.md FR-BID-01 정한 것 2번). 이 안이면 빨강으로 강조한다.
const URGENT_DAYS = 3

// D-day·D-3 이하는 빨강, D-4 이상은 파랑, 「마감」은 회색.
const ddayStyle = computed(() => {
  if (dday.value === '마감') return { color: 'grey', variant: 'tonal' }
  const days = dday.value === 'D-day' ? 0 : Number(dday.value.slice(2))
  return days <= URGENT_DAYS
    ? { color: 'error', variant: 'flat' }
    : { color: 'primary', variant: 'tonal' }
})
</script>

<template>
  <v-card variant="outlined" rounded="lg" class="bid-card pa-4">
    <div class="d-flex align-center justify-space-between ga-2 mb-2">
      <div class="d-flex flex-wrap align-center ga-1">
        <v-chip
          v-if="dday"
          size="x-small"
          label
          class="font-weight-bold"
          :color="ddayStyle.color"
          :variant="ddayStyle.variant"
        >
          {{ dday }}
        </v-chip>
        <v-chip v-if="bid.noticeKind" size="x-small" label color="grey" variant="tonal">
          {{ bid.noticeKind }}
        </v-chip>
        <v-chip v-if="bid.isNegotiation" size="x-small" label color="primary" variant="outlined">
          협상
        </v-chip>
      </div>

      <div class="bid-card__watch d-flex align-center justify-end ga-2">
        <span
          class="bid-card__watch-message text-caption text-error text-end"
          data-testid="watch-message"
          aria-live="polite"
          >{{ watchMessage }}</span
        >
        <v-btn
          class="bid-card__heart"
          :icon="isWatched ? 'mdi-heart' : 'mdi-heart-outline'"
          :color="isWatched ? 'error' : undefined"
          :aria-label="isWatched ? '찜 해제' : '찜하기'"
          :aria-busy="watchBusy ? 'true' : undefined"
          size="small"
          variant="outlined"
          density="comfortable"
          @click="emit('toggle-watch', bid.bidNoticeNo)"
        />
      </div>
    </div>

    <h3 class="bid-card__title text-subtitle-1 font-weight-bold">
      <router-link :to="`/bids/${bid.bidNoticeNo}`" class="bid-card__link">
        {{ bid.title }}
      </router-link>
    </h3>

    <p v-if="bid.demandAgencyName" class="bid-card__agency text-caption text-grey-darken-1 mt-1">
      {{ bid.demandAgencyName }}
    </p>

    <v-divider class="my-3" />

    <p class="bid-card__text text-body-2">{{ price }}</p>
    <p class="bid-card__text text-body-2 font-weight-bold mt-1">{{ deadline }}</p>
  </v-card>
</template>

<style scoped>
.bid-card {
  position: relative;
  min-width: 0;
}

.bid-card__title {
  line-height: 1.4;
  display: -webkit-box;
  -webkit-box-orient: vertical;
  -webkit-line-clamp: 2;
  line-clamp: 2;
  overflow: hidden;
  overflow-wrap: anywhere;
}

.bid-card__agency,
.bid-card__text {
  overflow-wrap: anywhere;
}

.bid-card__link {
  color: inherit;
  text-decoration: none;
}

/* 제목 링크를 카드 전체로 넓힌다 (stretched link). 하트는 이 위에 둔다. */
.bid-card__link::after {
  content: '';
  position: absolute;
  inset: 0;
}

.bid-card__link:focus-visible::after {
  outline: 2px solid rgb(var(--v-theme-primary));
  outline-offset: -2px;
  /* inherit은 링크(<a>)를 따라 각지므로 카드 rounded="lg"와 같은 값으로 둔다 */
  border-radius: 8px;
}

.bid-card__heart {
  position: relative;
  z-index: 2;
  flex: none;
}

/* 문구가 길면 칩 줄 쪽이 아니라 문구가 줄바꿈된다 (360px) */
.bid-card__watch {
  min-width: 0;
}

.bid-card__watch-message {
  min-width: 0;
  overflow-wrap: anywhere;
}
</style>
