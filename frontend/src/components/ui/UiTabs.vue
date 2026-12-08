<script setup>
// 밑줄 탭. tabs: [{ key, label, count }] — count가 있으면 이름 뒤에 붙인다. 오른쪽 끝은 slot(end).
defineProps({
  tabs: { type: Array, required: true },
  modelValue: { type: String, required: true },
  label: { type: String, required: true },
})
defineEmits(['update:modelValue'])
</script>

<template>
  <div class="ui-tabs">
    <div role="tablist" :aria-label="label" class="ui-tabs__list">
      <button
        v-for="tab in tabs"
        :key="tab.key"
        type="button"
        role="tab"
        class="ui-tabs__tab"
        :class="{ 'ui-tabs__tab--active': tab.key === modelValue }"
        :aria-selected="tab.key === modelValue"
        :data-tab="tab.key"
        @click="$emit('update:modelValue', tab.key)"
      >
        {{ tab.label }}
        <span v-if="tab.count !== undefined && tab.count !== null">{{ tab.count }}</span>
      </button>
    </div>
    <slot name="end" />
  </div>
</template>

<style scoped>
.ui-tabs {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 8px;
  border-bottom: 1px solid var(--line);
}

.ui-tabs__list {
  display: flex;
  gap: 24px;
  min-width: 0;
  overflow-x: auto;
}

.ui-tabs__tab {
  padding: 10px 2px;
  border-bottom: 2px solid transparent;
  color: var(--mute);
  font-size: 0.9375rem;
  font-weight: 700;
  white-space: nowrap;
}

.ui-tabs__tab--active {
  border-bottom-color: var(--ink);
  color: var(--ink);
}
</style>
