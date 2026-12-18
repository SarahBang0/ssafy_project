<script setup>
// FR-PLAN-06 「고른 항목 체크리스트에 담기」 버튼 (시안 v2 377:5252, 검정 채움). 준비할 것 미리보기(06.6)와 자격 검사(06.5)가 같이 쓴다.
// 고른 개수를 버튼 글자 끝에 보이고, 0개이거나 요청 중이면 끈다. block이면 전체 폭(360px).
// FR-BID-03.25: 고를 줄이 모두 이미 담겼으면(allTaken) 끄고 글자는 「모두 담았습니다」.
import UiButton from '@/components/ui/UiButton.vue'
import { PICK_ALL_TAKEN_MESSAGE } from '@/utils/checklistPick'

defineProps({
  count: { type: Number, required: true },
  sending: { type: Boolean, default: false },
  block: { type: Boolean, default: false },
  allTaken: { type: Boolean, default: false },
})
defineEmits(['pick'])
</script>

<template>
  <UiButton
    variant="primary"
    class="pick-btn"
    :block="block"
    :disabled="count === 0 || sending || allTaken"
    :loading="sending"
    data-testid="checklist-pick-button"
    @click="$emit('pick')"
  >
    <template v-if="allTaken">{{ PICK_ALL_TAKEN_MESSAGE }}</template>
    <template v-else>
      고른 항목 체크리스트에 담기
      <span v-if="count > 0" class="pick-btn__count">({{ count }})</span>
    </template>
  </UiButton>
</template>

<style scoped>
.pick-btn.v-btn--disabled {
  background: var(--line) !important;
  color: var(--placeholder) !important;
}

.pick-btn__count {
  margin-left: 4px;
}
</style>
