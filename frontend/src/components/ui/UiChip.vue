<script setup>
// 공통 작은 칩. tone으로 색을 고른다 (색 값은 styles/tokens.css 변수). 모양은 디자인 시안 v2 칩(377:8916): 패딩 3×8, 모서리 3, 작은 굵은 글자.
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
        'stage-review',
        'stage-prep',
        'stage-bid',
        'stage-result',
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

.ui-chip--stage-review {
  background: var(--stage-review-bg);
  color: var(--stage-review-fg);
}

.ui-chip--stage-prep {
  background: var(--stage-prep-bg);
  color: var(--stage-prep-fg);
}

.ui-chip--stage-bid {
  background: var(--stage-bid-bg);
  color: var(--stage-bid-fg);
}

.ui-chip--stage-result {
  background: var(--stage-result-bg);
  color: var(--stage-result-fg);
}
</style>
