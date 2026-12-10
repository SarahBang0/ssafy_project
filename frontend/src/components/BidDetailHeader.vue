<script setup>
import UiHeart from '@/components/ui/UiHeart.vue'
import { computed } from 'vue'

import { formatExactTime } from '@/utils/dateText'
import { isWebUrl } from '@/utils/urlText'

// FR-BID-03.8 공고 상세 머리. 07 「공고 상세」 하나를 받아 경로 줄·배지·제목·찜·원문 버튼을 그린다.
// 찜은 모양만 그리고 toggle-watch 이벤트만 올린다 (찜 동작은 부모, FR-WATCH-01.7).
// FR-BID-03.13 디자인 시안 v2 B3(377:4808): 「‹ 전체 공고」 · 칩 줄 · 제목(오른쪽 위 AI 버튼) · 기관 · 공고번호(오른쪽 하트 칸 · 검정 「나라장터 원문」).
// FR-BID-03.14 (디자이너 검수 12/08): 머리의 기준 시각 글자는 뺀다 (기준 시각은 자격 검사 · 변경 내역 아래 글에 있다).
// 하트 칸과 원문 버튼의 긴 이름(「찜하기」 · 「보기 (새 탭)」)은 화면 읽기용 글자로 남긴다.
// FR-BID-03.19 (배포 검수 43 · 44 · 45 · 57): 배지 이름을 뜻이 한 번에 보이게 바꾸고(아래 NOTICE_KIND_TEXT 등),
// 「‹ 전체 공고」와 배지 줄 사이를 배지 높이 2배쯤 띄우고, 찜 하트를 「✦ AI 분석」 왼쪽으로 옮긴다.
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

// 공고 종류(나라장터 ntceKindNm) → 배지 이름. 표에 없는 값은 그대로 보인다
const NOTICE_KIND_TEXT = {
  등록공고: '처음 낸 공고',
  변경공고: '내용을 고친 공고',
  재공고: '다시 낸 공고',
  취소공고: '취소된 공고',
}
const isCanceled = computed(() => props.bid.status === 'CANCELED')
// 취소면 「취소된 공고」 배지 하나만 (공고 종류가 취소공고여도 두 번 보이지 않게)
const kindText = computed(() => {
  const kind = props.bid.noticeKind
  if (!kind) return null
  const text = NOTICE_KIND_TEXT[kind] ?? kind
  return isCanceled.value && text === '취소된 공고' ? null : text
})

