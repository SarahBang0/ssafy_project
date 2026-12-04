<script setup>
// 게시판 목록 화면 (FR-BOARD-02.4). 주소(route.query.page)가 유일한 출처다.
// 쪽이 바뀌면 getPosts로 다시 부르고, 쪽 이동은 router.push로 주소의 page만 바꾼다 (1쪽은 주소에서 뺀다).
// 검색창은 보이기만 한다 (검색 동작·분류 거르기는 02.5, 빈·오류 화면은 02.6). 오류면 줄 없이 둔다.
import { computed, ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'

import { getPosts } from '@/api/posts'
import CommunityTitle from '@/components/community/CommunityTitle.vue'
import ListPagination from '@/components/ListPagination.vue'
import SearchBox from '@/components/SearchBox.vue'
import { formatExactTime, formatRelativeTime } from '@/utils/dateText'
import { POST_CATEGORIES } from '@/utils/postCategories'
import { parsePostsQuery } from '@/utils/postsQuery'

const SKELETON_COUNT = 5
const WITHDRAWN_NAME = '탈퇴한 회원'

const route = useRoute()
const router = useRouter()

const loading = ref(true)
const items = ref([])
const page = ref(1)
const size = ref(20)
const totalCount = ref(0)
const failed = ref(false)
const now = ref(new Date()) // 상대 날짜 기준. 응답을 받을 때 한 번 잡는다
const keyword = ref('') // 보이기만 한다. 검색 동작은 02.5

let latestRequest = 0 // 요청마다 올리는 번호. 마지막 번호의 응답만 반영한다

const currentPage = computed(() => parsePostsQuery(route.query).page)

function load(targetPage) {
  const requestId = ++latestRequest
  loading.value = true
  failed.value = false

  getPosts({ page: targetPage }).then(
    (body) => {
      if (requestId !== latestRequest) return
      items.value = body.items
      page.value = body.page
      size.value = body.size
      totalCount.value = body.totalCount
      now.value = new Date()
      loading.value = false
    },
    () => {
      if (requestId !== latestRequest) return
      items.value = []
      failed.value = true
      loading.value = false
    },
  )
}

watch(
  currentPage,
  (target) => {
    if (route.name !== 'posts') return // 다른 화면으로 떠나는 중
    load(target)
  },
  { immediate: true },
)

const ready = computed(() => !loading.value && !failed.value)

function categoryLabel(category) {
  return POST_CATEGORIES.find((item) => item.value === category)?.label ?? ''
}

function authorName(author) {
  return author.withdrawn ? WITHDRAWN_NAME : author.companyName
}

// 다른 query는 그대로 두고 page만 바꾼다. 1쪽은 주소에서 뺀다.
// 쪽을 바꾸면 새 쪽을 목록 위부터 보인다 (#693 리뷰). 뒤로 가기는 브라우저가 보던 자리로 돌린다.
async function goPage(next) {
  const query = { ...route.query }
  delete query.page
  if (next !== 1) query.page = String(next)
  await router.push({ name: 'posts', query })
  window.scrollTo({ top: 0 })
}
</script>

<template>
  <div>
    <CommunityTitle title="게시판" />

    <div class="d-flex align-center ga-3 mb-4">
      <div class="post-list-view__search">
        <SearchBox v-model="keyword" placeholder="제목·내용 검색" aria-label="게시판 검색" />
      </div>
      <p v-if="ready" class="post-list-view__count text-body-2 text-no-wrap ml-auto">
        <span class="font-weight-bold">전체</span>
        {{ totalCount.toLocaleString('ko-KR') }}
      </p>
    </div>

    <div class="post-list-view__list">
      <template v-if="loading">
        <div role="status">
          <span class="d-sr-only">글 목록을 불러오는 중이에요</span>
        </div>
        <div aria-hidden="true">
          <v-skeleton-loader
            v-for="n in SKELETON_COUNT"
            :key="n"
            boilerplate
            type="list-item-two-line"
            color="transparent"
          />
        </div>
      </template>

      <ul v-else-if="ready" class="post-list-view__rows">
        <li v-for="item in items" :key="item.postId" class="post-list-view__row">
          <router-link :to="`/posts/${item.postId}`" class="post-list-view__link">
            <span class="d-flex align-center ga-2">
              <v-chip
                v-if="categoryLabel(item.category)"
                size="small"
                label
                variant="flat"
                color="grey-lighten-3"
                class="flex-0-0"
              >
                {{ categoryLabel(item.category) }}
              </v-chip>
              <span class="post-list-view__title text-body-1 font-weight-bold text-truncate">
                {{ item.title }}
              </span>
            </span>
            <span class="d-block text-body-2 mt-1">
              <span class="font-weight-bold">{{ authorName(item.author) }}</span>
              <span class="text-grey-darken-1">
                ·
                <time :datetime="item.createdAt" :title="formatExactTime(item.createdAt)">
                  {{ formatRelativeTime(item.createdAt, now) }}
                </time>
              </span>
            </span>
          </router-link>
        </li>
      </ul>
    </div>

    <div v-if="ready" class="d-flex justify-center">
      <ListPagination :page="page" :size="size" :total-count="totalCount" @update:page="goPage" />
    </div>
  </div>
</template>

<style scoped>
.post-list-view__search {
  flex: 1 1 0;
  min-width: 0;
  max-width: 360px;
}

.post-list-view__list {
  border-top: 2px solid #212121;
}

.post-list-view__rows {
  list-style: none;
  padding: 0;
  margin: 0;
}

.post-list-view__row {
  border-bottom: 1px solid #eeeeee;
}

.post-list-view__link {
  display: block;
  min-width: 0;
  padding: 16px 8px;
  color: inherit;
  text-decoration: none;
}

.post-list-view__title {
  min-width: 0;
}
</style>
