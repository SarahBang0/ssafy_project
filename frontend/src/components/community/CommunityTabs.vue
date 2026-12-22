<script setup>
import NavLink from '@/components/layout/NavLink.vue'

// FR-BOARD-01.6 md 미만 위쪽 탭 「게시판 · 기관 리뷰」(FR-REVIEW-06). 분류 칩 줄은 게시판 목록의 제목 아래로 옮겼다 (FR-MYPAGE-01.32).
// FR-MYPAGE-02.4: 로그인했으면(showMine) 셋째 탭 「내 활동」이 붙고, 그 화면(mine)에서는 이 탭만 활성이다.
// review: 지금 기관 리뷰 탭인지 · mine: 지금 내 활동인지 · showMine: 「내 활동」 탭을 보일지
defineProps({
  review: { type: Boolean, default: false },
  mine: { type: Boolean, default: false },
  showMine: { type: Boolean, default: false },
})
</script>

<template>
  <nav aria-label="커뮤니티 메뉴" class="community-tabs mb-4">
    <div class="d-flex border-b text-body-2">
      <NavLink
        to="/posts"
        class="community-tabs__tab px-4 py-2"
        :class="{ 'community-tabs__tab--active font-weight-bold': !review && !mine }"
      >
        게시판
      </NavLink>
      <NavLink
        to="/posts?tab=reviews"
        :current="review"
        class="community-tabs__tab px-4 py-2"
        :class="{ 'community-tabs__tab--active font-weight-bold': review }"
      >
        기관 리뷰
      </NavLink>
      <NavLink
        v-if="showMine"
        to="/posts/mine"
        :current="mine"
        class="community-tabs__tab px-4 py-2"
        :class="{ 'community-tabs__tab--active font-weight-bold': mine }"
      >
        내 활동
      </NavLink>
    </div>
  </nav>
</template>

<style scoped>
.community-tabs__tab {
  color: inherit;
  text-decoration: none;
  white-space: nowrap;
}

.community-tabs__tab--active {
  border-bottom: 2px solid var(--ink);
}
</style>
