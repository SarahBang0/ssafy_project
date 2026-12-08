<script setup>
import { computed } from 'vue'

import DdayChip from '@/components/DdayChip.vue'
import RetryNotice from '@/components/RetryNotice.vue'
import { formatCollectedAt } from '@/utils/dateText'
import { formatPrice } from '@/utils/moneyText'

// FR-MYPAGE-01.3 요약 ④ 왼쪽 박스 「곧 나올 사전규격」: 서버 순서 그대로 줄(서버가 3건까지 준다). 하트·찜 없음.
// 빈 문구는 조건 상태(conditionsState)로 가른다 (정한 것 6·22번).
const props = defineProps({
  status: {
    type: String,
    required: true,
    validator: (value) => ['loading', 'error', 'ready'].includes(value),
  },
  // 07 GET /api/pre-specs/recommended 응답 data. 불러오기 전·실패면 null.
  data: { type: Object, default: null },
  // 조건 응답 상태: 아직 안 옴 · 실패 · 조건이 비었음 · 조건이 있음
  conditionsState: {
    type: String,
    required: true,
    validator: (value) => ['pending', 'failed', 'empty', 'has'].includes(value),
  },
  // 의견 마감 칩의 계산 기준 (화면이 열 때 한 번 만든 값)
  now: { type: Date, required: true },
  retrying: { type: Boolean, default: false },
})

const emit = defineEmits(['retry'])

const SKELETON_COUNT = 3
const EMPTY_TEXTS = {
  pending: '확인하는 중입니다',
  failed: '표시할 사전규격이 없습니다',
  empty: '조건을 저장하면 보입니다',
  has: '조건에 맞는 사전규격이 없습니다',
}

const showing = computed(() => props.status === 'ready' && props.data !== null)
const rows = computed(() => props.data?.items ?? [])
const collectedText = computed(() => formatCollectedAt(props.data?.collectedAt ?? null))
// 「수요기관 · 금액」 (수요기관이 null이면 금액만)
function metaText(item) {
  const price = formatPrice(null, item.budgetAmount)
  return item.demandAgencyName ? `${item.demandAgencyName} · ${price}` : price
}

const emptyText = computed(() => EMPTY_TEXTS[props.conditionsState])
</script>

<template>
  <section data-testid="summary-pre-specs" class="summary-box pa-4 h-100">
    <div class="d-flex align-center flex-wrap ga-2 mb-3">
      <h2 class="summary-box__title">곧 나올 사전규격</h2>
      <v-chip
        v-if="collectedText"
        data-testid="pre-specs-collected-at"
        size="small"
        variant="outlined"
      >
        {{ collectedText }}
      </v-chip>
    </div>

    <RetryNotice
      v-if="status === 'error'"
      message="사전규격을 불러오지 못했습니다"
      :retrying="retrying"
      @retry="emit('retry')"
    />

    <template v-else-if="!showing">
      <div role="status">
        <span class="d-sr-only">사전규격을 불러오는 중입니다</span>
      </div>
      <div aria-hidden="true">
        <v-skeleton-loader v-for="n in SKELETON_COUNT" :key="n" type="list-item-two-line" />
      </div>
    </template>

    <template v-else>
      <ul v-if="rows.length >= 1" class="summary-box__rows">
        <li v-for="item in rows" :key="item.preSpecNo" class="summary-box__row">
          <router-link
            to="/recommended/pre-specs"
            data-testid="pre-spec-row"
            class="summary-box__link d-flex align-center justify-space-between ga-3 py-3"
          >
            <span class="summary-box__main">
              <span class="d-block summary-box__row-title">{{ item.title }}</span>
              <span class="d-block summary-box__row-meta">
                {{ metaText(item) }}
              </span>
            </span>
            <DdayChip
              class="flex-shrink-0"
              :close-at="item.opinionCloseAt"
              :now="now"
              prefix="의견 "
            />
          </router-link>
        </li>
      </ul>
      <p v-else-if="conditionsState === 'pending'" role="status" class="summary-box__empty py-3">
        {{ emptyText }}
      </p>
      <p v-else class="summary-box__empty py-3">{{ emptyText }}</p>
    </template>

    <v-btn variant="text" size="small" class="font-weight-bold mt-2" to="/recommended/pre-specs">
      사전규격 전체 보기 ›
    </v-btn>
  </section>
</template>

<style scoped>
.summary-box {
  min-width: 0;
  border: 1px solid var(--card-border);
  border-radius: var(--radius-md);
  background: var(--white);
  box-shadow: var(--shadow-card);
}

/* 디자인 시안 v2 C1: 상자 제목 · 줄 글자 크기 (1440 두 단계) */
.summary-box__title {
  font-size: var(--fs-card-title);
  font-weight: 700;
}

.summary-box__row-title {
  font-size: var(--fs-small);
  font-weight: 700;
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
</style>
