<script setup>
// FR-BID-05.7 「변경됨」 배지. BidCard(05.6)의 배지와 같은 모양·문구이고, 누르면 그 공고 상세의 변경 내역으로 간다.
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
  flex: none;
  align-self: flex-start;
  margin-top: 3px;
  padding: 1px 6px;
  border: 1px solid var(--accent);
  border-radius: var(--radius-sm);
  background: var(--accent-soft);
  color: var(--accent-strong);
  font-size: 0.6875rem;
  font-weight: 700;
  text-decoration: none;
  white-space: nowrap;
}
</style>
