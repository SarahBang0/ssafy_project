<script setup>
import UiChip from '@/components/ui/UiChip.vue'
import BidDetailHeaderActions from '@/components/biddetail/BidDetailHeaderActions.vue'
import UiBack from '@/components/ui/UiBack.vue'
import { computed } from 'vue'
import { useDisplay } from 'vuetify'

import { NEGOTIATION_TEXT, noticeKindText } from '@/utils/bidChipText'
import { formatExactTime } from '@/utils/dateText'
import { Link } from '@lucide/vue'

// FR-BID-03.8 공고 상세 머리. 07 「공고 상세」 하나를 받아 경로 줄·배지·제목·찜·원문 버튼을 그린다.
// 찜은 모양만 그리고 toggle-watch 이벤트만 올린다 (찜 동작은 부모, FR-WATCH-01.7).
// FR-BID-03.13 디자인 시안 v2 B3(377:4808): 「‹ 전체 공고」 · 칩 줄 · 제목(오른쪽 위 AI 버튼) · 기관 · 공고번호(오른쪽 하트 칸 · 검정 「나라장터 원문」).
// FR-BID-03.14 (디자이너 검수 12/08): 머리의 기준 시각 글자는 뺀다 (기준 시각은 자격 검사 · 변경 내역 아래 글에 있다).
// 하트 칸과 원문 버튼의 긴 이름(「찜하기」 · 「보기 (새 탭)」)은 화면 읽기용 글자로 남긴다.
// FR-BID-03.19 (배포 검수 43 · 44 · 45 · 57): 배지 이름을 뜻이 한 번에 보이게 바꾸고(이름표는 utils/bidChipText.js),
// 「‹ 전체 공고」와 배지 줄 사이를 배지 높이 2배쯤 띄우고, 찜 하트를 「✦ AI 분석」 왼쪽으로 옮긴다.
// 12/10 예진 결정 4: 「차수 (최신)」 배지는 뺀다 (공고 정보 표에 공고번호 · 차수가 있다).
// FR-BID-03.22 (3차 검수 Z1): 기관 카드가 그려지는 공고(수요기관 코드 있음)는 제목 아래 「기관명 · 공고번호」 줄을 없앤다
// (기관 링크 · 공고번호는 카드에 있다). 코드가 없는 공고는 그 줄을 그대로 둔다. 「나라장터 원문」 버튼은 요약 카드 오른쪽 위로 옮겼다.
// BUG-1769: 경로 줄의 /bids 고정 링크 「전체 공고」를 공통 버튼 UiBack 「뒤로」로 바꾼다 (들어온 화면으로, 바로 들어왔으면 /bids).
const props = defineProps({
  bid: { type: Object, required: true },
  // 덮어쓴 찜 값. 안 주면 bid.watched를 따른다.
  watched: { type: Boolean, default: undefined },
  // 찜 요청 중 (버튼 aria-busy)
  watchBusy: { type: Boolean, default: false },
  // 찜 실패 문구. 없으면 null (문구 자리는 늘 둔다)
  watchMessage: { type: String, default: null },
  // 마지막 변경 시각 (FR-BID-05). 없으면 「변경됨」 배지가 없다
  changedAt: { type: String, default: null },
})

const emit = defineEmits(['toggle-watch'])
const { xs } = useDisplay()

// 공고 종류(나라장터 ntceKindNm) → 배지 이름 (utils/bidChipText.js, 표에 없는 값은 그대로).
// FR-BID-03.24 (배포 검수 12/10 R4): 변경공고는 「변경된 공고」, 협상은 「협상 계약」. 등록공고는 배지가 없다
// (12/10 예진 결정 4의 「변경공고 배지 없음」이 03.24로 바뀜. 「MM/DD 내용 변경」은 그대로 둔다).
const isCanceled = computed(() => props.bid.status === 'CANCELED')
// 취소면 「취소된 공고」 배지 하나만 (공고 종류가 취소공고여도 두 번 보이지 않게)
const kindText = computed(() => {
  const text = noticeKindText(props.bid.noticeKind)
  return isCanceled.value && text === '취소된 공고' ? null : text
})

const changedText = computed(() => {
  const date = formatExactTime(props.changedAt)
  return date ? `${date.slice(5, 10).replace('.', '/')} 내용 변경` : null
})
const actions = computed(() => ({
  watched: Boolean(props.watched ?? props.bid.watched),
  busy: props.watchBusy,
}))
function toggleWatch() {
  emit('toggle-watch', props.bid.bidNoticeNo)
}
// FR-DATA-10 「사전규격 ○일 먼저 공개」. 번호가 있으면 사전규격 상세 링크, 일수를 모르면 「사전규격 보기」
const preSpecText = computed(() => {
  const { preSpecNo, preSpecLeadDays: days } = props.bid
  if (!preSpecNo) return null
  if (days === null || days === undefined) return '사전규격 보기'
  return days === 0 ? '사전규격 같은 날 공개' : `사전규격 ${days}일 먼저 공개`
})
</script>

