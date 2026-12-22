<script setup>
import { computed, useId } from 'vue'

import DdayChip from '@/components/DdayChip.vue'
import UiSelect from '@/components/ui/UiSelect.vue'
import { formatDeadline, formatOpinionDeadline } from '@/utils/dateText'
import { stateChips } from '@/utils/planCardText'
import { PLAN_STAGES } from '@/utils/planStages'
import { checklistText, progressRatio } from '@/utils/planProgress'
import { Ellipsis } from '@lucide/vue'

// FR-PLAN-01.13 (3차 시안 C-1): 보드 한 줄. 07 PlanCard 하나를 그린다. 옮기기 API·포기 확인·대화상자는 부모 몫이고, 줄은 open·move·give-up만 올린다.
// - 줄 전체 누르기는 제목 링크를 줄 전체로 넓혀서(stretched link) 공고 상세(공고 /bids/{번호}, 사전규격 /pre-specs/{번호})로 간다.
//   「진행 단계」 드롭다운 · 「⋯」 메뉴는 그 위에서 자기 동작만 한다.
// - 「⋯ → 메모 · 체크리스트」는 open(카드 대화상자: 메모 · 체크리스트), 「⋯ → 포기」는 give-up, 드롭다운은 move.
// - FR-PLAN-01.14 (5차 검수 S22): 가운데 「체크리스트 n/m」 + 막대 부분 전체도 open 버튼이다(「체크리스트 없음」 포함).
//   이름은 「{공고명} 메모 · 체크리스트 열기」, 진행 글자는 설명(aria-describedby)으로 읽힌다. 넓힌 제목 링크 위에 놓인다.
const props = defineProps({
  card: { type: Object, required: true },
  // 현재 시각. 안 주면 줄을 그리는 때의 시각.
  now: { type: Date, default: () => new Date() },
  // 줄 안 작은 문구 (옮기기·포기 실패). 비면 빈 요소만 둔다.
  message: { type: String, default: '' },
})

const emit = defineEmits(['open', 'move', 'give-up'])

const STAGE_OPTIONS = PLAN_STAGES.map((stage) => ({ value: stage.value, label: stage.title }))

const isBid = computed(() => props.card.targetType === 'BID')
const detailPath = computed(() =>
  isBid.value ? `/bids/${props.card.bidNoticeNo}` : `/pre-specs/${props.card.preSpecNo}`,
)

// 상태 칩 (취소됨 · 마감 지남, 빨간 테두리). 일반 줄은 없다.
const chips = computed(() => stateChips(props.card))

// 아래 줄: 기관 · 마감 (기관이 없으면 마감만)
const metaLine = computed(() =>
  [
    props.card.demandAgencyName,
    isBid.value
      ? formatDeadline(props.card.closeAt, props.now)
      : formatOpinionDeadline(props.card.closeAt, props.now),
  ]
    .filter(Boolean)
    .join(' · '),
)

const progressLine = computed(() =>
  checklistText(props.card.checklistDone, props.card.checklistTotal),
)
const ratio = computed(() => progressRatio(props.card.checklistDone, props.card.checklistTotal))
const progressTextId = `plan-progress-${useId()}`

function pickStage(stage) {
  if (stage && stage !== props.card.stage) emit('move', props.card, stage)
}
</script>

<template>
  <div class="plan-card">
    <div class="plan-card__row">
      <div class="plan-card__main">
        <div class="plan-card__head">
          <DdayChip
            v-if="!card.canceled"
            :close-at="card.closeAt"
            :now="now"
            :prefix="isBid ? '' : '의견 '"
          />
          <span
            v-for="chip in chips"
            :key="chip"
            data-testid="plan-chip"
            class="plan-card__chip text-error"
          >
            {{ chip }}
          </span>
          <h3 class="plan-card__title" data-testid="plan-title">
            <router-link :to="detailPath" class="plan-card__link">{{ card.title }}</router-link>
          </h3>
        </div>
        <p class="plan-card__meta ui-num" data-testid="plan-meta">{{ metaLine }}</p>
      </div>

      <button
        type="button"
        class="plan-card__progress"
        data-testid="plan-progress"
        :aria-label="`${card.title} 메모 · 체크리스트 열기`"
        :aria-describedby="progressTextId"
        @click="emit('open', card)"
      >
        <span
          :id="progressTextId"
          class="plan-card__progress-text ui-num"
          data-testid="plan-checklist"
        >
          {{ progressLine }}
        </span>
        <span
          v-if="ratio !== null"
          class="plan-card__bar"
          role="progressbar"
          aria-label="체크리스트 진행률"
          :aria-valuenow="ratio * 100"
          aria-valuemin="0"
          aria-valuemax="100"
        >
          <span class="plan-card__bar-fill" :style="{ width: `${ratio * 100}%` }" />
        </span>
      </button>

      <div class="plan-card__controls">
        <div class="plan-card__stage">
          <span class="plan-card__stage-label" aria-hidden="true">진행 단계</span>
          <UiSelect
            variant="outlined"
            :label="`진행 단계: ${card.title}`"
            :model-value="card.stage"
            :options="STAGE_OPTIONS"
            @update:model-value="pickStage"
          />
        </div>
        <v-menu>
          <template #activator="{ props: activator }">
            <v-btn
              v-bind="activator"
              icon
              aria-label="카드 메뉴"
              variant="text"
              size="small"
              density="comfortable"
              class="plan-card__more"
            >
              <v-icon :icon="Ellipsis" size="20" aria-hidden="true" />
            </v-btn>
          </template>
          <v-list density="compact">
            <v-list-item title="메모 · 체크리스트" @click="emit('open', card)" />
            <v-list-item title="포기" class="text-error" @click="emit('give-up', card)" />
          </v-list>
        </v-menu>
      </div>
    </div>

    <p
      class="plan-card__message text-caption text-error"
      aria-live="polite"
      data-testid="plan-message"
    >
      {{ message }}
    </p>
  </div>
