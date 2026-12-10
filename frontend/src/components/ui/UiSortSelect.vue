<script setup>
// 정렬 고르기 「최신순 ▾」. options: [{ value, label }]
defineProps({
  modelValue: { type: String, required: true },
  options: { type: Array, required: true },
  label: { type: String, default: '정렬' },
})
defineEmits(['update:modelValue'])
</script>

<template>
  <label class="ui-sort">
    <span class="d-sr-only">{{ label }}</span>
    <select
      class="ui-sort__select"
      :value="modelValue"
      @change="$emit('update:modelValue', $event.target.value)"
    >
      <option v-for="option in options" :key="option.value" :value="option.value">
        {{ option.label }}
      </option>
    </select>
    <v-icon icon="mdi-chevron-down" size="16" class="ui-sort__icon" aria-hidden="true" />
  </label>
</template>

<style scoped>
.ui-sort {
  position: relative;
  display: inline-block;
  flex: 0 0 auto;
}

.ui-sort__select {
  appearance: none;
  height: var(--account-h);
  padding: 0 32px 0 14px;
  border: 1px solid var(--border);
  border-radius: var(--radius-sm);
  background: var(--white);
  color: var(--ink);
  font-size: var(--fs-body);
  font-weight: 500;
  cursor: pointer;
}

.ui-sort__icon {
  position: absolute;
  top: 50%;
  right: 8px;
  transform: translateY(-50%);
  pointer-events: none;
}
</style>
