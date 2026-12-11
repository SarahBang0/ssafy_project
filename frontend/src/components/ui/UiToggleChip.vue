<script setup>
// 토글 칩 (FR-BID-01.35 G4): 체크박스 대신 쓰는 켜고 끄는 칩. 모서리 4, 꺼짐 --bg 바탕, 켜짐 청록 바탕 + 체크 표시.
// 안에 진짜 체크박스(눈에 안 보임)를 두어 Space로 켜고 끄고, 읽기 프로그램에는 「체크박스, 선택됨」으로 읽힌다.
// v-model(Boolean)로 쓴다. 바뀌면 update:modelValue를 바로 보낸다(저장 · 적용은 부모 몫)
const model = defineModel({ type: Boolean, default: false })
defineProps({
  label: { type: String, required: true },
  disabled: { type: Boolean, default: false },
  // 안쪽 체크박스 id (화면 테스트 · 바깥 이름표가 찾는 곳, FR-BID-02.27)
  inputId: { type: String, default: undefined },
})
</script>

<template>
  <label
    :for="inputId"
    class="ui-toggle-chip"
    :class="{ 'ui-toggle-chip--on': model, 'ui-toggle-chip--disabled': disabled }"
  >
    <input
      :id="inputId"
      v-model="model"
      type="checkbox"
      class="ui-toggle-chip__input"
      :disabled="disabled"
    />
    <v-icon
      v-if="model"
      icon="mdi-check"
      size="16"
      class="ui-toggle-chip__check"
      aria-hidden="true"
    />
    <span>{{ label }}</span>
  </label>
</template>

<style scoped>
.ui-toggle-chip {
  position: relative;
  display: inline-flex;
  align-items: center;
  gap: 4px;
  min-height: var(--field-h);
  padding: 0 12px;
  border-radius: var(--radius-sm);
  background: var(--bg);
  color: var(--ink);
  font-size: var(--fs-small);
  font-weight: 500;
  white-space: nowrap;
  cursor: pointer;
  user-select: none;
  transition:
    background-color 0.16s ease,
    color 0.16s ease;
}

.ui-toggle-chip:hover {
  background: var(--bg-hover);
}

/* 켜짐: 청록 바탕 + 흰 글자 (--accent-deep 위 흰 글자 5.9:1) */
.ui-toggle-chip--on,
.ui-toggle-chip--on:hover {
  background: var(--accent-deep);
  color: var(--white);
  font-weight: 700;
}

.ui-toggle-chip--disabled {
  opacity: 0.5;
  cursor: default;
}

/* 진짜 체크박스는 눈에 안 보이게 칩 위에 겹쳐 둔다 (키보드 · 읽기 프로그램은 그대로 쓴다) */
.ui-toggle-chip__input {
  position: absolute;
  inset: 0;
  opacity: 0;
  margin: 0;
  cursor: inherit;
}

.ui-toggle-chip:has(.ui-toggle-chip__input:focus-visible) {
  outline: 2px solid var(--accent-strong);
  outline-offset: 2px;
}

.ui-toggle-chip__check {
  margin-left: -2px;
}
</style>