<template>
  <header class="bid-detail-header">
    <nav aria-label="경로" class="bid-detail-header__crumbs">
      <UiBack class="bid-detail-header__crumb" fallback="/bids" label="뒤로" />
      <span class="d-sr-only" aria-current="page">공고 상세</span>
    </nav>

    <!-- FR-BID-01.66 4차-1: 600 미만은 첫 줄 왼쪽 배지 · 오른쪽 끝 하트 · AI 분석, 다음 줄 제목.
         5차-3: 600 미만은 둘째 줄부터 배지가 폭을 다 쓴다. 버튼은 맨 앞 배지 바로 뒤에 그려 초점 순서가 보이는 순서와 같다 -->
    <div class="bid-detail-header__top">
      <div class="bid-detail-header__badges">
        <v-chip v-if="isCanceled" size="small" label color="error" variant="flat">
          취소된 공고
        </v-chip>
        <template v-if="xs && (isCanceled || !preSpecText)">
          <BidDetailHeaderActions v-bind="actions" @toggle="toggleWatch">
            <slot name="ai" />
          </BidDetailHeaderActions>
          <!-- 취소된 공고는 버튼이 사전규격 링크보다 앞이라, 링크를 늘 버튼 아래 줄에서 시작한다 -->
          <span v-if="preSpecText" class="bid-detail-header__break" aria-hidden="true"></span>
        </template>
        <!-- FR-BID-03.26 (#1696) 순서: 취소된 공고 → 사전규격 링크 → 공고 종류 → 협상 계약 → MM/DD 내용 변경 -->
        <router-link
          v-if="preSpecText"
          :to="`/pre-specs/${bid.preSpecNo}`"
          class="bid-detail-header__pre-spec"
        >
          <v-icon :icon="Link" size="16" aria-hidden="true" />
          {{ preSpecText }}
        </router-link>
        <BidDetailHeaderActions
          v-if="xs && !isCanceled && preSpecText"
          v-bind="actions"
          @toggle="toggleWatch"
        >
          <slot name="ai" />
        </BidDetailHeaderActions>
        <UiChip v-if="kindText" tone="soft" class="bid-detail-header__kind">
          {{ kindText }}
        </UiChip>
        <UiChip v-if="bid.isNegotiation" tone="soft" class="bid-detail-header__negotiation">
          {{ NEGOTIATION_TEXT }}
        </UiChip>
        <UiChip v-if="changedText" tone="soft" class="bid-detail-header__changed">
          {{ changedText }}
        </UiChip>
      </div>

      <div class="bid-detail-header__heading">
        <h1 class="bid-detail-header__title">
          {{ bid.title }}
        </h1>
      </div>
      <BidDetailHeaderActions v-if="!xs" v-bind="actions" @toggle="toggleWatch">
        <slot name="ai" />
      </BidDetailHeaderActions>
    </div>

    <!-- FR-BID-03.22 3번: 기관 카드가 없는 공고(수요기관 코드 없음)만 기관명 · 공고번호 줄을 둔다 -->
    <div
      v-if="!bid.demandAgencyCode"
      class="bid-detail-header__meta d-flex flex-wrap align-center mt-3"
      data-testid="bid-header-meta"
    >
      <p v-if="bid.demandAgencyName" class="bid-detail-header__agency">
        {{ bid.demandAgencyName }}
      </p>
      <span class="bid-detail-header__no">공고번호 {{ bid.bidNoticeNo }}</span>
    </div>
    <span
      class="bid-detail-header__watch-message d-block text-right"
      data-testid="watch-message"
      aria-live="polite"
      >{{ watchMessage }}</span
    >
  </header>
</template>

<style scoped>
.bid-detail-header {
  min-width: 0;
}

/* 600 이상: 배지 줄 / 제목 · 오른쪽 하트 · AI 분석 */
.bid-detail-header__top {
  display: grid;
  grid-template-columns: minmax(0, 1fr) auto;
  grid-template-areas:
    'badges badges'
    'title actions';
  column-gap: 12px;
  align-items: start;
}

.bid-detail-header__badges {
  display: flex;
  flex-wrap: wrap;
  grid-area: badges;
  gap: 4px;
  align-items: center;
  margin-bottom: 8px;
}

.bid-detail-header__actions {
  grid-area: actions;
}

/* 배지 높이(약 24px)의 2배쯤 띄운다 (배포 검수 44). 위 여백 16 (3차 검수 Z1-8: 헤더와 「‹ 전체 공고」 사이) */
.bid-detail-header__crumbs {
  margin-top: 16px;
  margin-bottom: 48px;
}

/* UiBack은 다른 화면도 쓰므로 여기서만 덮는다. 아래 여백은 위 경로 줄(nav)이 갖는다 */
.ui-back.bid-detail-header__crumb {
  margin-bottom: 0;
  font-size: var(--fs-meta);
}

/* 3차 검수 Z1-1: 맨 위 배지는 크기 그대로 Bold */
.bid-detail-header__badges :deep(.v-chip) {
  font-weight: 700;
}

/* FR-BID-03.26 (#1696): 보조 배지(UiChip)는 옆 v-chip small(기본 density 26px, VChip.css --v-chip-height)과 같은 높이 */
.bid-detail-header__kind,
.bid-detail-header__negotiation,
.bid-detail-header__changed {
  height: 26px;
}

/* 사전규격 링크: 배지와 같은 크기 · 모서리 · 굵기, 연한 청록 바탕 + 진한 청록 글자 (--accent-strong은 대비 3.7:1이라 쓰지 않는다) */
.bid-detail-header__pre-spec {
  display: inline-flex;
  align-items: center;
  gap: 4px;
  height: 26px;
  padding: 0 8px;
  border-radius: var(--radius-xs);
  background: var(--accent-soft);
  color: var(--accent-deep);
  font-size: var(--fs-chip);
  font-weight: 700;
  line-height: 1.5;
  text-decoration: none;
  white-space: nowrap;
}

.bid-detail-header__pre-spec:hover {
  text-decoration: underline;
}

.bid-detail-header__title {
  /* 3차 검수 Z1-1: 제목도 2px 키운다 */
  font-size: calc(var(--fs-page-title) + 2px);
  font-weight: 700;
  line-height: 1.4;
  color: var(--ink);
}

.bid-detail-header__meta {
  gap: 4px 14px;
  min-width: 0;
  font-size: var(--fs-small);
  color: var(--mute);
}

.bid-detail-header__agency {
  font-weight: 700;
  color: var(--ink);
}

.bid-detail-header__agency-link {
  color: inherit;
}

@media (max-width: 599.98px) {
  .bid-detail-header__crumbs {
    margin-bottom: 32px;
  }

  /* FR-BID-01.66 5차-3: 버튼을 오른쪽에 띄우고 배지를 그 옆으로 흘린다. 첫 줄 배지(26px)의 세로 가운데가 버튼과 맞고,
     둘째 줄부터는 버튼 아래까지 폭을 다 쓴다 */
  .bid-detail-header__top {
    display: block;
  }

  .bid-detail-header__badges {
    --badge-shift: calc((var(--ctl-h-sm) - 26px) / 2);

    display: flow-root;
    margin-bottom: 4px;
    padding-top: var(--badge-shift);
  }

  .bid-detail-header__badges > * {
    margin: 0 4px 8px 0;
    vertical-align: top;
  }

  .bid-detail-header__badges > .bid-detail-header__actions {
    float: right;
    margin: calc(-1 * var(--badge-shift)) 0 4px 8px;
  }

  .bid-detail-header__badges > .bid-detail-header__break {
    display: block;
    margin: 0;
  }

  /* 버튼(하트 34 + 8 + AI 분석 약 95 + 사이 12 = 149)을 뺀 폭보다 긴 링크 배지는 안에서 줄을 바꾼다 */
  .bid-detail-header__pre-spec {
    max-width: calc(100% - 149px);
    height: auto;
    min-height: 26px;
    white-space: normal;
  }

  .bid-detail-header__break + .bid-detail-header__pre-spec {
    max-width: 100%;
  }
}

.bid-detail-header__watch-message {
  min-height: 0;
  font-size: var(--fs-chip);
  color: var(--danger);
  overflow-wrap: anywhere;
}

.bid-detail-header__heading {
  grid-area: title;
  min-width: 0;
}

/* 한글은 띄어쓰기에서 줄을 바꾸고(「시스템」이 「시 / 스템」으로 갈리지 않게), 너무 긴 덩어리만 아무 데서나 자른다 */
.bid-detail-header__title,
.bid-detail-header__agency {
  word-break: keep-all;
  overflow-wrap: anywhere;
}
</style>
