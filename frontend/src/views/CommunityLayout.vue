<script setup>
// 커뮤니티 틀 (FR-BOARD-01.6, D-86): 경로 줄 + md 이상 왼쪽 LNB / md 미만 위쪽 탭. 안쪽 화면은 중첩 라우트(router-view)가 채운다.
// 틀은 안쪽 화면의 제목(h1)·document.title을 정하지 않는다. 제목은 안쪽 화면이 CommunityTitle로 그린다.
// FR-REVIEW-06 `/posts?tab=reviews`면 router-view 대신 기관 리뷰 탭을 그린다 (D-84 1번: 화면 안 「게시판 · 기관 리뷰」).
// 디자인 시안 v2 D1 377:6835 (FR-BOARD-02.7): 위에 묶음 띠(SectionShell과 같은 모양), 본문은 --page-pad 안쪽에 LNB(--lnb-width) + 사이 --lnb-gap.
import { computed, provide, ref, watch } from 'vue'
import { useDisplay } from 'vuetify'
import { useRoute, useRouter } from 'vue-router'

// FR-BOARD-02.9 M3: 커뮤니티 머리띠 그림은 말풍선 찰떡이다 (다른 구역 SectionShell은 band-420 그대로)
import bandMascot from '@/assets/chaltteok/chat-128.png'

import CommunityTabs from '@/components/community/CommunityTabs.vue'
import NavLink from '@/components/layout/NavLink.vue'
import SideNav from '@/components/layout/SideNav.vue'
import { CURRENT_POST_CATEGORY_KEY } from '@/utils/communityLayout'
import { POST_CATEGORIES, categoryFromQuery } from '@/utils/postCategories'
import { parsePostsQuery, toPostsQuery } from '@/utils/postsQuery'
import ReviewTabView from '@/views/posts/ReviewTabView.vue'

const route = useRoute()
const router = useRouter()
const { mdAndUp } = useDisplay()
const reviewTab = computed(() => route.name === 'posts' && route.query.tab === 'reviews')

// 글 보기가 글을 불러온 뒤 알리는 그 글의 분류. 글(postId)이나 화면이 바뀌면 지운다 (D-86 2절).
const postCategory = ref(null)
provide(CURRENT_POST_CATEGORY_KEY, (category) => {
  postCategory.value = categoryFromQuery(category)
})
watch(
  () => [route.name, route.params.postId],
  () => {
    postCategory.value = null
  },
)

// 표시할 분류: 'ALL'(전체) | 분류 값 | null(표시 없음)
// 목록은 주소의 category(틀린 값이면 전체), 글 보기는 그 글의 분류, 글쓰기·고치기는 표시 없음.
const activeCategory = computed(() => {
  if (reviewTab.value) return null
  if (route.name === 'posts') return categoryFromQuery(route.query.category) ?? 'ALL'
  if (route.name === 'post-detail') return postCategory.value
  return null
})

// 분류 링크는 쪽을 뺀다. 목록 화면에서만 지금 검색어(정리한 값)를 붙인다 (FR-BOARD-02.5).
const postsLink = (category) => {
  const keyword = route.name === 'posts' ? parsePostsQuery(route.query).keyword : undefined
  return router.resolve({ path: '/posts', query: toPostsQuery({ category, keyword }) }).fullPath
}
const categoryLinks = computed(() => [
  { key: 'ALL', label: '전체', to: postsLink(undefined) },
  ...POST_CATEGORIES.map(({ value, label }) => ({
    key: value,
    label,
    to: postsLink(value),
  })),
])
const items = computed(() =>
  categoryLinks.value.map((link) => ({ ...link, active: link.key === activeCategory.value })),
)
const groups = computed(() => [
  { key: 'board', title: '게시판', to: '/posts', selected: !reviewTab.value, items: items.value },
  { key: 'review', title: '기관 리뷰', to: '/posts?tab=reviews', selected: reviewTab.value },
])

// 경로 줄: 지금 화면만 글자, 나머지는 링크. 글쓰기·고치기는 끝에 한 칸이 더 붙고, 글 보기는 「게시판」이 링크이며 지금 화면 글자는 없다 (01.7).
const crumbs = computed(() => {
  const last = { 'post-new': '글쓰기', 'post-edit': '글 수정' }[route.name] ?? null
  const boardIsLink = last || route.name === 'post-detail'
  return [
    { label: '홈', to: '/' },
    { label: '커뮤니티', to: '/posts' },
    boardIsLink ? { label: '게시판', to: '/posts' } : { label: '게시판' },
    ...(last ? [{ label: last }] : []),
  ]
})
</script>

