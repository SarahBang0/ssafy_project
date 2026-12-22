<script setup>
// 공통 작은 칩. tone으로 색을 고른다 (색 값은 styles/tokens.css 변수). 모양은 디자인 시안 v2 칩(377:8916): 패딩 3×8, 모서리 3, 작은 굵은 글자.
// step-1 ~ 5: 보드 단계 색. 입찰 진행 보드 칩과 같은 --step-* (FR-MYPAGE-01.30 2차)
// keyword: 연한 청록 바탕 + 청록 글자 (FR-MYPAGE-01.9)
defineProps({
  tone: {
    type: String,
    default: 'soft',
    validator: (v) =>
      [
        'soft',
        'keyword',
        'line',
        'ink',
        'deep',
        'accent',
        'ok',
        'warn',
        'mute',
        'danger',
        'step-1',
        'step-2',
        'step-3',
        'step-4',
        'step-5',
      ].includes(v),
  },
})
</script>

<template>
  <span class="ui-chip" :class="`ui-chip--${tone}`"><slot /></span>
</template>

<style scoped>
.ui-chip {
  display: inline-flex;
  align-items: center;
  gap: 4px;
  flex: 0 0 auto;
  padding: 2px 8px;
  border: 1px solid transparent;
  border-radius: var(--radius-xs);
  font-size: var(--fs-chip);
  font-weight: 700;
  line-height: 1.5;
  white-space: nowrap;
}

.ui-chip--soft {
  background: var(--bg);
  color: var(--sub);
}

.ui-chip--keyword {
  background: var(--accent-soft);
  color: var(--accent-strong);
}

.ui-chip--line {
  border-color: var(--border);
  color: var(--ink);
}

.ui-chip--ink {
  background: var(--ink);
  color: var(--white);
}

.ui-chip--deep {
  background: var(--accent-deep);
  color: var(--white);
}

.ui-chip--accent {
  background: var(--accent);
  color: var(--white);
}

.ui-chip--ok {
  background: var(--ok-bg);
  color: var(--ok-fg);
  border-color: var(--ok-fg);
}

.ui-chip--warn {
  background: var(--warn-bg);
  color: var(--warn-fg);
  border-color: var(--warn-fg);
}

.ui-chip--mute {
  background: var(--bg);
  color: var(--sub);
  border-color: var(--border);
}

.ui-chip--danger {
  border-color: var(--danger);
  color: var(--danger);
}

.ui-chip--step-1 {
  background: var(--step-1-bg);
  color: var(--step-1-fg);
}

.ui-chip--step-2 {
  background: var(--step-2-bg);
  color: var(--step-2-fg);
}

.ui-chip--step-3 {
  background: var(--step-3-bg);
  color: var(--step-3-fg);
}

.ui-chip--step-4 {
  background: var(--step-4-bg);
  color: var(--step-4-fg);
}

.ui-chip--step-5 {
  background: var(--step-5-bg);
  color: var(--step-5-fg);
}
</style>
