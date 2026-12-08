<script setup>
// 공고 상세의 구역 바로 가기 (와이어프레임 B3). 주소는 바꾸지 않고 그 구역으로 스크롤한다.
// 기관 코드가 있으면 「기관 정보」는 기관 상세 링크다.
defineProps({
  agencyCode: { type: String, default: null },
})

const SECTIONS = [
  { id: 'bid-info', label: '공고 정보' },
  { id: 'bid-qualification', label: '자격 검사' },
  { id: 'bid-changes', label: '변경 내역' },
]

function go(id) {
  document.getElementById(id)?.scrollIntoView({ behavior: 'smooth', block: 'start' })
}
</script>

<template>
  <nav aria-label="공고 구역" class="bid-anchors">
    <button v-for="section in SECTIONS" :key="section.id" type="button" @click="go(section.id)">
      {{ section.label }}
    </button>
    <router-link v-if="agencyCode" :to="`/agencies/${encodeURIComponent(agencyCode)}`">
      기관 정보
    </router-link>
  </nav>
</template>

<style scoped>
.bid-anchors {
  display: flex;
  gap: 24px;
  overflow-x: auto;
  border-bottom: 1px solid var(--line);
}

.bid-anchors > * {
  padding: 10px 2px;
  color: var(--ink);
  font-size: 0.9375rem;
  font-weight: 700;
  text-decoration: none;
  white-space: nowrap;
}
</style>
