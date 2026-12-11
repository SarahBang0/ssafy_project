<script setup>
import { computed } from 'vue'

import DdayChip from '@/components/DdayChip.vue'
import UiHeart from '@/components/ui/UiHeart.vue'
import UiChangedBadge from '@/components/ui/UiChangedBadge.vue'
import UiChip from '@/components/ui/UiChip.vue'
import WatchMemoLine from '@/components/watch/WatchMemoLine.vue'
import { formatDeadline, formatOpinionDeadline } from '@/utils/dateText'
import { formatPrice } from '@/utils/moneyText'

// FR-MYPAGE-01.8 (확정 시안 C1 · C2): 카드 대신 줄.
// FR-MYPAGE-01.14 (디자이너 검수 2차, 시안 377:5813): 3칸이다. 왼쪽 고정 폭 칸에 D-day와 보드 단계 칩(단계 색),
// 가운데 상태 칩(취소됨 · 마감 지남 · 포기 · 보드에서 빠짐 · 사전규격에서 넘어옴) · 제목 · 정보 · 메모 · 버튼,
// 오른쪽 체크리스트 진행 막대(부모가 보드 응답의 checklistDone/Total을 줄 때만)와 해제 하트.
// FR-WATCH-03.6 찜 카드. 07 WatchItem 하나를 그린다. 확인 창·DELETE·다시 불러오기는 부모(03.8) 몫이고, 카드는 busy·unwatchError만 받아 그린다.
const props = defineProps({
  item: { type: Object, required: true },
  // 현재 시각. 안 주면 카드를 그리는 때의 시각.
  now: { type: Date, default: () => new Date() },
  // FR-WATCH-03.8 찜 해제 요청 중이면 true. 「♥ 찜 해제」가 잠긴다(disabled·loading).
  busy: { type: Boolean, default: false },
  // FR-WATCH-03.8 찜 해제 실패 안내. 비어 있지 않으면 버튼 줄에 보인다. 버튼은 잠기지 않아 다시 시도할 수 있다.
  unwatchError: { type: String, default: '' },
  // FR-MYPAGE-01.2 읽기 전용(입찰 관리 요약). true면 「♥ 찜 해제」·메모 수정을 숨기고, 메모는 있을 때만 「메모: …」 글로 보인다.
  readonly: { type: Boolean, default: false },
  // FR-BID-05.7 변경 내역이 있는 공고면 true. 제목 옆에 「변경됨」 배지가 붙는다 (공고만, 사전규격은 늘 false).
  changed: { type: Boolean, default: false },
  // FR-MYPAGE-01.14 체크리스트 진행 { done, total }. 보드(GET /api/plans)에 있는 찜만 값이 있다(포기한 찜은 없음). null이면 막대 없음
  checklist: { type: Object, default: null },
})

const emit = defineEmits(['unwatch', 'memo-saved', 'watch-gone'])

const STAGE_LABELS = {
  PRE_SPEC: '사전규격',
  NOTICE: '공고',
  PREP: '준비',
  BID: '투찰',
  RESULT: '결과',
}

// 보드 단계 칩 색: 청록이 짙을수록 마감에 가깝다 (시안 「단계 색 범례」). 사전규격은 흰 바탕 테두리
const STAGE_TONES = {
  PRE_SPEC: 'line',
  NOTICE: 'stage-review',
  PREP: 'stage-prep',
  BID: 'stage-bid',
  RESULT: 'stage-result',
}

const isBid = computed(() => props.item.targetType === 'BID')
const target = computed(() => (isBid.value ? props.item.bid : props.item.preSpec))
const gaveUp = computed(() => props.item.gaveUpAt !== null && props.item.gaveUpAt !== undefined)

// 제목 위 상태 칩: 빨간 테두리 취소됨 · 마감 지남 · 포기, 포기하면 회색 「보드에서 빠짐」.
// 보드 단계는 왼쪽 칸 단계 칩으로 옮겼다 (FR-MYPAGE-01.14)
const chips = computed(() => {
  const list = []
  if (props.item.canceled) list.push({ text: '취소됨', color: 'error' })
  if (props.item.closed) list.push({ text: '마감 지남', color: 'error' })
  if (gaveUp.value) list.push({ text: '포기', color: 'error' })
  if (gaveUp.value) list.push({ text: '보드에서 빠짐', color: 'grey' })
  // FR-DATA-10 사전규격에서 본공고로 넘어온 찜 (서버가 값을 줄 때만)
  if (props.item.fromPreSpec === true) list.push({ text: '사전규격에서 넘어옴', color: 'grey' })
  return list
})

