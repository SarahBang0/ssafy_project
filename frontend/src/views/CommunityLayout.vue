<script setup>
// 커뮤니티 틀 (FR-BOARD-01.6, D-86): 경로 줄 + md 이상 왼쪽 LNB / md 미만 위쪽 탭. 안쪽 화면은 중첩 라우트(router-view)가 채운다.
// 틀은 안쪽 화면의 제목(h1)·document.title을 정하지 않는다. 제목은 안쪽 화면이 CommunityTitle로 그린다.
// FR-REVIEW-06 `/posts?tab=reviews`면 router-view 대신 기관 리뷰 탭을 그린다 (D-84 1번: 화면 안 「게시판 · 기관 리뷰」).
// 디자인 시안 v2 D1 377:6835 (FR-BOARD-02.7): 위에 묶음 띠(SectionShell과 같은 모양), 본문은 --page-pad 안쪽에 LNB(--lnb-width) + 사이 --lnb-gap.
import { computed, provide, ref, watch } from 'vue'
import { useDisplay } from 'vuetify'
import { useRoute, useRouter } from 'vue-router'

// FR-BOARD-01.15 4번: 머리띠 그림은 다른 구역(SectionShell)과 같은 420px 원본 찰떡 + 말풍선 SVG다 (chat-128.png는 128px라 210px로 키우면 흐렸다)
import bandMascot from '@/assets/chaltteok/band-420.jpg'

import CommunityTabs from '@/components/community/CommunityTabs.vue'
import NavLink from '@/components/layout/NavLink.vue'
import SideNav from '@/components/layout/SideNav.vue'
import { useAuthStore } from '@/stores/auth'
import { CATEGORY_CHIPS_KEY, CURRENT_POST_CATEGORY_KEY } from '@/utils/communityLayout'
import { POST_CATEGORIES, categoryFromQuery } from '@/utils/postCategories'
import { parsePostsQuery, toPostsQuery } from '@/utils/postsQuery'
import ReviewTabView from '@/views/posts/ReviewTabView.vue'

