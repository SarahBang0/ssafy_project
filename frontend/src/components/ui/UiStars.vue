<script setup>
// 별점 표시 (반올림한 개수만 채운다). value가 null이면 빈 별. showValue면 숫자(소수 한 자리)를 붙인다.
// FR-REVIEW-06.6 11번: Lucide Star 16. 선은 민트, 채운 별은 UiHeart처럼 fill을 더해 채운다.
import { Star } from '@lucide/vue'
import { computed, h } from 'vue'

const StarFilled = (_, { attrs }) => h(Star, { ...attrs, fill: 'currentColor' })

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
    <span class="ui-stars__icons" aria-hidden="true">
      <v-icon
        v-for="n in 5"
        :key="n"
        :icon="n <= filled ? StarFilled : Star"
        size="16"
        class="ui-stars__star"
        :class="{ 'ui-stars__star--on': n <= filled }"
        aria-hidden="true"
      />
    </span>
    <strong v-if="showValue" class="ml-2" aria-hidden="true">{{ text }}</strong>
  </span>
</template>

<style scoped>
.ui-stars {
  display: inline-flex;
  align-items: center;
  white-space: nowrap;
  color: var(--ink);
}

.ui-stars__icons {
  display: inline-flex;
}

.ui-stars__star {
  color: var(--accent);
}
</style>