const deadline = computed(() =>
  isBid.value
    ? formatDeadline(props.item.closeAt, props.now)
    : formatOpinionDeadline(props.item.closeAt, props.now),
)
const price = computed(
  () =>
    isBid.value
      ? formatPrice(target.value.estimatedPrice, target.value.budgetAmount)
      : formatPrice(null, target.value.budgetAmount), // 「배정예산 …」, 없으면 「금액 미공개」 (기존 카드와 같다)
)
// 정보 줄: 수요기관 · 마감 · 금액을 한 줄로 (수용 기준 4번, 와이어프레임 10). 수요기관이 없으면 뺀다.
const infoLine = computed(() =>
  [target.value.demandAgencyName, deadline.value, price.value].filter(Boolean).join(' · '),
)
const stageLabel = computed(() => STAGE_LABELS[props.item.stage] ?? props.item.stage)
const stageTone = computed(() => STAGE_TONES[props.item.stage] ?? 'line')

// 체크리스트 막대 너비(%)
const progress = computed(() => {
  const { done = 0, total = 0 } = props.checklist ?? {}
  return total > 0 ? Math.round((Math.min(done, total) / total) * 100) : 0
})

const memoNumber = computed(() => (isBid.value ? target.value.bidNoticeNo : target.value.preSpecNo))
</script>

<template>
  <article class="watch-row" :class="{ 'watch-row--readonly': readonly }">
    <!-- 왼쪽 고정 폭 칸: D-day(사전규격은 「의견 D-n」) + 보드 단계 칩 (FR-MYPAGE-01.14) -->
    <div class="watch-row__left">
      <DdayChip
        v-if="!item.canceled"
        :close-at="item.closeAt"
        :now="now"
        :prefix="isBid ? '' : '의견 '"
      />
      <UiChip v-if="!gaveUp" :tone="stageTone" class="watch-row__stage" data-testid="watch-stage"
        ><span class="d-sr-only">보드: </span>{{ stageLabel }}</UiChip
      >
    </div>

    <div class="watch-row__main">
      <div v-if="chips.length" class="watch-row__chips d-flex flex-wrap align-center ga-1 mb-1">
        <v-chip
          v-for="chip in chips"
          :key="chip.text"
          data-testid="watch-chip"
          size="x-small"
          label
          :color="chip.color"
          variant="outlined"
          class="watch-row__chip"
        >
          {{ chip.text }}
        </v-chip>
      </div>

      <div class="d-flex align-start ga-2">
        <h3 class="watch-row__title text-break">
          <router-link v-if="isBid" :to="`/bids/${target.bidNoticeNo}`" class="watch-card__link">{{
            target.title
          }}</router-link>
          <router-link v-else :to="`/pre-specs/${target.preSpecNo}`" class="watch-card__link"
            >{{ target.title }} (사전규격)</router-link
          >
        </h3>
        <UiChangedBadge v-if="isBid && changed" :bid-no="target.bidNoticeNo" />
      </div>

      <p data-testid="watch-info" class="watch-row__info ui-num text-break">
        {{ infoLine }}
      </p>

      <template v-if="readonly">
        <p v-if="item.memo" data-testid="watch-memo-readonly" class="watch-row__info text-break">
          메모: <span class="watch-card__memo-text">{{ item.memo }}</span>
        </p>
      </template>
      <WatchMemoLine
        v-else
        class="mt-1"
        :kind="item.targetType"
        :number="memoNumber"
        :memo="item.memo"
        @saved="emit('memo-saved', $event)"
        @unwatched="emit('watch-gone')"
      />

      <div v-if="$slots.actions" class="d-flex flex-wrap align-center ga-2 mt-1">
        <slot name="actions" />
      </div>
    </div>

    <div v-if="checklist" class="watch-row__progress" data-testid="watch-checklist">
      <p class="watch-row__progress-text ui-num">
        체크리스트 {{ checklist.done }}/{{ checklist.total }}
      </p>
      <div
        class="watch-row__bar"
        role="progressbar"
        aria-label="체크리스트 진행"
        :aria-valuenow="checklist.done"
        aria-valuemin="0"
        :aria-valuemax="checklist.total"
      >
        <span class="watch-row__bar-fill" :style="{ width: `${progress}%` }" />
      </div>
    </div>

    <div v-if="!readonly" class="watch-row__right">
      <!-- 디자인 시안 v2 C2: 청록 하트. 「찜 해제」는 화면 읽기용 글자로 남긴다 -->
      <UiHeart
        watched
        class="watch-row__unwatch"
        :disabled="busy"
        :loading="busy"
        sr-text="찜 해제"
        @click="emit('unwatch', item)"
      />
      <span v-if="unwatchError" class="text-caption text-error" role="alert">
        {{ unwatchError }}
      </span>
    </div>
  </article>
