<script setup>
import { computed } from 'vue'

import UiChangedBadge from '@/components/ui/UiChangedBadge.vue'
import UiHeart from '@/components/ui/UiHeart.vue'
import UiChip from '@/components/ui/UiChip.vue'
import UiDday from '@/components/ui/UiDday.vue'
import MatchedConditionChips from '@/components/recommended/MatchedConditionChips.vue'
import { toMatchedConditions } from '@/utils/matchedConditions'
import { NEGOTIATION_TEXT } from '@/utils/bidChipText'
import { formatDeadline } from '@/utils/dateText'
import { formatPrice } from '@/utils/moneyText'

// 공고 한 줄 (확정 시안 B1 · B2, FR-BID-02.22 · 디자인 시안 v2 377:4126 · 377:4609, FR-BID-02.23).
// FR-MYPAGE-01.13 (디자이너 검수 2차): 3칸이다. 왼쪽 고정 폭 칸에 D-day(맞춤이면 그 아래 「n개 일치」),
// 가운데 칩(협상 · 변경됨)과 제목을 한 줄에 + 정보 줄, 오른쪽 금액 · 마감 · 하트. 칩을 제목 위 따로 줄로 쌓지 않는다.
// FR-MATCH-02.5: 맞춤이면 「n개 일치」의 n은 점수가 아니라 맞은 조건 칩 개수(맞은 키워드 + 분류)이고, 맞은 조건이 0개면 둘 다 없다.
// FR-MATCH-02.6 M1(1.5차): 왼쪽 칸은 D-day만, 「n개 일치」와 칩 묶음은 제목 바로 위 작은 청록 한 줄이다. 07 BidSummary 하나를 그린다. BidCard와 같은 값 · 이벤트를 받는다.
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
  // 맞춤 공고 탭이 넘기는 맞은 키워드 · 분류 (FR-MATCH-02.5). 안 주면(홈 · 검색) 「n개 일치」와 칩이 없다
  matchedKeywords: { type: Array, default: undefined },
  matchedCategory: { type: String, default: undefined },
  // FR-BID-05 변경 내역이 있는 공고
  changed: { type: Boolean, default: false },
})

const emit = defineEmits(['toggle-watch'])

const conditions = computed(() => toMatchedConditions(props.matchedKeywords, props.matchedCategory))
const hasScore = computed(() => conditions.value.length >= 1)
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
    <div class="bid-row__left">
      <UiDday :close-at="bid.closeAt" :now="now" class="bid-row__dday" />
    </div>

    <div class="bid-row__main">
      <!-- FR-MATCH-02.6 M1: 맞춤이면 제목 바로 위 작은 청록 한 줄 「n개 일치 [칩 …]」 -->
      <div v-if="hasScore" class="bid-row__match">
        <span class="bid-row__score"
          ><strong class="bid-row__score-num ui-num">{{ conditions.length }}</strong
          >개 일치</span
        >
        <MatchedConditionChips :conditions="conditions" class="bid-row__matched" />
      </div>
      <div class="bid-row__head">
        <span v-if="bid.isNegotiation || changed" class="bid-row__chips">
          <!-- FR-BID-03.24: 「협상」 → 「협상 계약」 (상세 · 홈 카드와 같은 이름) -->
          <UiChip v-if="bid.isNegotiation" tone="soft">{{ NEGOTIATION_TEXT }}</UiChip>
          <UiChangedBadge v-if="changed" :bid-no="bid.bidNoticeNo" class="bid-row__over" />
        </span>
        <h3 class="bid-row__title">
          <router-link :to="`/bids/${bid.bidNoticeNo}`" class="bid-row__link">
            {{ bid.title }}
          </router-link>
        </h3>
      </div>
      <p class="bid-row__meta">
        <span class="bid-row__meta-text"
          ><span v-if="bid.demandAgencyName">{{ bid.demandAgencyName }} · </span>공고번호
          {{ bid.bidNoticeNo }}</span
        >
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
  grid-template-columns: var(--row-left) minmax(0, 1fr) auto var(--row-heart);
  gap: 20px;
  align-items: center;
  /* 목록 화면은 한 쪽 8줄이 한 화면에 들어가도록 줄을 낮춘다 (FR-BID-02.25, --bid-row-min · --bid-row-pad-y). 홈은 그대로 124 */
  min-height: var(--bid-row-min, 124px);
  padding: var(--bid-row-pad-y, 20px) 6px var(--bid-row-pad-y, 20px) 0;
  border-bottom: 1px solid var(--line);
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

/* FR-MATCH-02.6 M1: 제목 위 작은 청록 한 줄. 숫자와 「개 일치」가 한 덩어리, 칩은 작게 이어 붙는다 */
.bid-row__match {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  gap: 2px 8px;
  margin-bottom: 4px;
}

.bid-row__score {
  font-size: calc(var(--fs-meta) - 1px);
  font-weight: 700;
  color: var(--accent-deep);
  white-space: nowrap;
}

.bid-row__score-num {
  font-weight: 700;
  color: inherit;
}

.bid-row__match :deep(.matched-chips__chip) {
  font-size: calc(var(--fs-chip) - 2px);
}

.bid-row__main {
  min-width: 0;
}

/* 칩은 제목 글줄 맨 앞에 붙는다. 제목이 길면 칩 아래로 감싸 흐르고, 칩이 따로 한 줄을 차지하지 않는다 */
.bid-row__chips {
  display: inline-flex;
  align-items: center;
  gap: 6px;
  margin-right: 8px;
  vertical-align: 2px;
}

.bid-row__head .bid-row__title {
  display: inline;
}

.bid-row__title {
  font-size: var(--fs-row-title);
  font-weight: 600;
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

/* FR-BID-03.26 (#1696): 칩 줄 안에서는 협상 칩과 같은 높이 · 같은 줄에 놓인다 (제목 옆용 올림을 없앤다) */
.bid-row__chips .ui-changed-badge {
  margin-top: 0;
}

.bid-row__meta {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  gap: 2px 8px;
  margin-top: 6px;
  font-size: var(--fs-small);
  color: var(--sub);
  overflow-wrap: anywhere;
}

.bid-row__meta-text {
  min-width: 0;
}

/* 맞은 조건 칩은 정보 줄 끝에 이어 붙고, 자리가 없으면 다음 줄로 간다. 제목 링크 위에 둔다 */
.bid-row__matched {
  position: relative;
  z-index: 2;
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
  font-weight: 500;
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
    grid-template-columns: var(--row-left) minmax(0, 1fr) var(--row-heart);
    gap: 10px;
    align-items: start;
    min-height: 0;
    padding: 16px 0;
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

/* 줄이 놓인 목록 상자 폭 기준 (BUG-1716). 금액 칸 135 · 왼쪽 58 · 하트 32 · 간격 60 · 여백 6 = 291에 제목 10자(130)를 더한 421px에 긴 금액 여유를 둔 460 미만. 상자에 container-type이 없는 곳은 위 @media가 맡는다 */
@container (max-width: 459.98px) {
  .bid-row {
    grid-template-columns: var(--row-left) minmax(0, 1fr) var(--row-heart);
    gap: 10px;
    align-items: start;
    min-height: 0;
    padding: 16px 0;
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
