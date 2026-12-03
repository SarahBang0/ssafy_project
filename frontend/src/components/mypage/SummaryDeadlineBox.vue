<script setup>
import { computed } from 'vue'

import DdayChip from '@/components/DdayChip.vue'
import RetryNotice from '@/components/RetryNotice.vue'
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
  pending: '확인하는 중이에요',
  failed: '표시할 공고가 없어요',
  empty: '조건을 저장하면 보여요',
  has: '3일 안에 마감되는 공고가 없어요',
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

const emptyText = computed(() => EMPTY_TEXTS[props.conditionsState])
</script>

<template>
  <section data-testid="summary-deadlines" class="summary-box pa-4 h-100">
    <div class="d-flex align-center flex-wrap ga-2 mb-3">
      <h2 class="text-h6 font-weight-bold">마감이 가까운 맞춤 공고</h2>
      <span class="text-body-2 text-medium-emphasis">D-3 이내</span>
    </div>

    <RetryNotice
      v-if="status === 'error'"
      message="공고를 불러오지 못했어요"
      :retrying="retrying"
      @retry="emit('retry')"
    />

    <template v-else-if="!showing">
      <div role="status">
        <span class="d-sr-only">마감이 가까운 맞춤 공고를 불러오는 중이에요</span>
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
          <DdayChip class="flex-shrink-0" :close-at="item.closeAt" :now="now" />
          <span class="summary-box__main flex-grow-1">
            <router-link
              :to="`/bids/${item.bidNoticeNo}`"
              class="summary-box__link d-block text-subtitle-2 font-weight-bold"
            >
              {{ item.title }}
            </router-link>
            <span class="d-block text-caption text-medium-emphasis">
              {{ metaText(item) }}
            </span>
          </span>
          <v-chip
            v-if="item.score >= 1"
            data-testid="score-chip"
            class="flex-shrink-0"
            size="x-small"
            label
            color="grey-darken-4"
            variant="flat"
          >
            {{ item.score }}개 일치
          </v-chip>
        </li>
      </ul>
      <p
        v-else-if="conditionsState === 'pending'"
        role="status"
        class="text-body-2 text-medium-emphasis py-3"
      >
        {{ emptyText }}
      </p>
      <p v-else class="text-body-2 text-medium-emphasis py-3">{{ emptyText }}</p>
    </template>

    <v-btn variant="text" size="small" class="font-weight-bold mt-2" to="/recommended?sort=closeAt">
      마감순으로 보기 →
    </v-btn>
  </section>
</template>

<style scoped>
.summary-box {
  min-width: 0;
  border: 1px solid rgb(var(--v-theme-on-surface), 0.12);
  border-radius: 8px;
}

.summary-box__rows {
  list-style: none;
  padding: 0;
}

.summary-box__row + .summary-box__row {
  border-top: 1px solid rgb(var(--v-theme-on-surface), 0.12);
}

.summary-box__link {
  color: inherit;
  text-decoration: none;
}

.summary-box__main {
  min-width: 0;
  overflow-wrap: anywhere;
}
</style>