</template>

<style scoped>
/* FR-PLAN-01.13: 줄 사이 1px --line. 제목 링크를 줄 전체로 넓히려고 줄이 기준 */
.plan-card {
  position: relative;
  padding: 20px 24px;
  border-bottom: 1px solid var(--line);
}

.plan-card:last-child {
  border-bottom: 0;
}

.plan-card__row {
  display: grid;
  grid-template-columns: minmax(0, 1fr) 150px auto;
  align-items: center;
  gap: 8px 40px;
}

.plan-card__main {
  min-width: 0;
}

.plan-card__head {
  display: flex;
  align-items: center;
  gap: 8px;
  min-width: 0;
}

.plan-card__chip {
  flex: 0 0 auto;
  padding: 1px 6px;
  border: 1px solid currentcolor;
  border-radius: var(--radius-xs);
  font-size: 12px;
  font-weight: 700;
  white-space: nowrap;
}

/* 제목: Bold 16, 한 줄, 넘치면 … */
.plan-card__title {
  min-width: 0;
  overflow: hidden;
  color: var(--ink);
  font-size: 16px;
  font-weight: 700;
  line-height: 1.5;
  text-overflow: ellipsis;
  white-space: nowrap;
}

/* 제목 링크를 줄 전체로 넓힌다 (stretched link, 찜한 공고 카드와 같은 방식) */
.plan-card__link {
  color: inherit;
  text-decoration: none;
}

.plan-card__link::after {
  content: '';
  position: absolute;
  inset: 0;
}

.plan-card__link:focus-visible {
  outline: none;
}

.plan-card__link:focus-visible::after {
  outline: 2px solid var(--accent);
  outline-offset: -2px;
}

/* 링크의 ::after가 줄 전체를 덮어 줄 어디에 올려도 켜지고, 그 위의 체크리스트 버튼 · 드롭다운에서는 켜지지 않는다 (FR-MYPAGE-01.30) */
.plan-card__link:hover {
  color: var(--accent-deep);
}

.plan-card__meta {
  margin-top: 4px;
  overflow: hidden;
  color: var(--sub);
  font-size: var(--fs-meta);
  text-overflow: ellipsis;
  white-space: nowrap;
}

/* FR-PLAN-01.14: 체크리스트 글자 + 막대 부분 전체가 창을 여는 버튼. 넓힌 제목 링크 위에 놓이고, 누르는 자리만 조금 넓힌다(배치는 그대로) */
.plan-card__progress {
  position: relative;
  display: block;
  margin: -6px -8px;
  padding: 6px 8px;
  border: 0;
  border-radius: var(--radius-md);
  background: none;
  color: inherit;
  font: inherit;
  text-align: left;
  cursor: pointer;
}

.plan-card__progress:focus-visible {
  outline: 2px solid var(--accent);
  outline-offset: 0;
}

.plan-card__progress:is(:hover, :focus-visible) .plan-card__progress-text {
  color: var(--accent-deep);
}

.plan-card__progress:is(:hover, :focus-visible) .plan-card__bar-fill {
  background: var(--accent-deep);
}

/* 체크리스트 n/4 + 막대 (찜한 공고 카드 .watch-card__bar와 같은 모양: 높이 6 · 둥근 끝 · --line 바탕 · --accent 채움, 폭 150) */
.plan-card__progress-text {
  display: block;
  margin-bottom: 4px;
  color: var(--sub);
  font-size: 13px;
}

/* 버튼 안이라 span(phrasing content)으로 두고 블록으로 그린다 */
.plan-card__bar {
  display: block;
  overflow: hidden;
  width: 150px;
  max-width: 100%;
  height: 6px;
  border-radius: 3px;
  background: var(--line);
}

.plan-card__bar-fill {
  display: block;
  height: 100%;
  border-radius: 3px;
  background: var(--accent);
}

/* 드롭다운 · 「⋯」은 제목 링크 뒤(DOM 순서)에서 위에 놓여 자기 동작만 한다 */
.plan-card__controls {
  position: relative;
  display: flex;
  align-items: flex-end;
  gap: 12px;
}

.plan-card__stage {
  --ui-select-w: 140px;

  display: flex;
  flex-direction: column;
  gap: 4px;
  width: var(--ui-select-w);
}

.plan-card__stage-label {
  color: var(--mute);
  font-size: 12px;
  line-height: 1;
}

.plan-card__more {
  flex: 0 0 auto;
  color: var(--mute);
}

.plan-card__message {
  margin-top: 4px;
}

.plan-card__message:empty {
  margin-top: 0;
}

/* 360: 제목 → 체크리스트 → 드롭다운 + 「⋯」 위아래로 쌓고, 드롭다운은 줄 아래 꽉 찬 폭 */
@media (max-width: 599.98px) {
  .plan-card {
    padding: 16px;
  }

  .plan-card__row {
    grid-template-columns: minmax(0, 1fr);
    gap: 12px;
  }

  .plan-card__head {
    flex-wrap: wrap;
  }

  .plan-card__title {
    flex: 1 0 100%;
  }

  .plan-card__stage {
    --ui-select-w: 100%;

    flex: 1 1 auto;
    min-width: 0;
  }
}
</style>