const route = useRoute()
const router = useRouter()
const { mdAndUp } = useDisplay()
const reviewTab = computed(() => route.name === 'posts' && route.query.tab === 'reviews')
// FR-MYPAGE-02.4: 「내 활동」 `/posts/mine`. 메뉴(LNB 묶음 · 위쪽 탭)는 로그인했을 때만 둔다
const myActivity = computed(() => route.name === 'my-activity')
const auth = useAuthStore()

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
// 목록은 주소의 category(틀린 값이면 전체), 글 보기·고치기는 그 글의 분류, 글쓰기는 주소의 category(없거나 틀리면 전체) (FR-BOARD-01.15 2번).
const activeCategory = computed(() => {
  if (reviewTab.value) return null
  if (route.name === 'posts') return categoryFromQuery(route.query.category) ?? 'ALL'
  if (route.name === 'post-new') return categoryFromQuery(route.query.category) ?? 'ALL'
  if (route.name === 'post-detail' || route.name === 'post-edit') return postCategory.value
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
// FR-MYPAGE-01.32 [2]: md 미만 분류 칩은 게시판 목록 화면이 건수 줄 위에 그린다
provide(CATEGORY_CHIPS_KEY, items)
const groups = computed(() => [
  {
    key: 'board',
    title: '게시판',
    to: '/posts',
    selected: !reviewTab.value && !myActivity.value,
    items: items.value,
  },
  { key: 'review', title: '기관 리뷰', to: '/posts?tab=reviews', selected: reviewTab.value },
  ...(auth.isLoggedIn
    ? [{ key: 'mine', title: '내 활동', to: '/posts/mine', selected: myActivity.value }]
    : []),
])

// FR-BOARD-01.15 3번: md 이상에서 글쓰기 · 글 수정은 경로 줄과 제목 사이를 12px 더 벌린다 (mb-2 8px → mb-5 20px)
const writing = computed(() => route.name === 'post-new' || route.name === 'post-edit')

// 경로 줄: 지금 화면만 글자, 나머지는 링크. 글쓰기·고치기는 끝에 한 칸이 더 붙고, 글 보기는 「게시판」이 링크이며 지금 화면 글자는 없다 (01.7).
const crumbs = computed(() => {
  if (myActivity.value || reviewTab.value)
    return [
      { label: '홈', to: '/' },
      { label: '커뮤니티', to: '/posts' },
      { label: myActivity.value ? '내 활동' : '기관 리뷰' },
    ]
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
      <!-- FR-BOARD-01.15 4번: 찰떡(420px 원본)과 말풍선은 한 상자에서 같이 숨쉰다. 둘 다 꾸밈이다.
           FR-BOARD-02.10 9번: 곱하기 섞기는 찰떡 겹에만 준다 (말풍선까지 곱하면 옅은 바탕이 띠 색으로 어두워진다) -->
      <div class="community-layout__mascot" aria-hidden="true">
        <div class="community-layout__mascot-layer community-layout__mascot-layer--multiply">
          <img :src="bandMascot" alt="" class="community-layout__mascot-img" />
        </div>
        <div class="community-layout__mascot-layer">
          <svg class="community-layout__bubble" viewBox="0 0 54 48" fill="none">
            <path
              class="community-layout__bubble-shape"
              d="M12 2H42A10 10 0 0 1 52 12V26A10 10 0 0 1 42 36H22L11 45L13 36H12A10 10 0 0 1 2 26V12A10 10 0 0 1 12 2Z"
            />
            <circle class="community-layout__bubble-dot" cx="17" cy="19" r="3" />
            <circle class="community-layout__bubble-dot" cx="27" cy="19" r="3" />
            <circle class="community-layout__bubble-dot" cx="37" cy="19" r="3" />
          </svg>
        </div>
      </div>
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
              <!-- FR-MYPAGE-02.4 · 02.6: 내 활동의 글 · 댓글 줄에는 수정·삭제 단추가 없어 어디서 하는지 알린다 (리뷰는 리뷰 탭에서 한다) -->
              <p v-else-if="myActivity">글과 댓글은 글 화면에서 수정·삭제할 수 있습니다</p>
              <p v-else>글에는 회사명이 보입니다</p>
            </div>
          </template>
        </SideNav>
      </div>

      <div class="community-layout__main">
        <!-- FR-MYPAGE-01.32 2-1: md 미만은 배너 → 경로 줄 → 탭이다. 기관 리뷰의 경로 줄도 md 미만에만 있다(탭의 세로 자리가 같게) -->
        <nav
          v-if="!reviewTab || !mdAndUp"
          aria-label="경로"
          class="community-layout__crumbs"
          :class="writing && mdAndUp ? 'mb-5' : 'mb-2'"
        >
          <template v-for="(crumb, index) in crumbs" :key="index">
            <span v-if="index > 0" class="mx-1" aria-hidden="true">&gt;</span>
            <NavLink v-if="crumb.to" :to="crumb.to" class="community-layout__crumb">
              {{ crumb.label }}
            </NavLink>
            <span v-else aria-current="page">{{ crumb.label }}</span>
          </template>
        </nav>

        <CommunityTabs
          v-if="!mdAndUp"
          :review="reviewTab"
          :mine="myActivity"
          :show-mine="auth.isLoggedIn"
        />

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
  pointer-events: none;
}

/* 두 겹(찰떡 · 말풍선)은 크기 · 기준점 · 움직임이 같아 한 덩어리처럼 숨쉰다 */
.community-layout__mascot-layer {
  position: absolute;
  inset: 0;
  /* 숨쉬기 (FR-BOARD-02.9 M3): 아래 가운데를 기준으로 100% ↔ 103%, 4초에 한 번. transform만 바꾼다 */
  transform-origin: 50% 100%;
  animation: community-layout-breathe 4s ease-in-out infinite;
}

.community-layout__mascot-layer--multiply {
  mix-blend-mode: multiply;
}

/* FR-BOARD-01.15 4번: 찰떡(420px 원본)은 예전 128px 그림 속 찰떡과 같은 크기 · 자리가 되도록 상자의 88%로 줄여 아래 가운데 쪽에 둔다.
   말풍선은 예전 그림의 자리(오른쪽 위, 찰떡 머리 위 오른쪽)에 SVG로 그린다. 한 상자 안이라 같이 숨쉰다 */
.community-layout__mascot-img {
  position: absolute;
  top: 10%;
  left: 6%;
  width: 88%;
  height: 88%;
}

/* FR-BOARD-02.10 9번: 홈 찰떡 말풍선(HomePickCards .pick__bubble)과 같은 계열이다. 옅은 민트 바탕 + 옅은 청록 그림자, 선 없음, 청록 점 세 개.
   꼬리는 왼쪽 아래 찰떡 쪽. 꼬리까지 그림자가 지도록 box-shadow 대신 drop-shadow를 쓴다 */
.community-layout__bubble {
  position: absolute;
  top: 21.9%;
  left: 64.1%;
  width: 21.1%;
  height: 18.75%;
  overflow: visible;
  filter: drop-shadow(0 2px 5px color-mix(in srgb, var(--accent-strong) 28%, transparent));
}

.community-layout__bubble-shape {
  fill: var(--fab-bg);
}

.community-layout__bubble-dot {
  fill: var(--accent);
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
  .community-layout__mascot-layer {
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

  /* FR-MYPAGE-01.32 2-1: 경로 줄은 배너 아래 16px */
  .community-layout__body {
    padding-top: 16px;
  }
}
</style>
