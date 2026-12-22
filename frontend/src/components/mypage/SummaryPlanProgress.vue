<script setup>
import { computed } from 'vue'

import RetryNotice from '@/components/RetryNotice.vue'
import UiMoreLink from '@/components/ui/UiMoreLink.vue'
import { PLAN_STAGES } from '@/utils/planStages'

// FR-MYPAGE-01.2 요약 ① 찜한 공고 진행: 보드 카드의 stage별 개수 5칸. 합 = 보드 카드 수 (마감 지난·취소 카드도 센다, 화면은 거르지 않는다).
// FR-MYPAGE-01.30: 칸마다 이름은 왼쪽 아래, 개수는 오른쪽 아래(큰 글자). 0건 칸은 숫자가 옅다. 600px 미만은 3칸 + 2칸.
// FR-MYPAGE-01.31: 칸 높이 76px(600px 미만 60px). FR-MYPAGE-01.32: 흰 바탕, 숫자 쪽(오른쪽) 여백을 이름 쪽보다 넓게.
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
// 세 자리 수 이상인 칸이 있는지 (좁은 폭에서 숫자 크기와 줄 나눔을 바꾼다, FR-MYPAGE-01.32 3-6)
const long = computed(() => stages.value.some((stage) => stage.count >= 100))
const showing = computed(() => props.status === 'ready' && props.data !== null)
</script>

<template>
  <section data-testid="summary-plan" class="summary-plan mb-8">
    <div class="d-flex align-center justify-space-between flex-wrap ga-2 mb-3">
      <h2 class="summary-plan__title">
        찜한 공고 진행<span v-if="showing" class="summary-plan__total ui-num"
          >{{ ' ' }}{{ total }}건</span
        >
      </h2>
      <UiMoreLink to="/plans">입찰 진행 보드 열기</UiMoreLink>
    </div>

    <template v-if="status === 'error'">
      <RetryNotice
        message="찜한 공고 진행을 불러오지 못했습니다"
        :retrying="retrying"
        @retry="emit('retry')"
      />
    </template>

    <template v-else-if="!showing">
      <div role="status">
        <span class="d-sr-only">찜한 공고 진행을 불러오는 중입니다</span>
      </div>
      <v-skeleton-loader boilerplate type="text" color="transparent" aria-hidden="true" />
    </template>

    <ul v-else class="summary-plan__stages" :class="{ 'summary-plan__stages--long': long }">
      <!-- 확정 시안 C1: 칸마다 테두리 상자, 이름 왼쪽 아래 · 큰 숫자 오른쪽 아래 (FR-MYPAGE-01.30). 위 청록 막대는 뺐다 (FR-MYPAGE-01.15 디자이너 검수 2차). 0건 칸은 숫자를 옅게 -->
      <li
        v-for="stage in stages"
        :key="stage.value"
        data-testid="plan-stage"
        class="summary-plan__cell"
        :class="{ 'summary-plan__cell--empty': stage.count === 0 }"
      >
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
/* 아래 @container가 화면이 아니라 이 구역의 폭을 본다 (왼쪽 메뉴가 있으면 화면이 넓어도 칸이 좁다) */
.summary-plan {
  container-type: inline-size;
}

.summary-plan__stages {
  display: grid;
  /* 평소에는 같은 폭이고, 세 자리 수처럼 내용이 안 들어갈 때만 그 열이 넓어진다 */
  grid-template-columns: repeat(5, minmax(min-content, 1fr));
  gap: 8px;
  list-style: none;
  padding: 0;
}

.summary-plan__title {
  font-size: var(--fs-section);
  font-weight: 700;
  color: var(--ink);
}

.summary-plan__total {
  color: var(--sub);
}

.summary-plan__cell {
  display: flex;
  flex-direction: column;
  justify-content: flex-end;
  min-height: 76px;
  overflow: hidden;
  border: 1px solid var(--card-border);
  border-radius: var(--radius-md);
  /* FR-MYPAGE-01.32 3-3: 01.31의 왼쪽 위 그라데이션을 빼고 흰 바탕만 */
  background: var(--white);
  box-shadow: var(--shadow-card);
}

/* 디자인 시안 v2 C1: 0건 칸은 숫자를 옅게 */
.summary-plan__cell--empty .summary-plan__stage-count {
  color: var(--placeholder);
}

/* 이름과 개수는 늘 한 줄이고 칸 바닥에서 기준선을 맞춘다 */
.summary-plan__text {
  display: flex;
  align-items: baseline;
  justify-content: space-between;
  gap: 8px; /* 이름과 숫자는 어느 폭에서나 8px 이상 (FR-MYPAGE-01.32 3-6) */
  /* FR-MYPAGE-01.32 3-4: 큰 숫자가 모서리에 붙어 보이지 않게 오른쪽을 더 넓게, 아래도 조금 띄운다 */
  padding: 12px 24px 16px 16px;
  font-size: var(--fs-meta);
  color: var(--sub);
}

.summary-plan__stage-name {
  white-space: nowrap;
}

.summary-plan__stage-count {
  margin-left: auto;
  font-size: var(--fs-stage-count);
  font-weight: 700;
  line-height: 1.2;
  color: var(--ink);
}

/* Vuetify xs(600px 미만): 3칸 + 2칸 두 줄 */
@media (max-width: 599.98px) {
  .summary-plan__stages {
    grid-template-columns: repeat(3, minmax(min-content, 1fr));
  }

  .summary-plan__cell {
    min-height: 60px;
  }
}

/* 칸이 좁은 폭: 개수가 이름 옆에 들어가게 다섯 칸 모두 여백과 개수 글자를 줄인다 */
@container (max-width: 699.98px) {
  .summary-plan__text {
    padding: 10px 16px 12px 12px;
  }

  .summary-plan__stage-count {
    font-size: 24px;
    letter-spacing: -0.03em;
  }
}

/* FR-MYPAGE-01.32 3-4: 휴대폰 폭은 숫자를 조금 더 줄인다 (위 @container보다 뒤에 둔다) */
@media (max-width: 599.98px) {
  .summary-plan__stage-count {
    font-size: 22px;
  }
}

/* FR-MYPAGE-01.32 3-6: 세 자리 수가 있고 칸이 좁을 때만 숫자를 줄이고, 더 좁으면 3칸 + 2칸으로 나눠
   이름과 숫자 사이 8px를 지키면서 오른쪽으로 넘치지 않게 한다 */
@container (max-width: 699.98px) {
  .summary-plan__stages--long .summary-plan__stage-count {
    font-size: 22px;
  }
}

@container (max-width: 559.98px) {
  .summary-plan__stages--long {
    grid-template-columns: repeat(3, minmax(min-content, 1fr));
  }
}

@container (max-width: 339.98px) {
  .summary-plan__stages--long .summary-plan__stage-count {
    font-size: 20px;
  }
}
</style>
