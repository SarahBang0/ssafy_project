<script setup>
// FR-PLAN-06 담기 결과 · 실패 · 20개 안내 (06.5 · 06.6 공용). pick은 reactive(useChecklistPick(...))다.
// - 20개를 고르면 「한 번에 20개까지 담을 수 있습니다」
// - 성공: 「n개를 담았습니다 · m개는 이미 있습니다」(모두 이미 있으면 「이미 모두 담겨 있습니다」) + 「보드에서 보기」(/plans)
// - 실패: 「체크리스트에 담지 못했습니다」 + 「다시 시도」 (고른 것은 그대로라 같은 제목으로 다시 담는다)
import { computed } from 'vue'

import RetryNotice from '@/components/RetryNotice.vue'
import { PICK_FAILED_MESSAGE, PICK_LIMIT_MESSAGE, pickResultLines } from '@/utils/checklistPick'

const props = defineProps({
  pick: { type: Object, required: true },
})

const resultText = computed(() =>
  props.pick.result ? pickResultLines(props.pick.result).join(' · ') : '',
)
</script>

<template>
  <div class="pick-status">
    <p v-if="pick.full" role="status" class="pick-status__limit" data-testid="checklist-pick-limit">
      {{ PICK_LIMIT_MESSAGE }}
    </p>
    <RetryNotice
      v-if="pick.failed"
      :message="PICK_FAILED_MESSAGE"
      :retrying="pick.sending"
      @retry="pick.submit()"
    />
    <p
      v-else-if="pick.result"
      role="status"
      class="pick-status__result"
      data-testid="checklist-pick-result"
    >
      <span>{{ resultText }}</span>
      <router-link to="/plans" class="ui-link">보드에서 보기</router-link>
    </p>
  </div>
</template>

<style scoped>
.pick-status:empty {
  display: none;
}

.pick-status__limit,
.pick-status__result {
  margin: 8px 0 0;
  font-size: var(--fs-small);
}

.pick-status__limit {
  color: var(--sub);
}

.pick-status__result {
  display: flex;
  flex-wrap: wrap;
  gap: 4px 12px;
  color: var(--ink);
}
</style>
