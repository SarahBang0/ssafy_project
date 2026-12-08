<script setup>
// 공통 버튼. v-btn을 감싸 색은 변수로만 정한다. 디자인 시안 v2 버튼(377:8916): 기본 검정 · 보조 흰 바탕 + 테두리 · 강조 청록 #0E8A9C. to·href·disabled·loading 등은 그대로 넘어간다.
defineProps({
  variant: {
    type: String,
    default: 'line',
    validator: (v) => ['primary', 'line', 'text', 'accent'].includes(v),
  },
  small: { type: Boolean, default: false },
})
</script>

<template>
  <v-btn
    type="button"
    variant="flat"
    :size="small ? 'small' : 'default'"
    class="ui-btn"
    :class="`ui-btn--${variant}`"
  >
    <slot />
  </v-btn>
</template>

<style scoped>
.ui-btn {
  border-radius: var(--radius-sm);
  font-size: var(--fs-small);
  font-weight: 700;
  letter-spacing: 0;
}

.ui-btn--primary {
  background: var(--ink) !important;
  color: var(--white) !important;
}

.ui-btn--line {
  background: var(--white) !important;
  color: var(--ink) !important;
  border: 1px solid var(--border);
}

.ui-btn--text {
  background: transparent !important;
  color: var(--sub) !important;
}

.ui-btn--accent {
  background: var(--accent-strong) !important;
  color: var(--white) !important;
}
</style>
