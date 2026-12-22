<script setup>
// FR-BOARD-01.6 커뮤니티 안쪽 화면의 제목 줄 (D-86 3절). 제목은 안쪽 화면이 글자로 정하고 h1은 여기서 하나만 그린다.
// FR-BOARD-02.9 M6: 제목 줄의 「글쓰기」는 없앴다. 글쓰기 버튼은 목록 건수 줄 오른쪽 하나뿐이다.
// FR-MYPAGE-01.32 2-5: 위쪽 탭과 이름이 같은 제목(tabNamed)은 md 미만에서 눈에만 안 보이게 한다 (h1은 남고 자리는 차지하지 않는다).
import { useDisplay } from 'vuetify'

defineProps({
  title: { type: String, required: true },
  tabNamed: { type: Boolean, default: false },
})

const { mdAndUp } = useDisplay()
</script>

<template>
  <div
    class="d-flex align-center justify-space-between ga-2 mb-4"
    :class="{ 'd-sr-only': tabNamed && !mdAndUp }"
  >
    <!-- tabindex: 「내 활동」에서 마지막 리뷰를 지우면 제목으로 초점이 온다 (FR-MYPAGE-02.6) -->
    <h1 class="community-title" tabindex="-1">{{ title }}</h1>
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
