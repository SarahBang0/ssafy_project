<script setup>
// 별점 고르기 (1~5). 라디오 묶음이라 키보드 화살표로 고를 수 있다.
// FR-REVIEW-06.6 11번: Lucide Star 24. 선은 민트, 고른 점수까지 UiHeart처럼 fill을 더해 채운다.
import { Star } from '@lucide/vue'
import { h, useId } from 'vue'

const StarFilled = (_, { attrs }) => h(Star, { ...attrs, fill: 'currentColor' })

defineProps({
  modelValue: { type: Number, default: 0 },
  label: { type: String, required: true },
  disabled: { type: Boolean, default: false },
})
defineEmits(['update:modelValue'])

const name = useId()
</script>

<template>
  <fieldset class="star-input" :disabled="disabled">
    <legend class="d-sr-only">{{ label }}</legend>
    <span class="star-input__label" aria-hidden="true">{{ label }} *</span>
    <span class="star-input__stars">
      <label v-for="n in 5" :key="n" class="star-input__star">
        <input
          type="radio"
          class="d-sr-only"
          :name="name"
          :value="n"
          :checked="modelValue === n"
          :aria-label="`${label} ${n}점`"
          @change="$emit('update:modelValue', n)"
        />
        <v-icon
          :icon="n <= modelValue ? StarFilled : Star"
          size="24"
          class="star-input__icon"
          :class="{ 'star-input__icon--on': n <= modelValue }"
          aria-hidden="true"
        />
      </label>
    </span>
  </fieldset>
</template>

<style scoped>
.star-input {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 8px;
  margin: 0;
  padding: 0;
  border: 0;
}

.star-input__label {
  font-size: var(--fs-meta);
  font-weight: 700;
}

.star-input__stars {
  display: inline-flex;
}

.star-input__star {
  display: inline-flex;
  align-items: center;
  min-height: 40px; /* 세 줄이 붙어 있어 누르는 칸을 줄 높이만큼 둔다 (FR-REVIEW-06.6 2차 7번) */
  padding: 0 1px;
  color: var(--accent);
  cursor: pointer;
}

.star-input__star:focus-within {
  outline: 2px solid var(--accent);
}
</style>
