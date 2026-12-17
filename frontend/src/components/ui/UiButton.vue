<script setup>
// 공통 버튼. v-btn을 감싸 색은 변수로만 정한다. 버튼은 세 가지만 (디자이너 검수 12/08, FR-MYPAGE-01.11):
// 기본 primary(청록 채움: --accent-deep, 마우스 올림 --accent-deeper, FR-BID-01.43 Z0-1) · 보조 line(FR-BID-01.35 G3: 테두리 없이 --bg 바탕, 마우스 올리면 --bg-hover) · 글자 링크 text. 모서리 4, 자간 0. to·href·disabled·loading 등은 그대로 넘어간다.
defineProps({
  variant: {
    type: String,
    default: 'line',
    validator: (v) => ['primary', 'line', 'text'].includes(v),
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
  background: var(--accent-deep) !important;
  color: var(--white) !important;
}

.ui-btn--primary:hover {
  background: var(--accent-deeper) !important;
}

.ui-btn--line {
  background: var(--bg) !important;
  color: var(--ink) !important;
}

.ui-btn--line:hover {
  background: var(--bg-hover) !important;
}

.ui-btn--line :deep(.v-btn__overlay) {
  display: none;
}

.ui-btn--text {
  background: transparent !important;
  color: var(--sub) !important;
}
</style>
