<script setup>
// 커뮤니티 틀 (FR-BOARD-01.6, D-86): 경로 줄 + md 이상 왼쪽 LNB / md 미만 위쪽 탭. 안쪽 화면은 중첩 라우트(router-view)가 채운다.
// 틀은 안쪽 화면의 제목(h1)·document.title을 정하지 않는다. 제목은 안쪽 화면이 CommunityTitle로 그린다.
// FR-REVIEW-06 `/posts?tab=reviews`면 router-view 대신 기관 리뷰 탭을 그린다 (D-84 1번: 화면 안 「게시판 · 기관 리뷰」).
import { computed, provide, ref, watch } from 'vue'
import { useDisplay } from 'vuetify'
import { useRoute, useRouter } from 'vue-router'

import CommunityTabs from '@/components/community/CommunityTabs.vue'
import NavLink from '@/components/layout/NavLink.vue'
import SideNav from '@/components/layout/SideNav.vue'
import { CURRENT_POST_CATEGORY_KEY, showsWriteButton } from '@/utils/communityLayout'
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
  <v-container class="py-8">
    <v-row>
      <v-col v-if="mdAndUp" cols="auto">
        <div class="community-layout__side" style="width: 200px">
          <SideNav title="커뮤니티" :groups="groups">
            <template #footer>
              <v-btn
                v-if="showsWriteButton(route.name) && !reviewTab"
                to="/posts/new"
                block
                color="grey-darken-4"
                prepend-icon="mdi-pencil"
                class="mt-4"
              >
                글쓰기
              </v-btn>
              <div class="community-layout__guide text-caption text-grey-darken-1 mt-4 pa-3">
                <p class="text-body-2 font-weight-bold text-grey-darken-4 mb-1">이용 안내</p>
                <template v-if="reviewTab">
                  <p>리뷰에는 회사명이 보입니다</p>
                  <p>리뷰는 기관마다 1개입니다</p>
                </template>
                <p v-else>글에는 회사명이 보여요</p>
              </div>
            </template>
          </SideNav>
        </div>
      </v-col>

      <v-col class="community-layout__main">
        <CommunityTabs v-if="!mdAndUp" :chips="items" :review="reviewTab" />

        <nav v-if="!reviewTab" aria-label="경로" class="text-caption text-grey-darken-1 mb-2">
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
      </v-col>
    </v-row>
  </v-container>
</template>

<style scoped>
.community-layout__main {
  min-width: 0;
}

.community-layout__crumb {
  color: inherit;
}

.community-layout__guide {
  border: 1px solid #e0e0e0;
  border-radius: 4px;
}
</style>
