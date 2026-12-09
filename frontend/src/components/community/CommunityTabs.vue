<script setup>
import NavLink from '@/components/layout/NavLink.vue'

// FR-BOARD-01.6 md 미만 위쪽 탭. 첫 줄 「게시판 · 기관 리뷰」(FR-REVIEW-06), 게시판이면 둘째 줄에 분류 칩(가로로 넘김).
// chips: [{ key, label, to, active }] · review: 지금 기관 리뷰 탭인지
defineProps({
  chips: { type: Array, required: true },
  review: { type: Boolean, default: false },
})
</script>

<template>
  <nav aria-label="커뮤니티 메뉴" class="community-tabs mb-4">
    <div class="d-flex border-b text-body-2">
      <NavLink
        to="/posts"
        class="community-tabs__tab px-4 py-2"
        :class="{ 'community-tabs__tab--active font-weight-bold': !review }"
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
    </div>
    <ul v-if="!review" class="community-tabs__chips d-flex ga-2 mt-3 pb-1">
      <li v-for="chip in chips" :key="chip.key" class="flex-0-0">
        <NavLink
          :to="chip.to"
          :current="chip.active"
          class="community-tabs__chip d-block text-body-2 px-3 py-1"
          :class="{ 'community-tabs__chip--active': chip.active }"
        >
          {{ chip.label }}
        </NavLink>
      </li>
    </ul>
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

.community-tabs__chips {
  list-style: none;
  padding-left: 0;
  overflow-x: auto;
  flex-wrap: nowrap;
}

.community-tabs__chip {
  border: 1px solid var(--border);
  border-radius: var(--radius-sm);
  color: var(--sub);
  text-decoration: none;
  white-space: nowrap;
}

.community-tabs__chip--active {
  background: var(--ink);
  border-color: var(--ink);
  color: var(--white);
  font-weight: 700;
}
</style>
