<script setup>
import { computed } from 'vue'

import DdayChip from '@/components/DdayChip.vue'
import RetryNotice from '@/components/RetryNotice.vue'
import SummaryMoreLink from '@/components/mypage/SummaryMoreLink.vue'
import MatchedConditionChips from '@/components/recommended/MatchedConditionChips.vue'
import { toMatchedConditions } from '@/utils/matchedConditions'
import { formatDday } from '@/utils/dateText'
import { formatPrice } from '@/utils/moneyText'

// FR-MYPAGE-01.3 요약 ④ 오른쪽 박스 「마감이 가까운 맞춤 공고 · D-3 이내」: 응답 items에서 D-3 이내(D-day~D-3)만 서버 순서 그대로 최대 3줄.
// 날짜 판정은 formatDday(KST 날짜 차이)로 한다 (정한 것 5·25번). 건수는 어디에도 보이지 않는다.
// 빈 문구는 조건 상태(conditionsState)로 가른다 (정한 것 6·22번).
const props = defineProps({
  status: {
    type: String,
    required: true,
    validator: (value) => ['loading', 'error', 'ready'].includes(value),
  },
  // 07 GET /api/bids/recommended?sort=closeAt&size=3 응답 data. 불러오기 전·실패면 null.
  data: { type: Object, default: null },
  // 조건 응답 상태: 아직 안 옴 · 실패 · 조건이 비었음 · 조건이 있음
  conditionsState: {
    type: String,
    required: true,
    validator: (value) => ['pending', 'failed', 'empty', 'has'].includes(value),
  },
  // D-3 판정 기준 (화면이 열 때 한 번 만든 값)
  now: { type: Date, required: true },
  retrying: { type: Boolean, default: false },
})

const emit = defineEmits(['retry'])

const MAX_ROWS = 3
const SKELETON_COUNT = 3
const WITHIN_D3 = ['D-day', 'D-1', 'D-2', 'D-3']
const EMPTY_TEXTS = {
  pending: '확인하는 중입니다',
  failed: '표시할 공고가 없습니다',
  empty: '조건을 저장하면 보입니다',
  has: '3일 안에 마감되는 공고가 없습니다',
}

const showing = computed(() => props.status === 'ready' && props.data !== null)
const rows = computed(() =>
  (props.data?.items ?? [])
    .filter((item) => WITHIN_D3.includes(formatDday(item.closeAt, props.now)))
    .slice(0, MAX_ROWS),
)
// 「수요기관 · 금액」 (수요기관이 null이면 금액만)
function metaText(item) {
  const price = formatPrice(item.estimatedPrice, item.budgetAmount)
  return item.demandAgencyName ? `${item.demandAgencyName} · ${price}` : price
}

// 「n개 일치」 옆 맞은 조건 칩 (응답에 이름이 있을 때만, 맞춤 공고 목록과 같은 칩 묶음 · 앞 3개). 없으면 「n개 일치」만이다.
function conditionsOf(item) {
  return toMatchedConditions(item.matchedKeywords, item.matchedCategory)
}

const emptyText = computed(() => EMPTY_TEXTS[props.conditionsState])
</script>

