<script setup>
// 별점 표시 ★★★★☆ (반올림). value가 null이면 빈 별. showValue면 숫자(소수 한 자리)를 붙인다.
import { computed } from 'vue'

const props = defineProps({
  value: { type: Number, default: null },
  showValue: { type: Boolean, default: false },
})

const filled = computed(() => Math.min(5, Math.max(0, Math.round(props.value ?? 0))))
const text = computed(() => (props.value === null ? '-' : props.value.toFixed(1)))
const label = computed(() => (props.value === null ? '별점 없음' : `별점 5점 중 ${text.value}점`))
</script>

<template>
  <span class="ui-stars" role="img" :aria-label="label">
    <span aria-hidden="true">{{ '★'.repeat(filled) + '☆'.repeat(5 - filled) }}</span>
    <strong v-if="showValue" class="ml-2" aria-hidden="true">{{ text }}</strong>
  </span>
</template>

<style scoped>
.ui-stars {
  white-space: nowrap;
  color: var(--ink);
}
</style>