</template>

<style scoped>
.watch-row {
  display: grid;
  /* 왼쪽 칸은 공고 줄(--row-left)보다 조금 넓다: 단계 칩 「사전규격」이 들어가야 한다 (시안 76.8) */
  grid-template-columns: calc(var(--row-left) + 8px) minmax(0, 1fr) auto auto;
  gap: 16px;
  align-items: center;
  /* 찜한 공고 화면은 한 쪽 8줄을 위해 조금 낮춘다 (FR-BID-02.25, --watch-row-pad-y). 입찰 현황 요약은 그대로 18 */
  padding: var(--watch-row-pad-y, 18px) 8px;
  border-bottom: 1px solid var(--line);
}

.watch-row--readonly {
  grid-template-columns: calc(var(--row-left) + 8px) minmax(0, 1fr) auto;
}

.watch-row__left {
  display: flex;
  flex-direction: column;
  align-items: center;
  gap: 6px;
}

.watch-row__stage {
  white-space: nowrap;
}

.watch-row__main {
  min-width: 0;
}

/* 시안 「체크리스트 2/4」 + 진행 막대 (폭 144) */
.watch-row__progress {
  width: 144px;
}

.watch-row__progress-text {
  margin-bottom: 4px;
  color: var(--sub);
  font-size: var(--fs-meta);
}

.watch-row__bar {
  overflow: hidden;
  height: 5px;
  border-radius: 3px;
  background: var(--line);
}

.watch-row__bar-fill {
  display: block;
  height: 100%;
  border-radius: 3px;
  background: var(--accent-strong);
}

.watch-row__title {
  font-size: var(--fs-card-title);
  font-weight: 600;
  line-height: 1.4;
  color: var(--ink);
}

.watch-row__info {
  margin-top: 2px;
  font-size: var(--fs-meta);
  color: var(--sub);
}

.watch-row__right {
  display: flex;
  flex-direction: column;
  align-items: flex-end;
  gap: 4px;
  text-align: right;
}

.watch-row__unwatch {
  position: relative;
}

/* 색이 없는 칩(보드 단계 등)은 회색 테두리 · 모서리 3 */
.watch-row__chip {
  border-radius: var(--radius-xs);
}

.watch-row__chip:not([class*='text-']) {
  border-color: var(--border);
  color: var(--sub);
}

/* 공고 제목 링크: 검정 · 밑줄 없이 */
.watch-card__link {
  color: inherit;
  text-decoration: none;
}

/* 읽기 전용 메모도 찜한 공고 화면(WatchMemoLine.vue)처럼 줄바꿈을 살린다 */
.watch-card__memo-text {
  white-space: pre-wrap;
  overflow-wrap: anywhere;
}

/* 360px: 왼쪽 칸 · 가운데 · 하트는 그대로, 체크리스트 막대는 가운데 칸 아래로 */
@media (max-width: 599.98px) {
  .watch-row,
  .watch-row--readonly {
    grid-template-columns: var(--row-left) minmax(0, 1fr) auto;
    gap: 8px 10px;
    align-items: start;
    padding-inline: 0 4px;
  }

  .watch-row__progress {
    grid-column: 2;
    grid-row: 2;
    width: min(100%, 144px);
  }

  .watch-row__right {
    grid-column: 3;
    grid-row: 1;
  }
}
</style>
