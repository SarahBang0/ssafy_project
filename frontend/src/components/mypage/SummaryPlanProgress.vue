<script setup>
import { computed } from 'vue'

import RetryNotice from '@/components/RetryNotice.vue'
import { PLAN_STAGES } from '@/utils/planStages'

// FR-MYPAGE-01.2 요약 ① 찜한 공고 진행: 보드 카드의 stage별 개수 5칸. 합 = 보드 카드 수 (마감 지난·취소 카드도 센다, 화면은 거르지 않는다).
// 칸마다 같은 길이의 막대를 두고, 개수가 1 이상인 칸만 진한 색이다 (0이면 연한 회색).
const props = defineProps({
  status: {
    type: String,
    required: true,
    validator: (value) => ['loading', 'error', 'ready'].includes(value),
  },
  // 07 GET /api/plans 응답 data. 불러오기 전·실패면 null.
  data: { type: Object, default: null },
  retrying: { type: Boolean, default: false },
})

const emit = defineEmits(['retry'])

const stages = computed(() => {
  const items = props.data?.items ?? []
  return PLAN_STAGES.map(({ value, title }) => ({
    value,
    title,
    count: items.filter((item) => item.stage === value).length,
  }))
})
const total = computed(() => stages.value.reduce((sum, stage) => sum + stage.count, 0))
const showing = computed(() => props.status === 'ready' && props.data !== null)
</script>

<template>
  <section data-testid="summary-plan" class="mb-8">
    <div class="d-flex align-center justify-space-between flex-wrap ga-2 mb-3">
      <h2 class="summary-plan__title">
        찜한 공고 진행<span v-if="showing" class="summary-plan__total">{{ ' ' }}{{ total }}건</span>
      </h2>
      <v-btn variant="text" size="small" class="font-weight-bold" to="/plans">
        입찰 진행 보드 열기 ›
      </v-btn>
    </div>

    <template v-if="status === 'error'">
      <RetryNotice
        message="찜한 공고 진행을 불러오지 못했어요"
        :retrying="retrying"
        @retry="emit('retry')"
      />
    </template>

    <template v-else-if="!showing">
      <div role="status">
        <span class="d-sr-only">찜한 공고 진행을 불러오는 중이에요</span>
      </div>
      <v-skeleton-loader boilerplate type="text" color="transparent" aria-hidden="true" />
    </template>

    <ul v-else class="summary-plan__stages">
      <!-- 확정 시안 C1: 칸마다 테두리 상자, 위에 얇은 막대(1건 이상이면 진하게), 이름 아래 큰 숫자 -->
      <li
        v-for="stage in stages"
        :key="stage.value"
        data-testid="plan-stage"
        class="summary-plan__cell"
        :class="{ 'summary-plan__cell--empty': stage.count === 0 }"
      >
        <div
          data-testid="plan-bar"
          :data-active="stage.count >= 1 ? 'true' : 'false'"
          :class="[
            'summary-plan__bar',
            stage.count >= 1 ? 'bg-grey-darken-4' : 'bg-grey-lighten-2',
          ]"
        />
        <p class="summary-plan__text">
          <span data-testid="plan-stage-name" class="summary-plan__stage-name">{{
            stage.title
          }}</span
          >{{ ' '
          }}<span data-testid="plan-stage-count" class="summary-plan__stage-count">{{
            stage.count
          }}</span>
        </p>
      </li>
    </ul>
  </section>
</template>

<style scoped>
.summary-plan__stages {
  display: grid;
  grid-template-columns: repeat(5, minmax(0, 1fr));
  gap: 8px;
  list-style: none;
  padding: 0;
}

.summary-plan__title {
  font-size: 1.125rem;
  font-weight: 700;
  color: var(--ink);
}

.summary-plan__total {
  color: var(--sub);
}

.summary-plan__cell {
  overflow: hidden;
  border: 1px solid var(--border);
  border-radius: var(--radius-sm);
  background: var(--white);
}

.summary-plan__cell--empty {
  background: var(--bg);
}

.summary-plan__bar {
  height: 3px;
}

.summary-plan__text {
  padding: 10px 14px 12px;
  font-size: 0.8125rem;
  color: var(--sub);
}

.summary-plan__stage-name {
  display: block;
}

.summary-plan__stage-count {
  display: block;
  margin-top: 4px;
  font-size: 1.375rem;
  font-weight: 700;
  color: var(--ink);
}

/* Vuetify xs(600px 미만): 다섯 칸 모두 이름 / 숫자 두 줄 */
@media (max-width: 599.98px) {
  .summary-plan__stage-name,
  .summary-plan__stage-count {
    display: block;
  }
}
</style>
