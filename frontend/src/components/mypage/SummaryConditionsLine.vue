<script setup>
import { computed } from 'vue'

import RetryNotice from '@/components/RetryNotice.vue'
import { formatWon } from '@/utils/moneyText'
import { isEmptyConditions } from '@/utils/recommendedQuery'

// FR-MYPAGE-01.2 요약 ③ 맞춤 조건 한 줄: 저장한 조건을 칩으로 보인다 (정한 것 23번).
// 키워드 앞 3개(+N) · 예산 · 「분류 N개」 · 「협상 계약만」. 제외 키워드 칩은 없고, 위 칩이 하나도 없을 때만 「제외 키워드 N개」 칩 하나.
const props = defineProps({
  status: {
    type: String,
    required: true,
    validator: (value) => ['loading', 'error', 'ready'].includes(value),
  },
  // GET /companies/me/conditions 응답 6키. 불러오기 전·실패면 null.
  conditions: { type: Object, default: null },
  retrying: { type: Boolean, default: false },
})

const emit = defineEmits(['retry'])

const MAX_KEYWORDS = 3

const showing = computed(() => props.status === 'ready' && props.conditions !== null)
const empty = computed(() => showing.value && isEmptyConditions(props.conditions))

function budgetText({ budgetMin, budgetMax }) {
  const hasMin = budgetMin !== null && budgetMin !== undefined
  const hasMax = budgetMax !== null && budgetMax !== undefined
  if (hasMin && hasMax) return `${formatWon(budgetMin)} ~ ${formatWon(budgetMax)}`
  if (hasMin) return `${formatWon(budgetMin)} 이상`
  if (hasMax) return `${formatWon(budgetMax)} 이하`
  return null
}

const chips = computed(() => {
  if (!showing.value || empty.value) return []
  const c = props.conditions
  const list = c.includeKeywords.slice(0, MAX_KEYWORDS)
  if (c.includeKeywords.length > MAX_KEYWORDS) {
    list.push(`+${c.includeKeywords.length - MAX_KEYWORDS}`)
  }
  const budget = budgetText(c)
  if (budget) list.push(budget)
  if (c.categories.length >= 1) list.push(`분류 ${c.categories.length}개`)
  if (c.negotiationOnly === true) list.push('협상 계약만')
  if (list.length === 0 && c.excludeKeywords.length >= 1) {
    list.push(`제외 키워드 ${c.excludeKeywords.length}개`)
  }
  return list
})
</script>

<template>
  <section data-testid="summary-conditions" class="summary-conditions mb-8 py-3">
    <div class="d-flex align-center justify-space-between flex-wrap ga-2">
      <div class="d-flex align-center flex-wrap ga-2">
        <h2 class="text-subtitle-1 font-weight-bold mr-1">맞춤 조건</h2>
        <template v-if="showing">
          <v-chip
            v-for="(chip, index) in chips"
            :key="index"
            data-testid="condition-chip"
            class="summary-conditions__chip"
            size="small"
            label
            color="grey"
            variant="tonal"
          >
            {{ chip }}
          </v-chip>
          <span v-if="empty" class="text-body-2 text-medium-emphasis">
            저장한 맞춤 조건이 없어요
          </span>
        </template>
        <template v-else-if="status !== 'error'">
          <div role="status">
            <span class="d-sr-only">맞춤 조건을 불러오는 중이에요</span>
          </div>
          <v-skeleton-loader boilerplate type="chip" color="transparent" aria-hidden="true" />
        </template>
      </div>
      <v-btn variant="text" size="small" class="font-weight-bold" to="/company/conditions">
        조건 바꾸기 →
      </v-btn>
    </div>

    <RetryNotice
      v-if="status === 'error'"
      message="맞춤 조건을 불러오지 못했어요"
      :retrying="retrying"
      @retry="emit('retry')"
    />
  </section>
</template>

<style scoped>
.summary-conditions {
  border-top: 1px solid rgb(var(--v-theme-on-surface), 0.12);
  border-bottom: 1px solid rgb(var(--v-theme-on-surface), 0.12);
}
/* 긴 키워드는 칩 안에서 줄바꿈해 360px에서도 가로로 넘치지 않는다 (KeywordField.vue와 같다) */
.summary-conditions__chip {
  max-width: 100%;
  height: auto;
  min-height: 24px;
}
.summary-conditions__chip :deep(.v-chip__content) {
  white-space: normal;
  min-width: 0;
}
</style>
