<script setup>
// 비밀번호 한 칸: 보이는 라벨 + 칸 + 칸 아래 문구 하나 (FR-USER-05.10 비밀번호 변경 카드가 세 번 쓴다).
// 칸 아래 문구는 오류가 안내를 대신한다. 안내가 없고 오류도 없으면 문구 자리가 없다.
import { computed, ref } from 'vue'

const props = defineProps({
  id: { type: String, required: true },
  label: { type: String, required: true },
  modelValue: { type: String, default: '' },
  placeholder: { type: String, default: '' },
  autocomplete: { type: String, required: true },
  readonly: { type: Boolean, default: false },
  // 칸 값이 틀렸을 때 칸 아래에 보일 문구. 비어 있으면 오류가 아니다.
  error: { type: String, default: '' },
  // 오류가 없을 때 칸 아래에 늘 보일 안내
  hint: { type: String, default: '' },
})

defineEmits(['update:modelValue', 'blur'])

const field = ref(null)
const message = computed(() => props.error || props.hint)

defineExpose({ focus: () => field.value?.focus() })
</script>

<template>
  <div class="mb-3">
    <label :for="id" class="d-block text-body-2 font-weight-bold mb-1">{{ label }}</label>
    <v-text-field
      :id="id"
      ref="field"
      :model-value="modelValue"
      :placeholder="placeholder"
      type="password"
      :autocomplete="autocomplete"
      variant="outlined"
      density="comfortable"
      hide-details
      :readonly="readonly"
      :error="Boolean(error)"
      :aria-invalid="Boolean(error)"
      :aria-describedby="message ? `${id}-message` : undefined"
      @update:model-value="$emit('update:modelValue', $event)"
      @blur="$emit('blur')"
    />
    <p
      v-if="message"
      :id="`${id}-message`"
      class="text-caption mt-1 mb-0"
      :class="error ? 'text-error' : 'text-medium-emphasis'"
    >
      {{ message }}
    </p>
  </div>
</template>
