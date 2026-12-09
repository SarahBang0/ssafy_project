<script setup>
// FR-BOARD-03.5 글 속 「연결된 공고」 카드 (디자인 시안 v2 377:7092, 글 보기 377:7024).
// 글 보기 응답의 bid(BOARD.md FR-BOARD-03 정한 것 7번) 하나를 그린다. bid가 없거나 공고번호가 없으면 아무것도 그리지 않는다.
// 카드 전체가 /bids/<bidNoticeNo> 링크다 (링크라 Enter로도 간다).
// 왼쪽 위 뱃지: 취소(status CANCELED)면 회색 「취소됨」, 마감이 지났으면 회색 「마감」, 아니면 공고 목록과 같은 D-day 칩.
// 마감 판단은 공고 목록과 같은 formatDday(closeAt, now)다. 정보 줄은 「수요기관 · 금액 · 마감」이고
// 금액은 공고 목록과 같은 formatPrice(추정가격, 없으면 배정예산), 마감은 formatDeadline이다. 없는 값은 빼고 구분점도 남기지 않는다.
import { computed } from 'vue'

import UiChip from '@/components/ui/UiChip.vue'
import UiDday from '@/components/ui/UiDday.vue'
import { formatDday, formatDeadline } from '@/utils/dateText'
import { formatPrice } from '@/utils/moneyText'

// formatPrice · formatDeadline이 값이 없을 때 돌려주는 글자. 카드에서는 이 글자 대신 칸을 뺀다
const PRICE_UNKNOWN = '금액 미공개'

const props = defineProps({
  bid: { type: Object, default: null },
  now: { type: Date, required: true },
})

const visible = computed(() => Boolean(props.bid?.bidNoticeNo))
const canceled = computed(() => props.bid?.status === 'CANCELED')
const closed = computed(() => formatDday(props.bid?.closeAt ?? null, props.now) === '마감')

const metaParts = computed(() => {
  const bid = props.bid
  if (!bid) return []
  const price = formatPrice(bid.estimatedPrice, bid.budgetAmount)
  return [
    bid.demandAgencyName || null,
    price === PRICE_UNKNOWN ? null : price,
    bid.closeAt ? formatDeadline(bid.closeAt, props.now) : null,
  ].filter(Boolean)
})
</script>

<template>
  <router-link
    v-if="visible"
    :to="`/bids/${bid.bidNoticeNo}`"
    class="post-bid-card"
    data-testid="post-bid-card"
  >
    <div class="post-bid-card__main">
      <div class="post-bid-card__chips">
        <UiChip v-if="canceled" tone="mute" data-testid="post-bid-state">취소됨</UiChip>
        <UiChip v-else-if="closed" tone="mute" data-testid="post-bid-state">마감</UiChip>
        <UiDday v-else :close-at="bid.closeAt" :now="now" class="post-bid-card__dday" />
        <UiChip tone="soft" class="post-bid-card__tag">
          <v-icon icon="mdi-link-variant" size="14" aria-hidden="true" />연결된 공고
        </UiChip>
      </div>
      <p class="post-bid-card__title">{{ bid.title }}</p>
      <p v-if="metaParts.length" class="post-bid-card__meta" data-testid="post-bid-meta">
        <template v-for="(part, index) in metaParts" :key="index"
          ><span v-if="index > 0" class="post-bid-card__dot" aria-hidden="true">·</span
          ><span>{{ part }}</span></template
        >
      </p>
    </div>
    <span class="post-bid-card__go">
      공고 보기<v-icon icon="mdi-chevron-right" size="16" aria-hidden="true" />
    </span>
  </router-link>
</template>

<style scoped>
.post-bid-card {
  display: flex;
  align-items: center;
  gap: 20px;
  padding: 17px 20px;
  border: 1px solid var(--card-border);
  border-radius: var(--radius-md);
  background: var(--white);
  box-shadow: var(--shadow-card);
  color: var(--ink);
  text-decoration: none;
}

.post-bid-card:hover .post-bid-card__title {
  text-decoration: underline;
}

.post-bid-card:focus-visible {
  outline: 2px solid var(--accent);
  outline-offset: 2px;
}

.post-bid-card__main {
  flex: 1 1 auto;
  min-width: 0;
}

.post-bid-card__chips {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  gap: 10px;
}

.post-bid-card__dday {
  font-variant-numeric: tabular-nums;
}

.post-bid-card__tag {
  font-weight: 500;
}

.post-bid-card__title {
  margin-top: 5px;
  font-size: var(--fs-card-title);
  font-weight: 700;
  line-height: 1.5;
  word-break: keep-all;
  overflow-wrap: anywhere;
}

.post-bid-card__meta {
  display: flex;
  flex-wrap: wrap;
  column-gap: 7px;
  font-size: var(--fs-small);
  line-height: 1.55;
  color: var(--sub);
}

.post-bid-card__dot {
  color: var(--placeholder);
}

.post-bid-card__go {
  display: inline-flex;
  flex: 0 0 auto;
  align-items: center;
  gap: 2px;
  font-size: var(--fs-small);
  font-weight: 700;
  white-space: nowrap;
}

@media (max-width: 599.98px) {
  .post-bid-card {
    flex-direction: column;
    align-items: stretch;
    gap: 10px;
    padding: 14px 16px;
  }

  .post-bid-card__go {
    align-self: flex-end;
  }
}
</style>
