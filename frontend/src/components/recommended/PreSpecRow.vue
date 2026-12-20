<script setup>
import { computed } from 'vue'

import UiDday from '@/components/ui/UiDday.vue'
import UiHeart from '@/components/ui/UiHeart.vue'
import MatchedConditionChips from '@/components/recommended/MatchedConditionChips.vue'
import { toMatchedConditions } from '@/utils/matchedConditions'
import { formatOpinionDeadline } from '@/utils/dateText'
import { formatWon } from '@/utils/moneyText'
import { isWebUrl } from '@/utils/urlText'
import { Download } from '@lucide/vue'

// FR-MATCH-02.7 R1: 맞춤 사전규격 탭의 한 줄. 입찰 탭의 BidRow와 같은 칸 배치(왼쪽 D-day / 가운데 / 오른쪽 금액 · 마감 / 하트)다.
// 07 PreSpecSummary 하나를 그린다. 줄 전체가 사전규격 상세 링크(사업명 링크를 줄 전체로 넓힘)이고,
// 오른쪽 칸은 세 줄(배정예산 + 금액 / 의견 마감 / 내려받기, FR-MATCH-02.10)이고, 내려받기 · 하트는 줄 링크 위에 두어 자기 동작만 한다. 다른 화면(마이페이지의 SummaryPreSpecBox · 찜의 WatchCard)은 그대로다.
const props = defineProps({
  preSpec: { type: Object, required: true },
  // 맞춤 사전규격 탭이 넘기는 맞은 키워드 (FR-MATCH-02.5). 안 주면 「n개 일치」와 칩이 없다
  matchedKeywords: { type: Array, default: undefined },
  now: { type: Date, default: () => new Date() },
  // 하트 표시. 동작은 부모가 한다. watched를 안 주면 preSpec.watched를 따른다.
  watched: { type: Boolean, default: undefined },
  watchBusy: { type: Boolean, default: false },
  // 찜 실패 문구. 없으면 null (문구 자리는 늘 둔다)
  watchMessage: { type: String, default: null },
})

const emit = defineEmits(['toggle-watch'])

const conditions = computed(() => toMatchedConditions(props.matchedKeywords, undefined))
const isWatched = computed(() => props.watched ?? props.preSpec.watched)
const deadline = computed(() => formatOpinionDeadline(props.preSpec.opinionCloseAt, props.now))
// 배정예산이 있으면 이름(작은 글자)과 금액(굵게)으로 나누고, 없으면 이름 없이 「금액 미공개」
const budget = computed(() => {
  const amount = props.preSpec.budgetAmount
  return typeof amount === 'number' && amount > 0 ? formatWon(amount) : null
})
const hasAttachment = computed(() => isWebUrl(props.preSpec.attachmentUrl))
</script>

<template>
  <article class="pre-spec-row">
    <div class="pre-spec-row__left">
      <UiDday :close-at="preSpec.opinionCloseAt" :now="now" />
    </div>

    <div class="pre-spec-row__main">
      <div v-if="conditions.length" class="pre-spec-row__match">
        <span class="pre-spec-row__score"
          ><strong class="pre-spec-row__score-num ui-num">{{ conditions.length }}</strong
          >개 일치</span
        >
        <MatchedConditionChips :conditions="conditions" class="pre-spec-row__matched" />
      </div>
      <h3 class="pre-spec-row__title">
        <router-link :to="`/pre-specs/${preSpec.preSpecNo}`" class="pre-spec-row__link">
          {{ preSpec.title }}
        </router-link>
      </h3>
      <p v-if="preSpec.demandAgencyName" class="pre-spec-row__meta">
        {{ preSpec.demandAgencyName }}
      </p>
    </div>

    <div class="pre-spec-row__right">
      <p class="pre-spec-row__price-line">
        <span v-if="budget" class="pre-spec-row__price-label">배정예산{{ ' ' }}</span>
        <span class="pre-spec-row__price">{{ budget ?? '금액 미공개' }}</span>
      </p>
      <p class="pre-spec-row__deadline">{{ deadline }}</p>
      <a
        v-if="hasAttachment"
        class="pre-spec-row__download pre-spec-row__over"
        :href="preSpec.attachmentUrl"
        target="_blank"
        rel="noopener noreferrer"
      >
        <v-icon :icon="Download" size="16" aria-hidden="true" />
        사전규격서 내려받기
      </a>
    </div>

    <div class="pre-spec-row__watch">
      <UiHeart
        class="pre-spec-row__heart pre-spec-row__over"
        :watched="isWatched"
        :busy="watchBusy"
        :aria-label="isWatched ? '찜 해제' : '찜하기'"
        @click="emit('toggle-watch', preSpec.preSpecNo)"
      />
      <span class="pre-spec-row__message" data-testid="watch-message" aria-live="polite">{{
        watchMessage
      }}</span>
    </div>
  </article>