<template>
  <section data-testid="summary-deadlines" class="summary-box py-4 h-100">
    <div class="d-flex align-center flex-wrap ga-2 mb-3">
      <h2 class="summary-box__title">마감이 가까운 맞춤 공고</h2>
      <span class="summary-box__row-meta">D-3 이내</span>
    </div>

    <RetryNotice
      v-if="status === 'error'"
      message="공고를 불러오지 못했습니다"
      :retrying="retrying"
      @retry="emit('retry')"
    />

    <template v-else-if="!showing">
      <div role="status">
        <span class="d-sr-only">마감이 가까운 맞춤 공고를 불러오는 중입니다</span>
      </div>
      <div aria-hidden="true">
        <v-skeleton-loader v-for="n in SKELETON_COUNT" :key="n" type="list-item-two-line" />
      </div>
    </template>

    <template v-else>
      <ul v-if="rows.length >= 1" class="summary-box__rows">
        <li
          v-for="item in rows"
          :key="`${item.bidNoticeNo}-${item.bidNoticeOrd}`"
          data-testid="deadline-row"
          class="summary-box__row d-flex align-center ga-3 py-3"
        >
          <span class="summary-box__main flex-grow-1">
            <!-- FR-MYPAGE-01.21 Z4-3: D-day는 제목 바로 앞 같은 줄 (제목이 길면 칩 다음부터 줄바꿈) -->
            <span class="summary-box__head" data-testid="deadline-head">
              <DdayChip
                class="summary-box__dday flex-shrink-0"
                :close-at="item.closeAt"
                :now="now"
              />
              <router-link
                :to="`/bids/${item.bidNoticeNo}`"
                class="summary-box__link summary-box__row-title"
              >
                {{ item.title }}
              </router-link>
            </span>
            <span class="d-block summary-box__row-meta ui-num">
              {{ metaText(item) }}
            </span>
          </span>
          <!-- Z4-3: 줄 오른쪽 끝 세로 가운데. 맞춤 공고 목록(FR-MATCH-02.6 M1)과 같은 작은 청록 글자 -->
          <span v-if="item.score >= 1" class="summary-box__match">
            <span data-testid="score-chip" class="summary-box__score"
              ><strong class="summary-box__score-num ui-num">{{ item.score }}</strong
              >개 일치</span
            >
            <MatchedConditionChips :conditions="conditionsOf(item)" class="summary-box__chips" />
          </span>
        </li>
      </ul>
      <p v-else-if="conditionsState === 'pending'" role="status" class="summary-box__empty py-3">
        {{ emptyText }}
      </p>
      <p v-else class="summary-box__empty py-3">{{ emptyText }}</p>
    </template>

    <SummaryMoreLink to="/recommended?sort=closeAt">마감순으로 보기 ›</SummaryMoreLink>
  </section>
</template>

<style scoped>
.summary-box {
  display: flex;
  flex-direction: column;
  row-gap: 8px;
  min-width: 0;
  /* FR-MYPAGE-01.21 Z4-1: 안쪽 좌우 24px (360은 16px) */
  padding-inline: 24px;
  border: 1px solid var(--card-border);
  border-radius: var(--radius-md);
  background: var(--white);
  box-shadow: var(--shadow-card);
}

@media (max-width: 599px) {
  .summary-box {
    padding-inline: 16px;
  }
}

/* 디자인 시안 v2 C1: 상자 제목 · 줄 글자 크기 (1440 두 단계) */
.summary-box__title {
  font-size: var(--fs-card-title);
  font-weight: 700;
}

.summary-box__row-title {
  font-size: var(--fs-small);
  font-weight: 600;
}

.summary-box__row-meta,
.summary-box__empty {
  font-size: var(--fs-meta);
  color: var(--mute);
}

.summary-box__rows {
  list-style: none;
  padding: 0;
}

.summary-box__row + .summary-box__row {
  border-top: 1px solid var(--line);
}

.summary-box__link {
  color: inherit;
  text-decoration: none;
}

.summary-box__main {
  min-width: 0;
  overflow-wrap: anywhere;
}

/* D-day 칩은 제목 글줄 맨 앞에 붙는다 (BidRow 칩과 같은 방식). 제목이 길면 칩 아래로 감싸 흐른다 */
.summary-box__dday {
  margin-right: 8px;
  vertical-align: 2px;
}

/* 줄 오른쪽 끝: 「n개 일치」 아래 회색 「#조건」 칩 (맞춤 공고 목록 BidRow의 .bid-row__score · 칩과 같은 크기 · 색) */
.summary-box__match {
  display: flex;
  flex: 0 1 auto;
  flex-direction: column;
  align-items: flex-end;
  gap: 2px;
  max-width: 45%;
  min-width: 0;
}

.summary-box__score {
  font-size: calc(var(--fs-meta) - 1px);
  font-weight: 700;
  color: var(--accent-deep);
  white-space: nowrap;
}

.summary-box__score-num {
  font-weight: 700;
  color: inherit;
}

.summary-box__chips {
  justify-content: flex-end;
}

.summary-box__chips :deep(.matched-chips__chip) {
  font-size: calc(var(--fs-chip) - 2px);
}
</style>