<template>
  <div class="community-layout">
    <div class="community-layout__band">
      <div class="community-layout__band-text">
        <p class="community-layout__band-title">커뮤니티</p>
        <p class="community-layout__band-desc">공공입찰 경험을 나누고 기관 리뷰를 확인합니다</p>
      </div>
      <img :src="bandMascot" alt="" class="community-layout__mascot" />
    </div>

    <div class="community-layout__body" :class="{ 'community-layout__body--side': mdAndUp }">
      <div v-if="mdAndUp" class="community-layout__side flex-0-0">
        <SideNav title="커뮤니티" :groups="groups">
          <template #footer>
            <div class="community-layout__guide mt-4">
              <p class="community-layout__guide-title">이용 안내</p>
              <template v-if="reviewTab">
                <p>리뷰에는 회사명이 보입니다</p>
                <p>리뷰는 기관마다 1개입니다</p>
              </template>
              <p v-else>글에는 회사명이 보입니다</p>
            </div>
          </template>
        </SideNav>
      </div>

      <div class="community-layout__main">
        <CommunityTabs v-if="!mdAndUp" :chips="items" :review="reviewTab" />

        <nav v-if="!reviewTab" aria-label="경로" class="community-layout__crumbs mb-2">
          <template v-for="(crumb, index) in crumbs" :key="index">
            <span v-if="index > 0" class="mx-1" aria-hidden="true">&gt;</span>
            <NavLink v-if="crumb.to" :to="crumb.to" class="community-layout__crumb">
              {{ crumb.label }}
            </NavLink>
            <span v-else aria-current="page">{{ crumb.label }}</span>
          </template>
        </nav>

        <ReviewTabView v-if="reviewTab" />
        <router-view v-else />
      </div>
    </div>
  </div>
</template>

<style scoped>
/* 띠: SectionShell(.section-shell__band)과 같은 모양 */
.community-layout__band {
  position: relative;
  display: flex;
  align-items: center;
  min-height: var(--band-h);
  padding: 20px var(--page-pad);
  overflow: hidden;
  background:
    radial-gradient(
      60% 160% at 0% 0%,
      var(--band-glow) 0%,
      var(--band-glow-mid) 60%,
      var(--band-glow-end) 100%
    ),
    var(--band-bg);
}

.community-layout__band-text {
  position: relative;
  z-index: 1;
  min-width: 0;
}

.community-layout__band-title {
  font-size: var(--fs-band-title);
  font-weight: 700;
  line-height: 1.4;
  color: var(--ink);
}

.community-layout__band-desc {
  margin-top: 5px;
  font-size: var(--fs-body);
  line-height: 1.5;
  color: var(--sub);
}

.community-layout__mascot {
  position: absolute;
  top: calc(var(--band-mascot) * -0.123);
  right: calc(var(--page-pad) - var(--band-mascot) * 0.224);
  width: var(--band-mascot);
  height: var(--band-mascot);
  mix-blend-mode: multiply;
  pointer-events: none;
  /* 숨쉬기 (FR-BOARD-02.9 M3): 아래 가운데를 기준으로 100% ↔ 103%, 4초에 한 번. transform만 바꾼다 */
  transform-origin: 50% 100%;
  animation: community-layout-breathe 4s ease-in-out infinite;
}

@keyframes community-layout-breathe {
  0%,
  100% {
    transform: scale(1);
  }

  50% {
    transform: scale(1.03);
  }
}

@media (prefers-reduced-motion: reduce) {
  .community-layout__mascot {
    animation: none;
  }
}

.community-layout__body {
  padding: 24px var(--page-pad) 48px;
}

.community-layout__body--side {
  display: flex;
  gap: var(--lnb-gap);
  padding-top: var(--section-top);
  padding-bottom: 64px;
}

.community-layout__side {
  width: var(--lnb-width);
}

.community-layout__main {
  flex: 1 1 0;
  min-width: 0;
}

.community-layout__crumbs {
  font-size: var(--fs-meta);
  color: var(--mute);
}

.community-layout__crumb {
  color: inherit;
}

.community-layout__guide {
  padding: 17px;
  font-size: var(--fs-meta);
  line-height: 1.8;
  color: var(--sub);
  background: var(--white);
  border: 1px solid var(--line);
}

.community-layout__guide-title {
  margin-bottom: 6px;
  font-size: var(--fs-small);
  font-weight: 700;
  color: var(--ink);
}

@media (max-width: 959.98px) {
  .community-layout__mascot {
    display: none;
  }
}
</style>
