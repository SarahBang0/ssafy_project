<script setup>
// FR-MYPAGE-02.4 「내 활동」 `/posts/mine`: 내가 쓴 글 · 댓글 · 리뷰를 탭 셋으로 모아 본다 (로그인 필요, 커뮤니티 틀 안).
// 근거: docs/requirements/MYPAGE.md 「FR-MYPAGE-02.4 정한 것」 1~6번. 조회만 하고 수정·삭제 단추는 두지 않는다.
// 주소(?tab=comments|reviews, ?page=)가 유일한 출처다. 글 탭은 기본이라 주소에서 뺀다. 탭을 바꾸면 1쪽이다.
// 개수는 처음 열 때 세 목록 1쪽을 불러 totalCount로 채운다 (못 받은 탭은 숫자를 비운다).
// 서버(FR-MYPAGE-02.1~02.3)가 없어 api/myActivity.js가 07 예시 모양의 가짜 응답을 준다 (utils/mockMode.js: 꺼진 배포에서는 「준비 중입니다」).
// 화면 상태(view): loading · error · rows · empty(쓴 것 없음) · past-end(쪽 넘침, 저절로 옮기지 않고 「첫 쪽으로」).
import { computed, ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'

import { getMyComments, getMyPosts, getMyReviews } from '@/api/myActivity'
import CommunityTitle from '@/components/community/CommunityTitle.vue'
import ListPagination from '@/components/ListPagination.vue'
import PostListRow from '@/components/posts/PostListRow.vue'
import RetryNotice from '@/components/RetryNotice.vue'
import ReviewListRow from '@/components/review/ReviewListRow.vue'
import UiMockNote from '@/components/ui/UiMockNote.vue'
import UiNotReady from '@/components/ui/UiNotReady.vue'
import UiTabs from '@/components/ui/UiTabs.vue'
import { formatExactTime, formatRelativeTime } from '@/utils/dateText'
import { LIST_PAGE_SIZE } from '@/utils/listPageSize'
import { USE_MOCK } from '@/utils/mockMode'
import { firstValue, parsePage } from '@/utils/searchQuery'

const SKELETON_COUNT = 5
const TAB_KEYS = ['posts', 'comments', 'reviews']
// 탭마다 부르는 함수와 문구
const TABS = {
  posts: {
    label: '글',
    fetch: getMyPosts,
    loading: '내가 쓴 글을 불러오는 중입니다',
    failed: '내가 쓴 글을 불러오지 못했습니다',
    empty: '아직 쓴 글이 없습니다',
    pastEnd: '이 쪽에는 글이 없습니다',
  },
  comments: {
    label: '댓글',
    fetch: getMyComments,
    loading: '내가 쓴 댓글을 불러오는 중입니다',
    failed: '내가 쓴 댓글을 불러오지 못했습니다',
    empty: '아직 쓴 댓글이 없습니다',
    pastEnd: '이 쪽에는 댓글이 없습니다',
  },
  reviews: {
    label: '리뷰',
    fetch: getMyReviews,
    loading: '내가 쓴 리뷰를 불러오는 중입니다',
    failed: '내가 쓴 리뷰를 불러오지 못했습니다',
    empty: '아직 쓴 리뷰가 없습니다',
    pastEnd: '이 쪽에는 리뷰가 없습니다',
  },
}

const route = useRoute()
const router = useRouter()

// 주소 → 지금 탭 · 쪽. 틀린 탭은 글 탭, 틀린 쪽은 1쪽이다 (주소는 고치지 않는다)
const tab = computed(() => {
  const value = firstValue(route.query, 'tab')
  return value === 'comments' || value === 'reviews' ? value : 'posts'
})
const page = computed(() => parsePage(firstValue(route.query, 'page')))
const listKey = computed(() => `${tab.value}|${page.value}`)
const text = computed(() => TABS[tab.value])

const loading = ref(true)
const failed = ref(false)
const retrying = ref(false) // 「다시 시도」를 누른 뒤 응답이 올 때까지 true (오류 안내를 두고 버튼을 막는다)
const items = ref([])
const totalCount = ref(0)
const now = ref(new Date()) // 상대 시각 기준. 응답을 받을 때 한 번 잡는다
const counts = ref({ posts: undefined, comments: undefined, reviews: undefined })

let latestRequest = 0 // 요청마다 올리는 번호. 마지막 번호의 응답만 화면에 반영한다

function load() {
  const requestId = ++latestRequest
  const current = tab.value
  loading.value = true
  failed.value = false
  TABS[current].fetch({ page: page.value, size: LIST_PAGE_SIZE }).then(
    (body) => {
      if (requestId !== latestRequest) return
      items.value = body.items
      totalCount.value = body.totalCount
      counts.value[current] = body.totalCount
      now.value = new Date()
      loading.value = false
      retrying.value = false
    },
    () => {
      if (requestId !== latestRequest) return
      items.value = []
      failed.value = true
      loading.value = false
      retrying.value = false
    },
  )
}

// 처음 열 때 지금 탭이 아닌 두 목록의 1쪽을 불러 개수만 채운다 (지금 탭은 load가 채운다). 실패하면 그 탭 숫자는 비워 둔다.
function loadOtherCounts() {
  for (const key of TAB_KEYS.filter((name) => name !== tab.value)) {
    TABS[key].fetch({ page: 1, size: LIST_PAGE_SIZE }).then(
      (body) => {
        counts.value[key] = body.totalCount
      },
      () => {},
    )
  }
}

if (USE_MOCK) {
  loadOtherCounts()
  watch(
    listKey,
    () => {
      if (route.name !== 'my-activity') return // 다른 화면으로 떠나는 중
      retrying.value = false
      load()
    },
    { immediate: true },
  )
}

const view = computed(() => {
  if (failed.value || retrying.value) return 'error'
  if (loading.value) return 'loading'
  if (items.value.length > 0) return 'rows'
  return totalCount.value > 0 ? 'past-end' : 'empty'
})

const tabs = computed(() =>
  TAB_KEYS.map((key) => ({ key, label: TABS[key].label, count: counts.value[key] })),
)

function onRetry() {
  retrying.value = true
  load()
}

// 탭을 바꾸면 tab만 주소에 넣고 쪽은 뺀다 (글 탭은 기본이라 tab도 뺀다)
function goTab(next) {
  router.push({ name: 'my-activity', query: next === 'posts' ? {} : { tab: next } })
}

// 다른 query는 그대로 두고 page만 바꾼다. 1쪽은 주소에서 뺀다. 새 쪽은 목록 위부터 보인다
async function goPage(next) {
  const query = { ...route.query }
  delete query.page
  if (next !== 1) query.page = String(next)
  await router.push({ name: 'my-activity', query })
  window.scrollTo({ top: 0 })
}
</script>

<template>
  <div class="my-activity">
    <CommunityTitle title="내 활동" />

    <UiNotReady v-if="!USE_MOCK" />
    <template v-else>
      <UiMockNote />
      <UiTabs :model-value="tab" :tabs="tabs" label="내 활동 구분" @update:model-value="goTab" />

      <div role="tabpanel" :aria-label="text.label" class="my-activity__panel">
        <template v-if="view === 'loading'">
          <div role="status">
            <span class="d-sr-only">{{ text.loading }}</span>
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

        <RetryNotice
          v-else-if="view === 'error'"
          :message="text.failed"
          :retrying="retrying"
          @retry="onRetry"
        />

        <ul
          v-else-if="view === 'rows'"
          class="my-activity__rows"
          :class="{ 'ui-list': tab === 'reviews' }"
        >
          <template v-if="tab === 'posts'">
            <PostListRow v-for="item in items" :key="item.postId" :item="item" :now="now" />
          </template>
          <template v-else-if="tab === 'comments'">
            <li v-for="item in items" :key="item.commentId" class="my-activity__comment">
              <router-link :to="`/posts/${item.postId}`" class="my-activity__comment-link">
                <span class="my-activity__comment-summary text-truncate d-block">{{
                  item.summaryLine
                }}</span>
                <span class="my-activity__comment-meta d-flex ga-1 mt-1">
                  <span class="text-truncate">글: {{ item.postTitle }}</span>
                  <span class="text-no-wrap">
                    ·
                    <time :datetime="item.createdAt" :title="formatExactTime(item.createdAt)">
                      {{ formatRelativeTime(item.createdAt, now) }}
                    </time>
                  </span>
                </span>
              </router-link>
            </li>
          </template>
          <template v-else>
            <ReviewListRow v-for="item in items" :key="item.reviewId" :item="item" />
          </template>
        </ul>

        <div v-else-if="view === 'past-end'" class="text-center py-8">
          <p class="text-body-1 mb-4">{{ text.pastEnd }}</p>
          <v-btn color="grey-darken-4" @click="goPage(1)">첫 쪽으로</v-btn>
        </div>

        <div v-else class="text-center py-8">
          <p class="text-body-1 mb-4">{{ text.empty }}</p>
          <v-btn v-if="tab === 'posts'" color="grey-darken-4" to="/posts/new">첫 글 쓰기</v-btn>
        </div>
      </div>

      <div v-if="view === 'rows'" class="d-flex justify-center">
        <ListPagination
          :page="page"
          :size="LIST_PAGE_SIZE"
          :total-count="totalCount"
          @update:page="goPage"
        />
      </div>
    </template>
  </div>
</template>

<style scoped>
.my-activity__rows {
  list-style: none;
  padding: 0;
  margin: 0;
  border-top: 0; /* 위 선은 탭 줄 아래 선이 맡는다 */
}

/* 댓글 줄: 게시판 줄과 같은 안쪽 여백 · 제목 크기 · 글 줄 크기, 분류 칸만 없다 */
.my-activity__comment {
  border-bottom: 1px solid var(--line);
}

.my-activity__comment-link {
  display: block;
  min-width: 0;
  padding: 18px 8px;
  color: inherit;
  text-decoration: none;
}

.my-activity__comment-summary {
  font-size: var(--fs-card-title);
  font-weight: 700;
  color: var(--ink);
}

.my-activity__comment-meta {
  min-width: 0;
  font-size: var(--fs-meta);
  color: var(--mute);
}
</style>
