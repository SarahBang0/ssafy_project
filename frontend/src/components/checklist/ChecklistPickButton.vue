<script setup>
// FR-PLAN-06 「고른 항목 체크리스트에 담기」 버튼 (시안 v2 377:5252, 검정 채움). 준비할 것 미리보기(06.6)와 자격 검사(06.5)가 같이 쓴다.
// 고른 개수를 버튼 글자 끝에 보이고, 0개이거나 요청 중이면 끈다. block이면 전체 폭(360px).
import UiButton from '@/components/ui/UiButton.vue'

defineProps({
  count: { type: Number, required: true },
  sending: { type: Boolean, default: false },
  block: { type: Boolean, default: false },
})
defineEmits(['pick'])
</script>

<template>
  <UiButton
    variant="primary"
    class="pick-btn"
    :block="block"
    :disabled="count === 0 || sending"
    :loading="sending"
    data-testid="checklist-pick-button"
    @click="$emit('pick')"
  >
    고른 항목 체크리스트에 담기
    <span v-if="count > 0" class="pick-btn__count">({{ count }})</span>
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
