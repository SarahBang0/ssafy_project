<script setup>
// FR-BOARD-01.6 커뮤니티 안쪽 화면의 제목 줄 (D-86 3절). 제목은 안쪽 화면이 글자로 정하고 h1은 여기서 하나만 그린다.
// FR-BOARD-02.9 M6: 제목 줄의 「글쓰기」는 없앴다. 글쓰기 버튼은 목록 건수 줄 오른쪽 하나뿐이다.
// FR-BOARD-02.10 6번: 기본 슬롯은 제목 오른쪽 자리다 (게시판 목록의 검색 칸). 좁으면 다음 줄로 내려간다.
defineProps({
  title: { type: String, required: true },
})
</script>

<template>
  <div class="d-flex flex-wrap align-center justify-space-between ga-2 mb-4">
    <h1 class="community-title">{{ title }}</h1>
    <slot />
  </div>
</template>

<style scoped>
.community-title {
  min-width: 0;
  font-size: var(--fs-page-title);
  font-weight: 700;
  color: var(--ink);
  word-break: keep-all;
  overflow-wrap: anywhere;
}
</style>
