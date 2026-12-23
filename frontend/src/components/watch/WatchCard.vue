<script setup>
import { computed, ref } from 'vue'

import DdayChip from '@/components/DdayChip.vue'
import UiHeart from '@/components/ui/UiHeart.vue'
import UiChangedBadge from '@/components/ui/UiChangedBadge.vue'
import UiChip from '@/components/ui/UiChip.vue'
import WatchMemoLine from '@/components/watch/WatchMemoLine.vue'
import { formatDeadline, formatOpinionDeadline } from '@/utils/dateText'
import { formatPrice } from '@/utils/moneyText'

// FR-MYPAGE-01.8 (확정 시안 C1 · C2): 카드 대신 줄.
// FR-MYPAGE-01.14 (디자이너 검수 2차, 시안 377:5813): 3칸이다. 왼쪽 고정 폭 칸에 D-day와 보드 단계 칩(단계 색),
// 가운데 상태 칩(취소됨 · 포기 · 마감 지남 · 보드에서 빠짐 · 사전규격에서 넘어옴) · 제목 · 정보 · 메모 · 버튼,
// 오른쪽 체크리스트 진행 막대(부모가 보드 응답의 checklistDone/Total을 줄 때만)와 해제 하트.
// FR-MYPAGE-01.22 (3차 시안 Z12): 찜한 공고 화면(readonly 아님)은 2열 카드다. 위 줄 D-day · 단계 칩 · 상태 칩 · 하트, 제목(Bold 17, 두 줄까지),
// 정보 줄, 가는 선, 아래 줄 체크리스트 n/4 + 막대 · 메모 · 「상세 보기 ›」. 제목 링크를 카드 전체로 넓혀(stretched link) 어디를 눌러도 상세로 가고,
// 하트 · 메모 단추 · 포기 되돌리기는 그 위(z-index)에서 자기 동작만 한다 (Tab은 제목 링크 한 번). 읽기 전용(입찰 관리 요약)은 아래 줄 모양을 그대로 쓴다.
// FR-MYPAGE-01.30: 읽기 전용 줄에는 「사전규격에서 넘어옴」 칩과 메모가 없다.
// FR-MYPAGE-01.35: 카드의 「체크리스트 n/m ›」과 막대는 한 버튼이다. 누르면 open-checklist만 올리고 창은 부모가 연다.
// FR-WATCH-03.6 찜 카드. 07 WatchItem 하나를 그린다. 확인 창·DELETE·다시 불러오기는 부모(03.8) 몫이고, 카드는 busy·unwatchError만 받아 그린다.
const props = defineProps({
  item: { type: Object, required: true },
  // 현재 시각. 안 주면 카드를 그리는 때의 시각.
  now: { type: Date, default: () => new Date() },
  // FR-WATCH-03.8 찜 해제 요청 중이면 true. 「♥ 찜 해제」가 잠긴다(disabled·loading).
  busy: { type: Boolean, default: false },
  // FR-WATCH-03.8 찜 해제 실패 안내. 비어 있지 않으면 버튼 줄에 보인다. 버튼은 잠기지 않아 다시 시도할 수 있다.
  unwatchError: { type: String, default: '' },
  // FR-MYPAGE-01.2 읽기 전용(입찰 관리 요약). true면 「♥ 찜 해제」·메모 · 「사전규격에서 넘어옴」 칩(FR-MYPAGE-01.30)을 숨긴다.
  readonly: { type: Boolean, default: false },
  // FR-BID-05.7 변경 내역이 있는 공고면 true. 제목 옆에 「변경됨」 배지가 붙는다 (공고만, 사전규격은 늘 false).
  changed: { type: Boolean, default: false },
  // FR-MYPAGE-01.14 체크리스트 진행 { done, total }. 보드(GET /api/plans)에 있는 찜만 값이 있다(포기한 찜은 없음). null이면 막대 없음
  checklist: { type: Object, default: null },
})

const emit = defineEmits(['open-checklist', 'unwatch', 'memo-saved', 'watch-gone'])

const STAGE_LABELS = {
  PRE_SPEC: '사전규격',
  NOTICE: '공고',
  PREP: '준비',
  BID: '투찰',
  RESULT: '결과',
}

