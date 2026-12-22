<script setup>
// FR-MYPAGE-01.29 사이트 모양 라디오 묶음. 진짜 radio라 방향키 · 화면 읽기 프로그램이 그대로 된다. 원 모양은 tokens.css .ui-radio.
// aria-labelledby · aria-describedby는 뿌리(radiogroup)에 그대로 붙는다
import { useId } from 'vue'

defineProps({
  // [{ value, label }]
  options: { type: Array, required: true },
  disabled: { type: Boolean, default: false },
})
const model = defineModel({ type: String, default: '' })
const name = useId()
</script>

<template>
  <div class="ui-radio-group" role="radiogroup">
    <label v-for="option in options" :key="option.value" class="ui-radio-group__item">
      <input
        v-model="model"
        type="radio"
        class="ui-radio"
        :name="name"
        :value="option.value"
        :disabled="disabled"
      />
      <span class="ui-radio-group__label" :data-label="option.label">{{ option.label }}</span>
    </label>
  </div>
</template>

<style scoped>
.ui-radio-group {
  display: flex;
  flex-wrap: wrap;
  column-gap: 24px;
}

.ui-radio-group__item {
  display: flex;
  align-items: center;
  gap: 8px;
  min-width: 0;
  min-height: 32px;
  font-size: var(--fs-small);
  color: var(--sub);
  cursor: pointer;
}

.ui-radio-group__item:has(:disabled) {
  cursor: default;
}

.ui-radio-group__label {
  display: inline-flex;
  flex-direction: column;
  min-width: 0;
}

/* 고르면 굵어져도 옆 항목이 밀리지 않게 굵은 글자 폭을 미리 잡는다 (보이지도 읽히지도 않는다) */
.ui-radio-group__label::after {
  content: attr(data-label);
  height: 0;
  overflow: hidden;
  visibility: hidden;
  font-weight: 700;
}

.ui-radio:checked + .ui-radio-group__label {
  color: var(--ink);
  font-weight: 700;
}

/* 원은 .ui-radio:disabled가 흐리게 하므로 글자만 (두 번 겹치지 않게) */
.ui-radio:disabled + .ui-radio-group__label {
  opacity: 0.5;
}

/* 좁은 화면은 2열 같은 폭: 원의 왼쪽 끝이 위아래로 나란하고 누르는 높이 40 */
@media (max-width: 599.98px) {
  .ui-radio-group {
    display: grid;
    grid-template-columns: repeat(2, minmax(0, 1fr));
  }

  .ui-radio-group__item {
    min-height: 40px;
  }
}
</style>
