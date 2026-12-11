<script setup>
import { computed } from 'vue'

import DdayChip from '@/components/DdayChip.vue'
import { stateChips } from '@/utils/planCardText'
import { PLAN_STAGES } from '@/utils/planStages'
import { checklistText, progressRatio } from '@/utils/planProgress'

// FR-PLAN-01.8 보드 카드. 07 PlanCard 하나를 그린다. 옮기기 API·끌어다 놓기·포기 확인은 부모(01.9~01.11) 몫이고,
// 카드는 open·move·give-up만 올린다. 구조: 눌러 열리는 본체(role="button")와 「…」·「단계 옮기기」 선택·문구 자리는 서로 형제다 (버튼 안에 버튼을 넣지 않는다).
const props = defineProps({
  card: { type: Object, required: true },
  // 현재 시각. 안 주면 카드를 그리는 때의 시각.
  now: { type: Date, default: () => new Date() },
  // 카드 안 작은 문구 (01.10이 채운다). 비면 빈 요소만 둔다.
  message: { type: String, default: '' },
})

const emit = defineEmits(['open', 'move', 'give-up'])

const STAGES = PLAN_STAGES

const isBid = computed(() => props.card.targetType === 'BID')
const stageTitle = computed(
  () => STAGES.find((stage) => stage.value === props.card.stage)?.title ?? props.card.stage,
)
const otherStages = computed(() => STAGES.filter((stage) => stage.value !== props.card.stage))
const showDetail = computed(() => isBid.value && Boolean(props.card.bidNoticeNo))

// 왼쪽 상태 칩 (내 찜 카드와 같은 빨간 테두리). 일반 카드는 없다.
const chips = computed(() => stateChips(props.card))

const progressLine = computed(() =>
  checklistText(props.card.checklistDone, props.card.checklistTotal),
)
const ratio = computed(() => progressRatio(props.card.checklistDone, props.card.checklistTotal))

function open() {
  emit('open', props.card)
}

function pickStage(stage) {
  if (stage && stage !== props.card.stage) emit('move', props.card, stage)
}
</script>

<template>
  <div class="plan-card">
    <v-card variant="flat" class="plan-card__surface ui-card">
      <div
        class="plan-card__body pa-3"
        role="button"
        tabindex="0"
        data-testid="plan-card-body"
        @click="open"
        @keydown.enter.prevent="open"
        @keydown.space.prevent="open"
      >
        <!-- D-day는 제목 바로 위 칩 줄 맨 앞 (디자이너 검수, FR-MYPAGE-01.11) -->
        <div class="d-flex align-start ga-2 mb-2 plan-card__top">
          <div class="d-flex flex-wrap align-center ga-1">
            <DdayChip
              v-if="!card.canceled"
              :close-at="card.closeAt"
              :now="now"
              :prefix="isBid ? '' : '의견 '"
            />
            <v-chip
              v-for="chip in chips"
              :key="chip"
              data-testid="plan-chip"
              size="x-small"
              label
              color="error"
              variant="outlined"
            >
              {{ chip }}
            </v-chip>
          </div>
        </div>

        <p class="plan-card__title text-break" data-testid="plan-title">
          {{ card.title }}
        </p>
        <p
          v-if="card.demandAgencyName"
          class="plan-card__meta mt-1 text-break"
          data-testid="plan-agency"
        >
          {{ card.demandAgencyName }}
        </p>

        <p
          class="plan-card__meta ui-num mt-2"
          :class="{ 'text-medium-emphasis': ratio === null }"
          data-testid="plan-checklist"
        >
          {{ progressLine }}
        </p>
        <v-progress-linear
          v-if="ratio !== null"
          :model-value="ratio * 100"
          aria-label="체크리스트 진행률"
          color="secondary"
          bg-color="grey-lighten-2"
          bg-opacity="1"
          height="4"
          rounded
          class="mt-1"
        />
      </div>

      <div class="plan-card__menu" @click.stop @keydown.stop>
        <v-menu>
          <template #activator="{ props: activator }">
            <v-btn
              v-bind="activator"
              icon="mdi-dots-horizontal"
              aria-label="카드 메뉴"
              variant="text"
              size="small"
              density="comfortable"
            />
          </template>
          <v-list density="compact">
            <v-list-subheader>단계 옮기기</v-list-subheader>
            <v-list-item
              v-for="stage in otherStages"
              :key="stage.value"
              :title="stage.title"
              @click="emit('move', card, stage.value)"
            />
            <v-divider class="my-1" />
            <v-list-item
              v-if="showDetail"
              title="공고 상세 보기"
              :to="`/bids/${card.bidNoticeNo}`"
            />
            <v-list-item title="포기" class="text-error" @click="emit('give-up', card)" />
          </v-list>
        </v-menu>
      </div>
    </v-card>

    <div class="d-md-none mt-2" @click.stop @keydown.stop>
      <v-select
        :model-value="card.stage"
        :items="STAGES"
        item-title="title"
        item-value="value"
        aria-label="단계 옮기기"
        class="plan-card__move"
        variant="outlined"
        density="compact"
        hide-details
        @update:model-value="pickStage"
      >
        <template #selection>단계 옮기기: {{ stageTitle }}</template>
      </v-select>
    </div>

    <p class="text-caption text-error mt-1" aria-live="polite" data-testid="plan-message">
      {{ message }}
    </p>
  </div>
</template>

<style scoped>
/* 360 「단계 옮기기」 글자는 본문 크기 (디자이너 검수 FR-MYPAGE-01.12) */
.plan-card__move :deep(.v-field__input),
.plan-card__move :deep(.v-select__selection) {
  font-size: var(--fs-body);
}
.plan-card__surface {
  position: relative;
}
.plan-card__body {
  cursor: pointer;
  border-radius: inherit;
}
.plan-card__body:focus-visible {
  outline: 2px solid rgb(var(--v-theme-primary));
  outline-offset: -2px;
}
/* 「…」는 본체의 형제로 윗줄 맨 오른쪽에 겹쳐 둔다. 본체 윗줄이 그 자리를 비워 둔다. */
.plan-card__menu {
  position: absolute;
  top: 6px;
  right: 6px;
}
.plan-card__top {
  padding-right: 32px;
}
/* 디자인 시안 v2 C3: 제목 · 기관 · 체크리스트 글자 */
.plan-card__title {
  font-size: var(--fs-small);
  font-weight: 600;
  color: var(--ink);
}
.plan-card__meta {
  font-size: var(--fs-meta);
  color: var(--mute);
}
</style>