// 보드 단계 칩 색(읽기 전용 줄): 입찰 진행 보드 칩과 같은 단계 색이다 (FR-MYPAGE-01.30 2차)
const STAGE_TONES = {
  PRE_SPEC: 'step-1',
  NOTICE: 'step-2',
  PREP: 'step-3',
  BID: 'step-4',
  RESULT: 'step-5',
}

const isBid = computed(() => props.item.targetType === 'BID')
const target = computed(() => (isBid.value ? props.item.bid : props.item.preSpec))
const gaveUp = computed(() => props.item.gaveUpAt !== null && props.item.gaveUpAt !== undefined)

// 제목 위 상태 칩: 빨간 테두리 취소됨 · 포기 · 마감 지남, 포기하면 회색 「보드에서 빠짐」.
// 보드 단계는 왼쪽 칸 단계 칩으로 옮겼다 (FR-MYPAGE-01.14)
const chips = computed(() => {
  const list = []
  if (props.item.canceled) list.push({ text: '취소됨', color: 'error', tone: 'danger' })
  // FR-MYPAGE-01.22 수용 기준 4: 시안대로 「포기」가 「마감 지남」 앞
  if (gaveUp.value) list.push({ text: '포기', color: 'error', tone: 'danger' })
  if (props.item.closed) list.push({ text: '마감 지남', color: 'error', tone: 'mute' })
  if (gaveUp.value) list.push({ text: '보드에서 빠짐', color: 'grey', tone: 'mute' })
  // FR-DATA-10 사전규격에서 본공고로 넘어온 찜 (서버가 값을 줄 때만). 읽기 전용 줄에는 없다
  if (!props.readonly && props.item.fromPreSpec === true)
    list.push({ text: '사전규격에서 넘어옴', color: 'grey', tone: 'mute' })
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

// FR-MYPAGE-01.22 메모 편집 중이면 편집 칸이 아래 줄 전체 폭으로 펼쳐진다
const memoEditing = ref(false)

const detailPath = computed(() =>
  isBid.value ? `/bids/${target.value.bidNoticeNo}` : `/pre-specs/${target.value.preSpecNo}`,
)
const titleText = computed(() =>
  isBid.value ? target.value.title : `${target.value.title} (사전규격)`,
)

// 창을 닫으면 초점이 이 버튼으로 돌아온다. 누른 버튼에 초점을 주지 않는 브라우저(Safari)가 있어 먼저 초점을 둔다
function openChecklist(event) {
  event.currentTarget.focus()
  emit('open-checklist')
}

const memoNumber = computed(() => (isBid.value ? target.value.bidNoticeNo : target.value.preSpecNo))
</script>

<template>
  <article v-if="readonly" class="watch-row watch-row--readonly">
    <!-- 왼쪽 고정 폭 칸: D-day(사전규격은 「의견 D-n」) + 보드 단계 칩 (FR-MYPAGE-01.14). 「최근 본 공고」는 left 슬롯으로 상태 하나만 넣는다 (FR-BID-08.4) -->
    <div class="watch-row__left">
      <slot name="left">
        <DdayChip
          v-if="!item.canceled"
          :close-at="item.closeAt"
          :now="now"
          :prefix="isBid ? '' : '의견 '"
        />
        <UiChip v-if="!gaveUp" :tone="stageTone" class="watch-row__stage" data-testid="watch-stage"
          ><span class="d-sr-only">보드: </span>{{ stageLabel }}</UiChip
        >
      </slot>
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

  <article
    v-else
    class="watch-card"
    :class="{ 'watch-card--gave-up': gaveUp }"
    data-testid="watch-card"
  >
    <div class="watch-card__top">
      <div class="watch-card__chips">
        <DdayChip
          v-if="!item.canceled"
          :close-at="item.closeAt"
          :now="now"
          :prefix="isBid ? '' : '의견 '"
        />
        <span v-if="!gaveUp" class="watch-card__stage" data-testid="watch-stage"
          ><span class="d-sr-only">보드: </span>{{ stageLabel }}</span
        >
        <span
          v-for="chip in chips"
          :key="chip.text"
          data-testid="watch-chip"
          class="watch-card__chip"
          :class="`watch-card__chip--${chip.tone}`"
        >
          {{ chip.text }}
        </span>
        <UiChangedBadge
          v-if="isBid && changed"
          class="watch-card__badge"
          :bid-no="target.bidNoticeNo"
        />
      </div>
      <UiHeart
        watched
        class="watch-card__heart"
        :disabled="busy"
        :loading="busy"
        sr-text="찜 해제"
        @click="emit('unwatch', item)"
      />
    </div>

    <h3 class="watch-card__title text-break">
      <router-link :to="detailPath" class="watch-card__link">{{ titleText }}</router-link>
    </h3>

    <p data-testid="watch-info" class="watch-card__info ui-num text-break">{{ infoLine }}</p>
    <p v-if="unwatchError" class="watch-card__error text-caption text-error" role="alert">
      {{ unwatchError }}
    </p>

    <div class="watch-card__bottom">
      <button
        v-if="checklist"
        type="button"
        class="watch-card__progress"
        aria-haspopup="dialog"
        data-testid="watch-checklist"
        @click="openChecklist"
      >
        <span class="watch-card__progress-text ui-num"
          ><span class="watch-card__progress-label"
            >체크리스트 {{ checklist.done }}/{{ checklist.total }}</span
          >
          <span aria-hidden="true">›</span></span
        >
        <!-- 버튼 안이라 막대는 장식이다. 진행은 위 글자 n/m이 읽힌다 -->
        <span class="watch-card__bar" aria-hidden="true">
          <span class="watch-card__bar-fill" :style="{ width: `${progress}%` }" />
        </span>
      </button>

      <WatchMemoLine
        compact
        class="watch-card__memo"
        :class="{ 'watch-card__memo--editing': memoEditing }"
        :kind="item.targetType"
        :number="memoNumber"
        :memo="item.memo"
        @editing="memoEditing = $event"
        @saved="emit('memo-saved', $event)"
        @unwatched="emit('watch-gone')"
      />

      <div v-if="$slots.actions" class="watch-card__actions">
        <slot name="actions" />
      </div>
      <span v-else class="watch-card__more" aria-hidden="true">상세 보기 ›</span>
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

/* FR-MYPAGE-01.22 2열 카드 (3차 시안 Z12) */
.watch-card {
  /* BUG-1743: 세로로 쌓아 아래 줄(margin-top: auto)이 제목 줄 수와 상관없이 카드 바닥에 붙게 한다 */
  display: flex;
  flex-direction: column;
  position: relative;
  /* 아래 줄이 카드 폭에 맞춰 줄바꿈하도록 카드를 컨테이너로 둔다 */
  container-type: inline-size;
  height: 100%;
  box-sizing: border-box;
  padding: 20px 22px;
  border: 1px solid transparent;
  border-radius: var(--radius-lg);
  background: var(--white);
  box-shadow: var(--shadow-card);
  transition:
    box-shadow 0.15s,
    border-color 0.15s;
}

.watch-card:hover,
.watch-card:has(.watch-card__link:focus-visible) {
  border-color: var(--teal-100);
  box-shadow: var(--shadow-card-lift);
}

/* 포기한 카드: 전체 72% */
.watch-card--gave-up {
  opacity: 0.72;
}

.watch-card__top {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 8px;
  margin-bottom: 10px;
}

.watch-card__chips {
  display: flex;
  flex: 1 1 0;
  flex-wrap: wrap;
  align-items: center;
  gap: 6px;
  min-width: 0;
}

/* 단계 칩: --teal-50 바탕 · --accent-deep 글자 */
.watch-card__stage,
.watch-card__chip {
  display: inline-flex;
  align-items: center;
  padding: 2px 8px;
  border-radius: var(--radius-xs);
  font-size: 13px;
  font-weight: 700;
  line-height: 1.5;
  white-space: nowrap;
}

.watch-card__stage {
  background: var(--teal-50);
  color: var(--accent-deep);
}

.watch-card__chip--danger {
  background: var(--danger-soft);
  color: var(--danger);
}

.watch-card__chip--mute {
  background: var(--bg);
  color: var(--sub);
}

/* 「변경됨」 배지도 카드 전체 링크(::after) 위에 두어 변경 내역(#bid-changes)으로 간다 (지은 리뷰 #1574) */
.watch-card__badge {
  position: relative;
  z-index: 1;
}

/* FR-BID-03.26 (#1696): 칩 줄 안에서는 다른 칩 줄에 놓인다 (제목 옆용 올림을 없앤다) */
.watch-card__chips .ui-changed-badge {
  margin-top: 0;
}

/* 하트는 위 줄 높이를 늘리지 않게 위아래 여백을 당긴다 */
.watch-card__heart.ui-heart.v-btn {
  position: relative;
  z-index: 1;
  width: 32px;
  height: 32px;
  margin-block: -4px;
}

.watch-card__title {
  display: -webkit-box;
  overflow: hidden;
  -webkit-box-orient: vertical;
  -webkit-line-clamp: 2;
  line-clamp: 2;
  color: var(--ink);
  font-size: 17px;
  font-weight: 700;
  line-height: 1.45;
}

/* 제목 링크를 카드 전체로 넓힌다 (stretched link). 2열 카드 안에서만: 읽기 전용 줄(마이페이지 요약)은
   기준 상자(position)가 없어 ::after가 요약 화면 전체를 덮는다 */
.watch-card .watch-card__link::after {
  content: '';
  position: absolute;
  inset: 0;
  border-radius: var(--radius-lg);
}

.watch-card .watch-card__link:focus-visible {
  outline: none;
}

.watch-card .watch-card__link:focus-visible::after {
  outline: 2px solid var(--accent);
  outline-offset: -2px;
}

.watch-card__info {
  margin-top: 6px;
  color: var(--sub);
  font-size: var(--fs-meta);
}

.watch-card__error {
  margin-top: 4px;
}

/* 아래 줄 바로 위 요소(정보 · 오류 줄)와의 최소 간격 14px (margin-top: auto는 남는 칸이 없으면 0) */
.watch-card > :has(+ .watch-card__bottom) {
  margin-bottom: 14px;
}

.watch-card__bottom {
  display: flex;
  align-items: center;
  gap: 8px 16px;
  margin-top: auto;
  padding-top: 12px;
  border-top: 1px solid var(--line);
}

/* 카드 전체 링크(::after) 위에 두어 상세로 넘어가지 않는다 (FR-MYPAGE-01.35) */
.watch-card__progress {
  position: relative;
  z-index: 1;
  flex: 0 0 170px;
  border-radius: var(--radius-xs);
  text-align: left;
}

.watch-card__progress:hover .watch-card__progress-label {
  text-decoration: underline;
}

.watch-card__progress:focus-visible {
  outline: 2px solid var(--accent);
  outline-offset: 2px;
}

.watch-card__progress-text {
  display: block;
  margin-bottom: 4px;
  color: var(--sub);
  font-size: 13px;
}

.watch-card__bar {
  display: block;
  overflow: hidden;
  width: 170px;
  max-width: 100%;
  height: 6px;
  border-radius: 3px;
  background: var(--line);
}

.watch-card__bar-fill {
  display: block;
  height: 100%;
  border-radius: 3px;
  background: var(--accent);
}

.watch-card__memo {
  flex: 1 1 0;
  min-width: 0;
}

/* 메모를 고치는 중이면 편집 칸이 다음 줄 전체 폭을 쓴다 */
.watch-card__memo--editing {
  order: 3;
  flex-basis: 100%;
}

/* 누를 수 있게 보이도록 「보드에서 보기 →」(WatchListView)와 같은 색 · 굵기 (BUG-1743, 예진 요청) */
.watch-card__more {
  margin-left: auto;
  color: var(--accent-deep);
  font-size: var(--fs-small);
  font-weight: 700;
  white-space: nowrap;
}

/* BUG-1743 (예진 요청): 색은 늘 --accent-deep이고, 카드에 마우스 · 키보드 포커스가 오면 밑줄로 반응한다 */
.watch-card:hover .watch-card__more,
.watch-card:has(.watch-card__link:focus-visible) .watch-card__more {
  text-decoration: underline;
}

.watch-card__actions {
  position: relative;
  z-index: 1;
  display: flex;
  flex-direction: column;
  align-items: flex-end;
  gap: 4px;
  margin-left: auto;
}

/* 카드가 좁으면(360 · 2열 좁은 폭) 막대가 한 줄을 쓰고 메모 · 상세 보기가 아래 줄로 */
@container (max-width: 430px) {
  .watch-card__bottom {
    flex-wrap: wrap;
  }

  .watch-card__progress {
    flex-basis: 100%;
  }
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

  /* 단계 배지 「사전규격」(66px)이 줄 왼쪽 끝 밖으로 나가지 않는 폭 (FR-MYPAGE-01.30 2차) */
  .watch-row--readonly {
    grid-template-columns: calc(var(--row-left) + 12px) minmax(0, 1fr) auto;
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
