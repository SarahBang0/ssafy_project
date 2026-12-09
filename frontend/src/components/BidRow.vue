<script setup>
import { computed } from 'vue'

import UiChangedBadge from '@/components/ui/UiChangedBadge.vue'
import UiHeart from '@/components/ui/UiHeart.vue'
import UiChip from '@/components/ui/UiChip.vue'
import UiDday from '@/components/ui/UiDday.vue'
import { formatDeadline } from '@/utils/dateText'
import { formatPrice } from '@/utils/moneyText'

// 공고 한 줄 (확정 시안 B1 · B2, FR-BID-02.22 · 디자인 시안 v2 377:4126 · 377:4609, FR-BID-02.23).
// D-day는 늘 제목 바로 위 칩 줄 맨 앞이다 (디자이너 검수 12/08, FR-MYPAGE-01.11). 왼쪽 칸은 맞춤 「n개 일치」가 있을 때만 있고, 없으면 왼쪽에 빈 칸이 없다.
// 점수는 100점이 아니라 일치 수 그대로다. 07 BidSummary 하나를 그린다. BidCard와 같은 값 · 이벤트를 받는다.
// (맞춤이면 왼쪽 「n개 일치」), 가운데 D-day · 협상 · 「변경됨」 · 제목 · 기관 · 공고번호, 오른쪽 금액 · 마감 · 하트.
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

const hasScore = computed(() => props.score >= 1)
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
  <article class="bid-row" :class="{ 'bid-row--score': hasScore }">
    <div v-if="hasScore" class="bid-row__left">
      <p class="bid-row__score">
        <strong class="bid-row__score-num ui-num">{{ score }}</strong
        >개 일치
      </p>
    </div>

    <div class="bid-row__main">
      <div class="bid-row__chips d-flex flex-wrap align-center">
        <UiDday :close-at="bid.closeAt" :now="now" class="bid-row__dday" />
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
      <UiHeart
        class="bid-row__heart bid-row__over"
        :watched="isWatched"
        :busy="watchBusy"
        :aria-label="isWatched ? '찜 해제' : '찜하기'"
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
  grid-template-columns: minmax(0, 1fr) auto var(--row-heart);
  gap: 20px;
  align-items: center;
  min-height: 124px;
  padding: 20px 6px 20px 0;
  border-bottom: 1px solid var(--line);
}

.bid-row--score {
  grid-template-columns: 74px minmax(0, 1fr) auto var(--row-heart);
}

.bid-row:hover {
  background: var(--white);
}

.bid-row__left {
  display: flex;
  flex-direction: column;
  align-items: center;
  gap: 4px;
}

/* D-day 칩: 칩 줄의 다른 칩과 같은 높이, 숫자 폭 맞춤 */
.bid-row__dday {
  font-variant-numeric: tabular-nums;
}

.bid-row__score {
  font-size: var(--fs-meta);
  font-weight: 700;
  color: var(--accent-strong);
  white-space: nowrap;
}

.bid-row__score-num {
  display: block;
  font-size: var(--fs-score);
  line-height: 1.1;
  text-align: center;
  color: var(--ink);
}

.bid-row__main {
  min-width: 0;
}

.bid-row__chips {
  gap: 6px;
  margin-bottom: 6px;
}

.bid-row__title {
  font-size: var(--fs-row-title);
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
  margin-top: 6px;
  font-size: var(--fs-small);
  color: var(--sub);
  overflow-wrap: anywhere;
}

.bid-row__right {
  text-align: right;
  white-space: nowrap;
}

.bid-row__price-label {
  font-size: var(--fs-chip);
  color: var(--mute);
}

.bid-row__price {
  font-variant-numeric: tabular-nums;
  font-size: var(--fs-price);
  font-weight: 700;
  line-height: 1.4;
  color: var(--ink);
}

.bid-row__deadline {
  font-variant-numeric: tabular-nums;
  font-size: var(--fs-small);
  color: var(--ink);
}

.bid-row__watch {
  display: flex;
  flex-direction: column;
  align-items: center;
}

.bid-row__message {
  font-size: var(--fs-chip);
  color: var(--danger);
  text-align: center;
}

/* 360px: 금액 · 마감은 제목 아래로 내린다 */
@media (max-width: 599.98px) {
  .bid-row {
    grid-template-columns: minmax(0, 1fr) var(--row-heart);
    gap: 10px;
    min-height: 0;
    padding: 16px 0;
  }

  .bid-row--score {
    grid-template-columns: 52px minmax(0, 1fr) var(--row-heart);
  }

  .bid-row__right {
    grid-column: 1;
    grid-row: 2;
    text-align: left;
  }

  .bid-row--score .bid-row__right {
    grid-column: 2;
  }

  .bid-row__watch {
    grid-column: 2;
    grid-row: 1;
  }

  .bid-row--score .bid-row__watch {
    grid-column: 3;
  }
}
</style>
