<script setup>
import { computed, onMounted, ref } from 'vue'

import { getConditions } from '@/api/companies'
import { isEmptyConditions } from '@/utils/recommendedQuery'

// FR-MATCH-01.15 맞춤 목록 빈 목록 안내 (공고·사전규격 탭 공용).
// 그려질 때 내 조건을 한 번 불러 「조건 없음」과 「맞는 것 없음」을 가른다 (MATCH.md 프론트 정한 것 25·26·33번).
// 목록을 다시 받으면 탭이 key를 바꿔 새로 그리므로 판정도 새로 한다. 사라진 뒤 온 응답은 이 컴포넌트에만 남고 화면에 보이지 않는다.
const props = defineProps({
  // 'bid'(공고 탭) | 'preSpec'(사전규격 탭). 문구의 「공고」·「사전규격」과 넓혀 보기 기준이 달라진다.
  kind: {
    type: String,
    default: 'bid',
    validator: (value) => ['bid', 'preSpec'].includes(value),
  },
})

// 조사(가·이, 는·은)가 달라 낱말만 바꿔 끼우지 않고 문구를 통째로 둔다.
const TEXTS = {
  bid: {
    noConditions: '조건을 저장하면 맞춤 공고가 보여요',
    noMatch: '조건에 맞는 공고가 없어요',
    widen: '관심 키워드나 분류를 넓혀 보세요',
    budget: '예산을 넣으면 금액이 공개되지 않은 공고는 나오지 않아요',
    unknown: '표시할 공고가 없어요',
  },
  preSpec: {
    noConditions: '조건을 저장하면 맞춤 사전규격이 보여요',
    noMatch: '조건에 맞는 사전규격이 없어요',
    widen: '관심 키워드를 넓혀 보세요',
    budget: '예산을 넣으면 금액이 공개되지 않은 사전규격은 나오지 않아요',
    unknown: '표시할 사전규격이 없어요',
  },
}
const text = computed(() => TEXTS[props.kind])

// 'checking' | 'no-conditions' | 'no-match' | 'unknown'
const state = ref('checking')
const conditions = ref(null)

// 넓혀 볼 조건: 공고는 관심 키워드·분류 중 저장한 것이 거르기에 쓰이고, 사전규격은 관심 키워드만 쓰인다 (D-74).
const showWiden = computed(() => {
  const value = conditions.value
  if (!value) return false
  if (props.kind === 'preSpec') return value.includeKeywords.length > 0
  return value.includeKeywords.length > 0 || value.categories.length > 0
})
// 예산 칸이 하나라도 있으면(0도 값이다) 금액 미공개가 빠진다는 안내 (정한 것 26번)
const showBudget = computed(() => {
  const value = conditions.value
  return Boolean(value) && (value.budgetMin !== null || value.budgetMax !== null)
})

onMounted(async () => {
  try {
    const value = await getConditions()
    conditions.value = value
    state.value = isEmptyConditions(value) ? 'no-conditions' : 'no-match'
  } catch {
    // 5xx·네트워크·재발급 뒤에도 남은 401: 「조건 없음」이라고 단정하지 않는다
    state.value = 'unknown'
  }
})
</script>

<template>
  <div class="recommended-empty-notice text-center py-8">
    <div v-if="state === 'checking'" role="status">
      <p class="text-body-1 text-medium-emphasis">확인하는 중이에요</p>
    </div>

    <template v-else-if="state === 'no-match'">
      <p class="text-body-1">{{ text.noMatch }}</p>
      <p v-if="showWiden" class="text-body-2 text-medium-emphasis mt-2">{{ text.widen }}</p>
      <p v-if="showBudget" class="text-body-2 text-medium-emphasis mt-2">{{ text.budget }}</p>
    </template>

    <template v-else>
      <p class="text-body-1 mb-4">
        {{ state === 'no-conditions' ? text.noConditions : text.unknown }}
      </p>
      <v-btn color="grey-darken-4" to="/company/conditions">맞춤 조건</v-btn>
    </template>
  </div>
</template>

<style scoped>
.recommended-empty-notice {
  overflow-wrap: anywhere;
}
</style>