</template>

<style scoped>
/* 칸 · 간격 · 줄 높이 변수는 BidRow와 같다 (--bid-row-min · --bid-row-pad-y는 목록 쪽이 정한다) */
.pre-spec-row {
  position: relative;
  display: grid;
  grid-template-columns: var(--row-left) minmax(0, 1fr) auto var(--row-heart);
  gap: 20px;
  align-items: center;
  min-height: var(--bid-row-min, 124px);
  padding: var(--bid-row-pad-y, 20px) 6px var(--bid-row-pad-y, 20px) 0;
  border-bottom: 1px solid var(--line);
}

.pre-spec-row:hover {
  background: var(--white);
}

.pre-spec-row__left {
  display: flex;
  flex-direction: column;
  align-items: center;
  gap: 4px;
  font-variant-numeric: tabular-nums;
}

.pre-spec-row__main {
  min-width: 0;
}

.pre-spec-row__match {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  gap: 2px 8px;
  margin-bottom: 4px;
}

.pre-spec-row__score {
  font-size: calc(var(--fs-meta) - 1px);
  font-weight: 700;
  color: var(--accent-deep);
  white-space: nowrap;
}

.pre-spec-row__score-num {
  font-weight: 700;
  color: inherit;
}

.pre-spec-row__match :deep(.matched-chips__chip) {
  font-size: calc(var(--fs-chip) - 2px);
}

/* 맞은 조건 칩은 제목 링크 위에 둔다 */
.pre-spec-row__matched {
  position: relative;
  z-index: 2;
}

.pre-spec-row__title {
  font-size: var(--fs-row-title);
  font-weight: 600;
  line-height: 1.4;
  color: var(--ink);
  overflow-wrap: anywhere;
}

.pre-spec-row__link {
  color: inherit;
  text-decoration: none;
}

/* 제목 링크를 줄 전체로 넓힌다. 내려받기 · 하트는 그 위에 둔다 */
.pre-spec-row__link::after {
  content: '';
  position: absolute;
  inset: 0;
}

.pre-spec-row__link:focus-visible::after {
  outline: 2px solid var(--accent);
  outline-offset: -2px;
}

.pre-spec-row__over {
  position: relative;
  z-index: 2;
}

.pre-spec-row__meta {
  margin-top: 6px;
  font-size: var(--fs-small);
  color: var(--sub);
  overflow-wrap: anywhere;
}

.pre-spec-row__download {
  display: inline-flex;
  align-items: center;
  gap: 4px;
  margin-top: 2px;
  font-size: var(--fs-small);
  color: var(--accent-deep);
  text-decoration: none;
}

.pre-spec-row__download:hover {
  text-decoration: underline;
}

.pre-spec-row__right {
  text-align: right;
  white-space: nowrap;
}

/* 「배정예산」(작은 회색)과 금액(굵게)을 한 줄에 둔다 */
.pre-spec-row__price-line {
  display: flex;
  align-items: baseline;
  justify-content: flex-end;
  gap: 6px;
}

/* 이름 끝의 공백은 화면 낭독기가 금액과 띄어 읽게 하는 것이다. 칸 맨 끝 공백은 그려지지 않아 간격은 gap 그대로 */
.pre-spec-row__price-label {
  font-size: var(--fs-chip);
  color: var(--mute);
}

.pre-spec-row__price {
  font-variant-numeric: tabular-nums;
  font-size: var(--fs-price);
  font-weight: 700;
  line-height: 1.4;
  color: var(--ink);
}

.pre-spec-row__deadline {
  font-variant-numeric: tabular-nums;
  font-size: var(--fs-small);
  font-weight: 500;
  color: var(--ink);
}

.pre-spec-row__watch {
  display: flex;
  flex-direction: column;
  align-items: center;
}

.pre-spec-row__message {
  font-size: var(--fs-chip);
  color: var(--danger);
  text-align: center;
}

/* 360px: 금액 · 마감 · 내려받기는 사업명 아래로 내려 한 열로 쌓는다 (내려받기가 맨 아래) */
@media (max-width: 599.98px) {
  .pre-spec-row {
    grid-template-columns: var(--row-left) minmax(0, 1fr) var(--row-heart);
    gap: 10px;
    align-items: start;
    min-height: 0;
    padding: 16px 0;
  }

  .pre-spec-row__right {
    grid-column: 2;
    grid-row: 2;
    text-align: left;
  }

  .pre-spec-row__price-line {
    justify-content: flex-start;
  }

  .pre-spec-row__watch {
    grid-column: 3;
    grid-row: 1;
  }
}
</style>
