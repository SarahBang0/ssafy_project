<script setup>
import { computed } from 'vue'

import DdayChip from '@/components/DdayChip.vue'
import UiChangedBadge from '@/components/ui/UiChangedBadge.vue'
import WatchMemoLine from '@/components/watch/WatchMemoLine.vue'
import { formatDeadline, formatOpinionDeadline } from '@/utils/dateText'
import { formatPrice } from '@/utils/moneyText'

// FR-MYPAGE-01.8 (확정 시안 C1 · C2): 카드 대신 줄. 왼쪽 D-day, 가운데 단계 칩 · 제목 · 정보 · 메모 · 버튼, 오른쪽 해제 버튼.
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
})

const emit = defineEmits(['unwatch', 'memo-saved', 'watch-gone'])

const STAGE_LABELS = {
  PRE_SPEC: '사전규격',
  NOTICE: '공고',
  PREP: '준비',
  BID: '투찰',
  RESULT: '결과',
}

const isBid = computed(() => props.item.targetType === 'BID')
const target = computed(() => (isBid.value ? props.item.bid : props.item.preSpec))
const gaveUp = computed(() => props.item.gaveUpAt !== null && props.item.gaveUpAt !== undefined)

// 왼쪽 위 칩: 빨간 테두리 취소됨 · 마감 지남 · 포기, 이어서 회색 테두리 보드 단계(포기하면 「보드에서 빠짐」)
const chips = computed(() => {
  const list = []
  if (props.item.canceled) list.push({ text: '취소됨', color: 'error' })
  if (props.item.closed) list.push({ text: '마감 지남', color: 'error' })
  if (gaveUp.value) list.push({ text: '포기', color: 'error' })
  const board = gaveUp.value
    ? '보드에서 빠짐'
    : `보드: ${STAGE_LABELS[props.item.stage] ?? props.item.stage}`
  list.push({ text: board, color: 'grey' })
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
const memoNumber = computed(() => (isBid.value ? target.value.bidNoticeNo : target.value.preSpecNo))
</script>

<template>
  <article class="watch-row">
    <div class="watch-row__left">
      <DdayChip
        v-if="!item.canceled"
        :close-at="item.closeAt"
        :now="now"
        :prefix="isBid ? '' : '의견 '"
      />
    </div>

    <div class="watch-row__main">
      <div v-if="chips.length" class="d-flex flex-wrap align-center ga-1 mb-1">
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

      <p data-testid="watch-info" class="watch-row__info text-break">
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

    <div v-if="!readonly" class="watch-row__right">
      <!-- 디자인 시안 v2 C2: 청록 하트. 「찜 해제」는 화면 읽기용 글자로 남긴다 -->
      <v-btn
        variant="text"
        class="watch-row__unwatch"
        :disabled="busy"
        :loading="busy"
        @click="emit('unwatch', item)"
      >
        <v-icon icon="mdi-heart" aria-hidden="true" />
        <span class="d-sr-only">찜 해제</span>
      </v-btn>
      <span v-if="unwatchError" class="text-caption text-error" role="alert">
        {{ unwatchError }}
      </span>
    </div>
  </article>
</template>

<style scoped>
.watch-row {
  display: grid;
  grid-template-columns: 72px minmax(0, 1fr) auto;
  gap: 16px;
  align-items: center;
  padding: 18px 8px 18px 16px;
  border-bottom: 1px solid var(--line);
}

.watch-row__left {
  display: flex;
  justify-content: center;
}

.watch-row__title {
  font-size: var(--fs-card-title);
  font-weight: 700;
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
  width: var(--row-heart);
  min-width: 0 !important;
  height: var(--row-heart) !important;
  padding: 0;
  color: var(--accent-strong);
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

/* 360px: D-day는 위로 올리고 찜 해제는 아래로 */
@media (max-width: 599.98px) {
  .watch-row {
    grid-template-columns: minmax(0, 1fr);
    gap: 8px;
    padding-inline: 4px;
  }

  .watch-row__left {
    justify-content: flex-start;
  }

  .watch-row__right {
    flex-direction: row;
    justify-content: flex-end;
  }
}
</style>
