<script setup>
import { computed } from 'vue'

import UiChangedBadge from '@/components/ui/UiChangedBadge.vue'
import UiChip from '@/components/ui/UiChip.vue'
import UiDday from '@/components/ui/UiDday.vue'
import { formatDeadline } from '@/utils/dateText'
import { formatPrice } from '@/utils/moneyText'

// 공고 한 줄 (확정 시안 B1 · B2, FR-BID-02.22). 07 BidSummary 하나를 그린다. BidCard와 같은 값 · 이벤트를 받는다.
// 왼쪽 D-day(맞춤이면 위에 「n개 일치」), 가운데 대분류 · 협상 · 「변경됨」 · 제목 · 기관 · 공고번호, 오른쪽 금액 · 마감 · 하트.
// 「등록공고」(noticeKind) 배지는 없고 찜은 하트 아이콘 하나다 (D-94 4절).
// 시안의 대분류 칩은 07 BidSummary에 분류 필드가 없어 그리지 않는다 (서버 값이 생기면 이 자리에 넣는다).
const props = defineProps({
  bid: { type: Object, required: true },
  now: { type: Date, default: () => new Date() },
  // 하트 표시 (FR-WATCH-01.7). 동작은 부모가 한다. watched를 안 주면 bid.watched를 따른다.
  watched: { type: Boolean, default: undefined },
  watchBusy: { type: Boolean, default: false },
  // 찜 실패 문구. 없으면 null (문구 자리는 늘 둔다)
  watchMessage: { type: String, default: null },
  // 맞춤 점수 (관심 키워드 · 분류 일치 수, D-74). 1 이상이면 왼쪽에 「n개 일치」
  score: { type: Number, default: null },
  // FR-BID-05 변경 내역이 있는 공고
  changed: { type: Boolean, default: false },
})

const emit = defineEmits(['toggle-watch'])

const isWatched = computed(() => props.watched ?? props.bid.watched)
const deadline = computed(() => formatDeadline(props.bid.closeAt, props.now))
// 「추정가격 1억 2,000만원」 → 이름(작은 글자)과 금액(굵게)으로 나눈다. 「금액 미공개」는 이름이 없다.
const price = computed(() => {
  const text = formatPrice(props.bid.estimatedPrice, props.bid.budgetAmount)
  const [label, ...rest] = text.split(' ')
  return rest.length && label !== '금액'
    ? { label, amount: rest.join(' ') }
    : { label: null, amount: text }
})
</script>

<template>
  <article class="bid-row">
    <div class="bid-row__left">
      <p v-if="score >= 1" class="bid-row__score">
        <strong class="bid-row__score-num">{{ score }}</strong
        >개 일치
      </p>
      <UiDday :close-at="bid.closeAt" :now="now" />
    </div>

    <div class="bid-row__main">
      <div v-if="bid.isNegotiation || changed" class="d-flex flex-wrap align-center ga-1 mb-1">
        <UiChip v-if="bid.isNegotiation" tone="soft">협상</UiChip>
        <UiChangedBadge v-if="changed" :bid-no="bid.bidNoticeNo" class="bid-row__over" />
      </div>
      <h3 class="bid-row__title">
        <router-link :to="`/bids/${bid.bidNoticeNo}`" class="bid-row__link">
          {{ bid.title }}
        </router-link>
      </h3>
      <p class="bid-row__meta">
        <span v-if="bid.demandAgencyName">{{ bid.demandAgencyName }} · </span>공고번호
        {{ bid.bidNoticeNo }}
      </p>
    </div>

    <div class="bid-row__right">
      <p v-if="price.label" class="bid-row__price-label">{{ price.label }}</p>
      <p class="bid-row__price">{{ price.amount }}</p>
      <p class="bid-row__deadline">{{ deadline }}</p>
    </div>

    <div class="bid-row__watch">
      <v-btn
        class="bid-row__heart bid-row__over"
        :icon="isWatched ? 'mdi-heart' : 'mdi-heart-outline'"
        :aria-label="isWatched ? '찜 해제' : '찜하기'"
        :aria-busy="watchBusy ? 'true' : undefined"
        variant="text"
        size="small"
        @click="emit('toggle-watch', bid.bidNoticeNo)"
      />
      <span class="bid-row__message" data-testid="watch-message" aria-live="polite">{{
        watchMessage
      }}</span>
    </div>
  </article>
</template>

<style scoped>
.bid-row {
  position: relative;
  display: grid;
  grid-template-columns: 64px minmax(0, 1fr) auto 44px;
  gap: 16px;
  align-items: center;
  padding: 20px 8px 20px 16px;
  border-bottom: 1px solid var(--line);
}

.bid-row:hover {
  background: var(--bg2);
}

.bid-row__left {
  display: flex;
  flex-direction: column;
  align-items: center;
  gap: 4px;
}

.bid-row__score {
  font-size: 0.75rem;
  font-weight: 700;
  color: var(--accent-strong);
  white-space: nowrap;
}

.bid-row__score-num {
  display: block;
  font-size: 1.5rem;
  line-height: 1.1;
  text-align: center;
  color: var(--ink);
}

.bid-row__main {
  min-width: 0;
}

.bid-row__title {
  font-size: 1rem;
  font-weight: 700;
  line-height: 1.4;
  color: var(--ink);
  overflow-wrap: anywhere;
}

.bid-row__link {
  color: inherit;
  text-decoration: none;
}

/* 제목 링크를 줄 전체로 넓힌다. 하트 · 「변경됨」은 그 위에 둔다 */
.bid-row__link::after {
  content: '';
  position: absolute;
  inset: 0;
}

.bid-row__link:focus-visible::after {
  outline: 2px solid var(--accent);
  outline-offset: -2px;
}

.bid-row__over {
  position: relative;
  z-index: 2;
}

.bid-row__meta {
  margin-top: 4px;
  font-size: 0.75rem;
  color: var(--sub);
  overflow-wrap: anywhere;
}

.bid-row__right {
  text-align: right;
  white-space: nowrap;
}

.bid-row__price-label {
  font-size: 0.6875rem;
  color: var(--mute);
}

.bid-row__price {
  font-size: 1rem;
  font-weight: 700;
  color: var(--ink);
}

.bid-row__deadline {
  font-size: 0.75rem;
  color: var(--ink);
}

.bid-row__watch {
  display: flex;
  flex-direction: column;
  align-items: center;
}

.bid-row__heart {
  color: var(--ink);
}

.bid-row__message {
  font-size: 0.6875rem;
  color: var(--danger);
  text-align: center;
}

/* 360px: 금액 · 마감은 제목 아래로 내린다 */
@media (max-width: 599.98px) {
  .bid-row {
    grid-template-columns: 52px minmax(0, 1fr) 40px;
    gap: 10px;
    padding-inline: 4px;
  }

  .bid-row__right {
    grid-column: 2;
    grid-row: 2;
    text-align: left;
  }

  .bid-row__watch {
    grid-column: 3;
    grid-row: 1;
  }
}
</style>
