<script setup>
// 공고 상세의 구역 바로 가기 (와이어프레임 B3). 주소는 바꾸지 않고 그 구역으로 스크롤한다.
// 기관 코드가 있으면 「기관 정보」는 기관 상세 링크다.
// FR-BID-04.2 (시안 377:4924): 맨 끝에 「이 공고 이야기 n」(관련 게시물 구역 #bid-posts로). n은 관련 게시물 전체 건수이고,
// 아직 모르면(불러오는 중 · 실패) 숫자 없이 「이 공고 이야기」다.
defineProps({
  agencyCode: { type: String, default: null },
  postCount: { type: Number, default: null },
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
    <button type="button" data-testid="bid-anchor-posts" @click="go('bid-posts')">
      {{ postCount === null ? '이 공고 이야기' : '이 공고 이야기 '
      }}<span v-if="postCount !== null" class="ui-num">{{
        postCount.toLocaleString('ko-KR')
      }}</span>
    </button>
  </nav>
</template>

<style scoped>
/* FR-BID-03.13 디자인 시안 v2 B3: 탭 모양 바로가기 (회색 보통 글자, 첫 칸은 검정 굵게 + 청록 밑줄) */
.bid-anchors {
  display: flex;
  gap: 29px;
  overflow-x: auto;
  border-bottom: 1px solid var(--line);
}

.bid-anchors > * {
  padding: 0 2px 12px;
  border-bottom: 2px solid transparent;
  color: var(--mute);
  font-size: var(--fs-tab);
  font-weight: 500;
  text-decoration: none;
  white-space: nowrap;
}

.bid-anchors > :first-child {
  border-bottom-color: var(--accent-strong);
  color: var(--ink);
  font-weight: 700;
}

.bid-anchors > :hover {
  color: var(--ink);
}
</style>
