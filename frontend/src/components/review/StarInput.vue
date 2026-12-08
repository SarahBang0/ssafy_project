<script setup>
// 별점 고르기 (1~5). 라디오 묶음이라 키보드 화살표로 고를 수 있다.
import { useId } from 'vue'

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
        <span aria-hidden="true">{{ n <= modelValue ? '★' : '☆' }}</span>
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
  padding: 6px 0;
  border: 0;
}

.star-input__label {
  font-size: var(--fs-meta);
  font-weight: 700;
}

.star-input__star {
  padding: 0 1px;
  font-size: 1.25rem;
  cursor: pointer;
}

.star-input__star:focus-within {
  outline: 2px solid var(--accent);
}
</style>
