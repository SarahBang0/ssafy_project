<script setup>
// FR-BID-05.7 「변경됨」 배지. BidCard(05.6)의 배지와 같은 모양·문구이고, 누르면 그 공고 상세의 변경 내역으로 간다.
// FR-BID-03.26 (#1696): 모양은 보조 배지(UiChip soft)와 같고, 링크라 마우스를 올리면 바탕이 --bg-hover가 된다.
defineProps({
  bidNo: { type: String, required: true },
})
</script>

<template>
  <router-link
    :to="{ path: `/bids/${bidNo}`, hash: '#bid-changes' }"
    class="ui-changed-badge"
    aria-label="변경됨, 변경 내역 보기"
  >
    변경됨
  </router-link>
</template>

<style scoped>
.ui-changed-badge {
  display: inline-flex;
  align-items: center;
  flex: none;
  /* 제목 줄 옆에서 글줄(약 22px)과 가운데가 맞도록 칩(약 27px)을 조금 올린다. 칩 줄 안에서는 부모가 0으로 덮는다 */
  align-self: flex-start;
  margin-top: -2px;
  padding: 2px 8px;
  border: 1px solid transparent;
  border-radius: var(--radius-xs);
  background: var(--bg);
  color: var(--sub);
  font-size: var(--fs-chip);
  font-weight: 700;
  line-height: 1.5;
  text-decoration: none;
  white-space: nowrap;
}

.ui-changed-badge:hover {
  background: var(--bg-hover);
}
</style>
