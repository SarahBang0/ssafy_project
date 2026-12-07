<script setup>
import { computed } from 'vue'

import { formatCollectedAt, formatExactTime } from '@/utils/dateText'
import { isWebUrl } from '@/utils/urlText'

// FR-BID-03.8 공고 상세 머리. 07 「공고 상세」 하나를 받아 경로 줄·배지·제목·기준 시각·찜·원문 버튼을 그린다.
// 찜은 모양만 그리고 toggle-watch 이벤트만 올린다 (찜 동작은 부모, FR-WATCH-01.7).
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

const changedText = computed(() => {
  const date = formatExactTime(props.changedAt)
  return date ? `변경됨 ${date.slice(5, 10).replace('.', '/')}` : null
})
const collectedText = computed(() => formatCollectedAt(props.bid.collectedAt))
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
    <nav aria-label="경로" class="text-caption text-grey-darken-1 mb-2">
      <router-link to="/bids" class="bid-detail-header__crumb">공고 검색</router-link>
      <span class="mx-1" aria-hidden="true">&gt;</span>
      <span aria-current="page">공고 상세</span>
    </nav>

    <div class="bid-detail-header__badges d-flex flex-wrap align-center ga-1 mb-2">
      <v-chip v-if="bid.status === 'CANCELED'" size="small" label color="error" variant="flat">
        취소됨
      </v-chip>
      <v-chip v-if="bid.noticeKind" size="small" label color="grey" variant="tonal">
        {{ bid.noticeKind }}
      </v-chip>
      <v-chip v-if="bid.isNegotiation" size="small" label color="primary" variant="outlined">
        협상
      </v-chip>
      <v-chip v-if="bid.bidNoticeOrd" size="small" label color="grey" variant="outlined">
        차수 {{ bid.bidNoticeOrd }} (최신)
      </v-chip>
      <v-chip
        v-if="changedText"
        size="small"
        label
        color="grey-darken-3"
        variant="outlined"
        class="bid-detail-header__changed"
      >
        {{ changedText }}
      </v-chip>
      <v-chip
        v-if="preSpecText"
        :to="`/pre-specs/${bid.preSpecNo}`"
        size="small"
        label
        color="grey-darken-3"
        variant="outlined"
        class="bid-detail-header__pre-spec"
      >
        {{ preSpecText }}
      </v-chip>
    </div>

    <div class="d-flex flex-column flex-sm-row justify-sm-space-between align-sm-end ga-2">
      <div class="bid-detail-header__heading">
        <h1 class="bid-detail-header__title text-h5 text-sm-h4 font-weight-bold">
          {{ bid.title }}
        </h1>
        <p
          v-if="bid.demandAgencyName"
          class="bid-detail-header__agency text-body-2 text-grey-darken-1"
        >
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
      </div>
      <!-- FR-AI-01 「AI와 분석하기」 자리 -->
      <slot name="ai" />

      <v-chip
        v-if="collectedText"
        class="bid-detail-header__collected align-self-start align-self-sm-end flex-0-0"
        size="small"
        variant="outlined"
        color="grey"
      >
        {{ collectedText }}
      </v-chip>
    </div>

    <div class="d-flex flex-column flex-sm-row ga-2 mt-4">
      <div class="bid-detail-header__watch-area d-flex flex-wrap align-center ga-2">
        <v-btn
          class="bid-detail-header__watch"
          :prepend-icon="isWatched ? 'mdi-heart' : 'mdi-heart-outline'"
          :variant="isWatched ? 'flat' : 'outlined'"
          :color="isWatched ? 'primary' : undefined"
          :aria-busy="watchBusy ? 'true' : undefined"
          rounded="pill"
          @click="emit('toggle-watch', bid.bidNoticeNo)"
        >
          {{ isWatched ? '찜함' : '찜하기' }}
        </v-btn>
        <span
          class="bid-detail-header__watch-message text-caption text-error"
          data-testid="watch-message"
          aria-live="polite"
          >{{ watchMessage }}</span
        >
      </div>

      <div class="d-flex flex-column">
        <v-btn
          class="bid-detail-header__source"
          variant="outlined"
          rounded="pill"
          :disabled="!hasSource"
          :href="hasSource ? bid.detailUrl : undefined"
          :target="hasSource ? '_blank' : undefined"
          :rel="hasSource ? 'noopener noreferrer' : undefined"
        >
          나라장터 원문 보기 (새 탭)
        </v-btn>
        <p
          v-if="!hasSource"
          class="bid-detail-header__no-source text-caption text-grey-darken-1 mt-1"
        >
          원문 링크가 없어요
        </p>
      </div>
    </div>
  </header>
</template>

<style scoped>
.bid-detail-header {
  min-width: 0;
}

.bid-detail-header__crumb,
.bid-detail-header__agency-link {
  color: inherit;
}

.bid-detail-header__watch-message {
  min-width: 0;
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