const changedText = computed(() => {
  const date = formatExactTime(props.changedAt)
  return date ? `${date.slice(5, 10).replace('.', '/')} 내용 변경` : null
})
const isWatched = computed(() => props.watched ?? props.bid.watched)
const hasSource = computed(() => isWebUrl(props.bid.detailUrl))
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
      <router-link to="/bids" class="bid-detail-header__crumb">
        <v-icon icon="mdi-chevron-left" size="16" aria-hidden="true" />전체 공고
      </router-link>
      <span class="d-sr-only" aria-current="page">공고 상세</span>
    </nav>

    <div class="bid-detail-header__badges d-flex flex-wrap align-center ga-1 mb-2">
      <v-chip v-if="isCanceled" size="small" label color="error" variant="flat">
        취소된 공고
      </v-chip>
      <v-chip v-if="kindText" size="small" label class="bid-detail-header__chip--soft">
        {{ kindText }}
      </v-chip>
      <v-chip v-if="bid.isNegotiation" size="small" label class="bid-detail-header__chip--soft">
        협상으로 계약
      </v-chip>
      <v-chip
        v-if="bid.bidNoticeOrd"
        size="small"
        label
        variant="outlined"
        class="bid-detail-header__chip--line"
      >
        {{ bid.bidNoticeOrd }}차 공고 (최신)
      </v-chip>
      <v-chip
        v-if="changedText"
        size="small"
        label
        variant="outlined"
        class="bid-detail-header__changed bid-detail-header__chip--line"
      >
        {{ changedText }}
      </v-chip>
      <v-chip
        v-if="preSpecText"
        :to="`/pre-specs/${bid.preSpecNo}`"
        size="small"
        label
        variant="outlined"
        prepend-icon="mdi-link-variant"
        class="bid-detail-header__pre-spec bid-detail-header__chip--line"
      >
        {{ preSpecText }}
      </v-chip>
    </div>

    <div class="d-flex flex-column flex-sm-row justify-sm-space-between align-sm-start ga-3">
      <div class="bid-detail-header__heading">
        <h1 class="bid-detail-header__title">
          {{ bid.title }}
        </h1>
      </div>
      <!-- FR-BID-03.19 7번(배포 검수 45): 찜 하트는 「AI 분석」 왼쪽. FR-AI-01 「AI 분석」 자리 (UiAiButton, FR-BID-03.15) -->
      <div class="bid-detail-header__actions d-flex align-center ga-2 flex-0-0">
        <UiHeart
          class="bid-detail-header__watch"
          :class="{ 'bid-detail-header__watch--on': isWatched }"
          :watched="isWatched"
          :busy="watchBusy"
          :sr-text="isWatched ? '찜함' : '찜하기'"
          @click="emit('toggle-watch', bid.bidNoticeNo)"
        />
        <slot name="ai" />
      </div>
    </div>

    <div
      class="bid-detail-header__meta-row d-flex flex-column flex-sm-row justify-sm-space-between align-sm-center ga-3 mt-3"
    >
      <div class="bid-detail-header__meta d-flex flex-wrap align-center">
        <p v-if="bid.demandAgencyName" class="bid-detail-header__agency">
          <!-- FR-REVIEW-01.6 수요기관 코드가 있을 때만 기관 상세로 가는 링크 -->
          <router-link
            v-if="bid.demandAgencyCode"
            :to="`/agencies/${encodeURIComponent(bid.demandAgencyCode)}`"
            class="bid-detail-header__agency-link"
          >
            {{ bid.demandAgencyName }}
          </router-link>
          <template v-else>{{ bid.demandAgencyName }}</template>
        </p>
        <span class="bid-detail-header__no">공고번호 {{ bid.bidNoticeNo }}</span>
      </div>

      <div class="d-flex align-start ga-2 flex-0-0">
        <div class="d-flex flex-column align-end">
          <v-btn
            class="bid-detail-header__source"
            variant="flat"
            color="grey-darken-4"
            :disabled="!hasSource"
            :href="hasSource ? bid.detailUrl : undefined"
            :target="hasSource ? '_blank' : undefined"
            :rel="hasSource ? 'noopener noreferrer' : undefined"
          >
            나라장터 원문<span class="d-sr-only"> 보기 (새 탭)</span>
            <v-icon icon="mdi-open-in-new" size="16" class="ml-1" aria-hidden="true" />
          </v-btn>
          <p v-if="!hasSource" class="bid-detail-header__no-source mt-1">원문 링크가 없습니다</p>
        </div>
      </div>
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

/* 배지 높이(약 24px)의 2배쯤 띄운다 (배포 검수 44) */
.bid-detail-header__crumbs {
  margin-bottom: 48px;
}

.bid-detail-header__crumb {
  display: inline-flex;
  align-items: center;
  gap: 2px;
  font-size: var(--fs-meta);
  color: var(--sub);
  text-decoration: none;
}

.bid-detail-header__chip--soft {
  background: var(--bg);
  color: var(--sub);
}

.bid-detail-header__chip--line {
  border-color: var(--border);
  background: var(--white);
  color: var(--ink);
}

.bid-detail-header__title {
  font-size: var(--fs-page-title);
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

/* 하트 칸: AI 분석 버튼과 같은 높이의 정사각형 (색은 UiHeart) */
.bid-detail-header__watch.v-btn {
  width: var(--ctl-h-sm);
  height: var(--ctl-h-sm);
}

@media (max-width: 599.98px) {
  .bid-detail-header__crumbs {
    margin-bottom: 32px;
  }
}

.bid-detail-header__source {
  height: var(--ctl-h-sm) !important;
  font-size: var(--fs-small);
}

.bid-detail-header__no-source {
  font-size: var(--fs-chip);
  color: var(--sub);
}

.bid-detail-header__watch-message {
  min-height: 0;
  font-size: var(--fs-chip);
  color: var(--danger);
  overflow-wrap: anywhere;
}

.bid-detail-header__heading {
  min-width: 0;
}

/* 한글은 띄어쓰기에서 줄을 바꾸고(「시스템」이 「시 / 스템」으로 갈리지 않게), 너무 긴 덩어리만 아무 데서나 자른다 */
.bid-detail-header__title,
.bid-detail-header__agency {
  word-break: keep-all;
  overflow-wrap: anywhere;
}
</style>
