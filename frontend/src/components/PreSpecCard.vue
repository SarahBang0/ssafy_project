<script setup>
import { computed } from 'vue'

import DdayChip from '@/components/DdayChip.vue'
import UiHeart from '@/components/ui/UiHeart.vue'
import MatchedConditionChips from '@/components/recommended/MatchedConditionChips.vue'
import { toMatchedConditions } from '@/utils/matchedConditions'
import { formatOpinionDeadline } from '@/utils/dateText'
import { formatPrice } from '@/utils/moneyText'
import { isWebUrl } from '@/utils/urlText'

// FR-MATCH-01.17 사전규격 카드. 07 PreSpecSummary 하나를 그린다 (맞춤 사전규격 탭).
// BidCard 틀을 따르고 사업명은 사전규격 상세 링크다 (FR-PRESPEC-01, D-84 4번). 등록일시는 보이지 않는다.
// FR-MATCH-02.5: 맞춤 사전규격이면 「n개 일치」(n = 맞은 키워드 칩 개수)와 칩 묶음. 맞은 키워드가 없으면(속성을 안 주면) 둘 다 없다.
// FR-MATCH-02.6 M1(1.5차): 둘은 사업명 바로 위 작은 청록 한 줄이다 (공고 줄과 같게).
const props = defineProps({
  preSpec: { type: Object, required: true },
  // 맞춤 사전규격 탭이 넘기는 맞은 키워드 (FR-MATCH-02.5). 사전규격은 분류를 보지 않는다
  matchedKeywords: { type: Array, default: undefined },
  // 현재 시각. 안 주면 카드를 그리는 때의 시각.
  now: { type: Date, default: () => new Date() },
  // 하트 표시 (FR-WATCH-01.7). 동작은 부모가 한다. watched를 안 주면 preSpec.watched를 따른다.
  watched: { type: Boolean, default: undefined },
  // 찜 요청 중 (하트 aria-busy)
  watchBusy: { type: Boolean, default: false },
  // 찜 실패 문구. 없으면 null (문구 자리는 늘 둔다)
  watchMessage: { type: String, default: null },
})

const emit = defineEmits(['toggle-watch'])

const conditions = computed(() => toMatchedConditions(props.matchedKeywords, undefined))
const deadline = computed(() => formatOpinionDeadline(props.preSpec.opinionCloseAt, props.now))
const isWatched = computed(() => props.watched ?? props.preSpec.watched)
const price = computed(() => formatPrice(null, props.preSpec.budgetAmount))
const hasAttachment = computed(() => isWebUrl(props.preSpec.attachmentUrl))
</script>

<template>
  <v-card variant="outlined" class="pre-spec-card pa-4">
    <div class="d-flex align-center justify-space-between ga-2 mb-2">
      <div class="d-flex flex-wrap align-center ga-1">
        <DdayChip :close-at="preSpec.opinionCloseAt" :now="now" prefix="의견 " />
      </div>

      <div class="pre-spec-card__watch d-flex align-center justify-end ga-2">
        <span
          class="pre-spec-card__watch-message text-caption text-error text-end"
          data-testid="watch-message"
          aria-live="polite"
          >{{ watchMessage }}</span
        >
        <UiHeart
          class="pre-spec-card__heart"
          :watched="isWatched"
          :busy="watchBusy"
          :aria-label="isWatched ? '찜 해제' : '찜하기'"
          @click="emit('toggle-watch', preSpec.preSpecNo)"
        />
      </div>
    </div>

    <!-- FR-MATCH-02.6 M1: 공고 줄과 같게 사업명 바로 위 작은 청록 한 줄 「n개 일치 [칩 …]」 -->
    <div v-if="conditions.length" class="pre-spec-card__match">
      <span class="pre-spec-card__score"
        ><strong class="pre-spec-card__score-num ui-num">{{ conditions.length }}</strong
        >개 일치</span
      >
      <MatchedConditionChips :conditions="conditions" class="pre-spec-card__matched" />
    </div>

    <h3 class="pre-spec-card__title text-subtitle-1 font-weight-semibold">
      <router-link :to="`/pre-specs/${preSpec.preSpecNo}`" class="pre-spec-card__link">
        {{ preSpec.title }}
      </router-link>
    </h3>

    <p
      v-if="preSpec.demandAgencyName"
      class="pre-spec-card__agency text-caption text-grey-darken-1 mt-1"
    >
      {{ preSpec.demandAgencyName }}
    </p>

    <v-divider class="my-3" />

    <p class="pre-spec-card__text text-body-2">{{ price }}</p>
    <p class="pre-spec-card__text text-body-2 font-weight-bold mt-1">{{ deadline }}</p>

    <v-btn
      v-if="hasAttachment"
      class="pre-spec-card__download mt-3"
      size="small"
      variant="outlined"
      :href="preSpec.attachmentUrl"
      target="_blank"
      rel="noopener noreferrer"
    >
      <template #prepend>
        <v-icon icon="mdi-download-outline" size="16" aria-hidden="true" />
      </template>
      사전규격서 내려받기
    </v-btn>
  </v-card>
</template>

<style scoped>
.pre-spec-card {
  min-width: 0;
}

.pre-spec-card__title {
  line-height: 1.4;
  overflow-wrap: anywhere;
}

.pre-spec-card__link {
  color: inherit;
  text-decoration: none;
}

.pre-spec-card__agency,
.pre-spec-card__text {
  overflow-wrap: anywhere;
}

/* FR-MATCH-02.6 M1: 공고 줄(BidRow)의 「n개 일치」 줄과 같은 모양 */
.pre-spec-card__match {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  gap: 2px 8px;
  margin-bottom: 4px;
}

.pre-spec-card__score {
  font-size: calc(var(--fs-meta) - 1px);
  font-weight: 700;
  color: var(--accent-deep);
  white-space: nowrap;
}

.pre-spec-card__match :deep(.matched-chips__chip) {
  font-size: calc(var(--fs-chip) - 2px);
}

.pre-spec-card__heart {
  flex: none;
}

/* 문구가 길면 칩 줄 쪽이 아니라 문구가 줄바꿈된다 (360px) */
.pre-spec-card__watch {
  min-width: 0;
}

.pre-spec-card__watch-message {
  min-width: 0;
  overflow-wrap: anywhere;
}

/* 버튼 글자가 길어도 카드 밖으로 넘치지 않고 줄바꿈된다 (360px) */
.pre-spec-card__download {
  max-width: 100%;
  height: auto;
  min-height: 28px;
  padding-block: 4px;
  white-space: normal;
  text-align: start;
}
</style>
