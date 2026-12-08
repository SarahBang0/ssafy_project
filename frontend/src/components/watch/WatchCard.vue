<script setup>
import { computed } from 'vue'

import DdayChip from '@/components/DdayChip.vue'
import UiChangedBadge from '@/components/ui/UiChangedBadge.vue'
import WatchMemoLine from '@/components/watch/WatchMemoLine.vue'
import { formatDeadline, formatOpinionDeadline } from '@/utils/dateText'
import { formatPrice } from '@/utils/moneyText'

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
  <v-card variant="outlined" rounded="lg" class="pa-4">
    <div class="d-flex align-start justify-space-between ga-2 mb-2">
      <div class="d-flex flex-wrap align-center ga-1">
        <v-chip
          v-for="chip in chips"
          :key="chip.text"
          data-testid="watch-chip"
          size="x-small"
          label
          :color="chip.color"
          variant="outlined"
        >
          {{ chip.text }}
        </v-chip>
      </div>
      <DdayChip
        v-if="!item.canceled"
        :close-at="item.closeAt"
        :now="now"
        :prefix="isBid ? '' : '의견 '"
      />
    </div>

    <div class="d-flex align-start ga-2">
      <h3 class="text-subtitle-1 font-weight-bold text-break">
        <router-link v-if="isBid" :to="`/bids/${target.bidNoticeNo}`" class="watch-card__link">{{
          target.title
        }}</router-link>
        <router-link v-else :to="`/pre-specs/${target.preSpecNo}`" class="watch-card__link"
          >{{ target.title }} (사전규격)</router-link
        >
      </h3>
      <UiChangedBadge v-if="isBid && changed" :bid-no="target.bidNoticeNo" />
    </div>

    <p data-testid="watch-info" class="text-body-2 text-medium-emphasis mt-1 text-break">
      {{ infoLine }}
    </p>

    <v-divider class="my-3" />

    <template v-if="readonly">
      <p
        v-if="item.memo"
        data-testid="watch-memo-readonly"
        class="text-body-2 text-medium-emphasis text-break"
      >
        메모: <span class="watch-card__memo-text">{{ item.memo }}</span>
      </p>
    </template>
    <WatchMemoLine
      v-else
      :kind="item.targetType"
      :number="memoNumber"
      :memo="item.memo"
      @saved="emit('memo-saved', $event)"
      @unwatched="emit('watch-gone')"
    />

    <div class="d-flex align-center justify-space-between ga-2 mt-2">
      <div class="d-flex flex-wrap align-center ga-2">
        <slot name="actions" />
      </div>
      <div v-if="!readonly" class="d-flex flex-wrap align-center justify-end ga-2">
        <span v-if="unwatchError" class="text-caption text-error" role="alert">
          {{ unwatchError }}
        </span>
        <v-btn
          size="small"
          variant="outlined"
          color="error"
          :disabled="busy"
          :loading="busy"
          @click="emit('unwatch', item)"
        >
          ♥ 찜 해제
        </v-btn>
      </div>
    </div>
  </v-card>
</template>

<style scoped>
/* 공고 제목 링크: 검색 카드(BidCard.vue의 .bid-card__link)처럼 검정·밑줄 없이 */
.watch-card__link {
  color: inherit;
  text-decoration: none;
}

/* 읽기 전용 메모도 찜한 공고 화면(WatchMemoLine.vue)처럼 줄바꿈을 살린다 */
.watch-card__memo-text {
  white-space: pre-wrap;
  overflow-wrap: anywhere;
}
</style>
