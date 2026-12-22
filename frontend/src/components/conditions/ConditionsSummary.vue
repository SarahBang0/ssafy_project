<script setup>
// 맞춤 조건 보기 (FR-USER-03.15 4번, 확정 시안 E3 277:10302).
// 저장된 6키만 표로 보인다: 관심 키워드 · 제외 키워드 · 분류 · 추정가격 범위 · 계약 방식. 빈 값은 「없음」이다.
// 지역 · 알림 · 마지막 수정은 서버 값이 없어 그리지 않는다 (USER.md 03.15 범위 밖).
import { computed } from 'vue'

import UiChip from '@/components/ui/UiChip.vue'
import { toConditionBadgeGroups } from '@/utils/conditionBadges'

const props = defineProps({
  // getConditions 응답 6키
  conditions: { type: Object, required: true },
})

const NONE = '없음'

const rows = computed(() => {
  const c = props.conditions
  // 예산 글자는 맞춤 조건 줄 배지와 같은 규칙 (conditionBadges)
  const budget = toConditionBadgeGroups(c).find((g) => g.kind === 'budget')?.values ?? []
  return [
    { label: '관심 키워드', chips: c.includeKeywords ?? [] },
    { label: '제외 키워드', chips: c.excludeKeywords ?? [] },
    { label: '분류', chips: c.categories ?? [] },
    { label: '추정가격 범위', text: budget[0] ?? NONE },
    {
      label: '계약 방식',
      text: c.negotiationOnly === true ? '제안서로 평가하는 공고만' : '제한 없음',
    },
  ]
})
</script>

<template>
  <dl class="conditions-view" data-testid="conditions-view">
    <div v-for="row in rows" :key="row.label" class="conditions-view__row">
      <dt>{{ row.label }}</dt>
      <dd>
        <template v-if="row.chips">
          <span v-if="row.chips.length" class="d-flex flex-wrap ga-1">
            <UiChip v-for="chip in row.chips" :key="chip" tone="line">{{ chip }}</UiChip>
          </span>
          <template v-else>{{ NONE }}</template>
        </template>
        <template v-else>{{ row.text }}</template>
      </dd>
    </div>
  </dl>
</template>

<style scoped>
/* 디자인 시안 v2 E3 377:8312 (FR-USER-03.16): 굵은 윗선 + 회색 이름 칸 */
.conditions-view {
  border-top: 1px solid var(--line);
}

.conditions-view__row {
  display: grid;
  grid-template-columns: 140px minmax(0, 1fr);
  border-bottom: 1px solid var(--line);
}

.conditions-view__row dt {
  display: flex;
  align-items: center;
  padding: 14px 16px;
  font-size: var(--fs-small);
  font-weight: 700;
  color: var(--ink);
  background: var(--bg);
}

.conditions-view__row dd {
  min-width: 0;
  padding: 12px 16px;
  font-size: var(--fs-body);
  color: var(--ink);
  overflow-wrap: anywhere;
}

@media (max-width: 599.98px) {
  .conditions-view__row {
    grid-template-columns: minmax(0, 1fr);
  }

  .conditions-view__row dt {
    padding: 8px 12px;
  }
}
</style>
