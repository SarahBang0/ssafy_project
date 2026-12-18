<script setup>
// 공통 창: 제목 + 오른쪽 위 닫기(✕) + 내용 + (선택) 버튼 줄 slot(actions).
// busy면 Esc·창 밖·✕로 닫히지 않는다. 닫히면 열기 전에 포커스가 있던 요소로 돌려준다.
import { nextTick, useId, watch } from 'vue'
import { X } from '@lucide/vue'

const props = defineProps({
  modelValue: { type: Boolean, default: false },
  title: { type: String, required: true },
  maxWidth: { type: Number, default: 440 },
  busy: { type: Boolean, default: false },
})
const emit = defineEmits(['update:modelValue'])

const titleId = useId()
let opener = null

watch(
  () => props.modelValue,
  async (open, wasOpen) => {
    if (open && !wasOpen) opener = document.activeElement
    else if (!open && wasOpen) {
      const target = opener
      opener = null
      await nextTick()
      if (target?.isConnected) target.focus()
    }
  },
)

function update(value) {
  if (!value && props.busy) return
  emit('update:modelValue', value)
}
</script>

<template>
  <v-dialog
    :model-value="modelValue"
    :max-width="maxWidth"
    :persistent="busy"
    :aria-labelledby="titleId"
    @update:model-value="update"
  >
    <v-card class="ui-dialog pa-5">
      <div class="d-flex justify-space-between align-start ga-2 mb-3">
        <h2 :id="titleId" class="ui-dialog__title">{{ title }}</h2>
        <v-btn
          icon
          variant="text"
          size="small"
          density="comfortable"
          aria-label="닫기"
          class="ui-dialog__close"
          :disabled="busy"
          @click="update(false)"
        >
          <v-icon :icon="X" size="20" aria-hidden="true" />
        </v-btn>
      </div>
      <slot />
      <div v-if="$slots.actions" class="d-flex justify-end ga-2 mt-5">
        <slot name="actions" />
      </div>
    </v-card>
  </v-dialog>
</template>

<style scoped>
.ui-dialog {
  border-radius: var(--radius-lg);
}

.ui-dialog__title {
  min-width: 0;
  font-size: var(--fs-section);
  font-weight: 700;
}
</style>
