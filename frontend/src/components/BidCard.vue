<script setup>
import { computed } from 'vue'

import DdayChip from '@/components/DdayChip.vue'
import UiChip from '@/components/ui/UiChip.vue'
import UiHeart from '@/components/ui/UiHeart.vue'
import { NEGOTIATION_TEXT, noticeKindText } from '@/utils/bidChipText'
import { formatDeadline } from '@/utils/dateText'
import { formatPrice } from '@/utils/moneyText'

// FR-BID-01.8 공고 카드. 07 BidSummary 하나를 그린다 (홈·검색·맞춤·찜 공통).
// score(선택): 맞춤 목록의 점수. 1 이상이면 칩 줄 맨 뒤에 「N개 일치」 칩, 0·null·없음이면 칩 없음 (FR-MATCH-01.14, D-74).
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
  // 맞춤 점수 (관심 키워드·분류 일치 수). 안 주면 칩이 없다.
  score: { type: Number, default: null },
  // FR-BID-05 변경 내역이 있는 공고. 공고명 옆 「변경됨」 배지를 누르면 상세의 변경 내역 구역으로 간다.
  changed: { type: Boolean, default: false },
  // 꾸밈 카드 (FR-BID-01.27 홈 마감 임박 양옆 카드): 모양은 같고 제목 요소 · 링크가 없다. 누르기 · 숨기기는 부모가 한다
  decorative: { type: Boolean, default: false },
})

const emit = defineEmits(['toggle-watch'])

const deadline = computed(() => formatDeadline(props.bid.closeAt, props.now))
const isWatched = computed(() => props.watched ?? props.bid.watched)
const price = computed(() => formatPrice(props.bid.estimatedPrice, props.bid.budgetAmount))
// FR-BID-03.24: 공고 종류 칩은 상세와 같은 이름 (등록공고는 칩 없음, 변경공고 「변경된 공고」), 협상은 「협상 계약」
const kindText = computed(() => noticeKindText(props.bid.noticeKind))
</script>

<template>
  <v-card variant="outlined" class="bid-card pa-4">
    <div class="d-flex align-center justify-space-between ga-2 mb-2">
      <div class="d-flex flex-wrap align-center ga-1">
        <DdayChip :close-at="bid.closeAt" :now="now" />
        <UiChip v-if="kindText" tone="soft" class="bid-card__kind">
          {{ kindText }}
        </UiChip>
        <UiChip v-if="bid.isNegotiation" tone="soft" class="bid-card__negotiation">
          {{ NEGOTIATION_TEXT }}
        </UiChip>
        <v-chip
          v-if="score >= 1"
          size="x-small"
          label
          color="grey-darken-4"
          variant="flat"
          class="bid-card__score"
        >
          {{ score }}개 일치
        </v-chip>
      </div>

      <div class="bid-card__watch d-flex align-center justify-end ga-2">
        <span
          class="bid-card__watch-message text-body-2 text-error text-end"
          data-testid="watch-message"
          aria-live="polite"
          >{{ watchMessage }}</span
        >
        <UiHeart
          class="bid-card__heart"
          :watched="isWatched"
          :busy="watchBusy"
          :aria-label="isWatched ? '찜 해제' : '찜하기'"
          @click="emit('toggle-watch', bid.bidNoticeNo)"
        />
      </div>
    </div>

    <div class="d-flex align-start ga-2">
      <p v-if="decorative" class="bid-card__title text-subtitle-1 font-weight-semibold">
        <span class="bid-card__link">{{ bid.title }}</span>
      </p>
      <h3 v-else class="bid-card__title text-subtitle-1 font-weight-semibold">
        <router-link :to="`/bids/${bid.bidNoticeNo}`" class="bid-card__link">
          {{ bid.title }}
        </router-link>
      </h3>
      <span v-if="changed && decorative" class="bid-card__changed">변경됨</span>
      <router-link
        v-else-if="changed"
        :to="{ path: `/bids/${bid.bidNoticeNo}`, hash: '#bid-changes' }"
        class="bid-card__changed"
        aria-label="변경됨, 변경 내역 보기"
      >
        변경됨
      </router-link>
    </div>

    <p v-if="bid.demandAgencyName" class="bid-card__agency text-body-2 text-grey-darken-1 mt-1">
      {{ bid.demandAgencyName }}
    </p>

    <v-divider class="my-3" />

    <p class="bid-card__text ui-num text-body-2">{{ price }}</p>
    <p class="bid-card__text ui-num text-body-2 font-weight-bold mt-1">{{ deadline }}</p>
  </v-card>
</template>

<style scoped>
.bid-card {
  position: relative;
  min-width: 0;
}

/* FR-BID-01.20 A1: 칩 글자도 14px 아래로 내려가지 않는다 (Vuetify x-small 칩은 10px). 칩 높이는 글자에 맞춰 24px */
.bid-card :deep(.v-chip) {
  height: 24px;
  font-size: var(--fs-chip);
}

/* FR-BID-03.26 (#1696): 종류 · 협상 칩(UiChip)도 옆 칩과 같은 24px. 색 · 테두리 · 모서리 · 글자는 UiChip 그대로 */
.bid-card__kind,
.bid-card__negotiation {
  height: 24px;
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
  /* inherit은 링크(<a>)를 따라 각지므로 카드 모서리(6)와 같은 값으로 둔다 */
  border-radius: var(--radius-md);
}

/* 「변경됨」: 카드 전체 링크 위에 둔다 (하트처럼).
   FR-BID-03.26 (#1696): 모양은 보조 배지(UiChip soft, UiChangedBadge와 같은 값). 링크일 때만 마우스 올림 */
.bid-card__changed {
  position: relative;
  z-index: 2;
  display: inline-flex;
  align-items: center;
  flex: none;
  margin-top: -2px;
  padding: 2px 8px;
  border: 1px solid transparent;
  border-radius: var(--radius-xs);
  background: var(--bg);
  color: var(--sub);
  font-size: var(--fs-chip);
  font-weight: 700;
  line-height: 1.5;
  text-decoration: none;
  white-space: nowrap;
}

a.bid-card__changed:hover {
  background: var(--bg-hover);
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
