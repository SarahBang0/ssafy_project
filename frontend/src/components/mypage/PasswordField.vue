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
  // 표 한 줄 모양: 왼쪽 회색 이름 칸 + 오른쪽 입력 칸 (내 정보 표와 같은 모양, FR-USER-05.12). 탈퇴 창은 쓰지 않는다
  row: { type: Boolean, default: false },
})

defineEmits(['update:modelValue', 'blur'])

const field = ref(null)
const message = computed(() => props.error || props.hint)

defineExpose({ focus: () => field.value?.focus() })
</script>

<template>
  <div :class="row ? 'password-field--row' : 'mb-3'" :data-testid="row ? `${id}-row` : undefined">
    <label
      :for="id"
      :class="row ? 'password-field__name' : 'd-block text-body-2 font-weight-bold mb-1'"
      >{{ label }}</label
    >
    <div :class="{ 'password-field__value': row }">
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
  </div>
</template>

<style scoped>
/* 내 정보 표(MyInfoCard)와 같은 칸: 이름 25% 회색 바탕 굵게 · 값 75%, 줄 아래 옅은 선. 600 미만은 위아래로 쌓는다 */
.password-field--row {
  display: grid;
  grid-template-columns: 25% minmax(0, 1fr);
  border-bottom: 1px solid var(--line);
}

.password-field__name {
  display: flex;
  align-items: center;
  padding: 12px 16px;
  background: var(--bg);
  color: var(--ink);
  font-size: var(--fs-small);
  font-weight: 700;
}

.password-field__value {
  min-width: 0;
  padding: 12px 16px;
  background: var(--white);
}

.password-field__value :deep(.v-input) {
  max-width: 460px;
}

@media (max-width: 599.98px) {
  .password-field--row {
    grid-template-columns: minmax(0, 1fr);
  }
}
</style>
