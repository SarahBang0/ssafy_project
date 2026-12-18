<script setup>
// 게시판 목록 화면 (FR-BOARD-02.4·02.5·02.6). 주소(route.query의 page·category·keyword)가 유일한 출처다.
// 조건이 바뀌면 getPosts로 다시 부르고, 쪽 이동은 router.push로 주소의 page만 바꾼다 (1쪽은 주소에서 뺀다).
// 검색은 검색어를 주소에 넣고 1쪽으로 간다 (분류는 남고, 지금과 같은 조건이면 이동하지 않는다).
// 틀린 분류·100자 넘는 검색어는 주소를 고치지 않고 요청에서만 뺀다.
// 화면 상태(view): loading · error · rows · empty(글 없음) · no-match(조건에 맞는 글 없음) · past-end(쪽 넘침).
// 오류면 건수·쪽 줄 없이 「다시 시도」만 두고, 쪽 넘침은 저절로 옮기지 않고 「첫 쪽으로」를 누르게 한다.
import { computed, ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'

import { getPosts } from '@/api/posts'
import { LIST_PAGE_SIZE } from '@/utils/listPageSize'
import CommunityTitle from '@/components/community/CommunityTitle.vue'
import ListPagination from '@/components/ListPagination.vue'
import RetryNotice from '@/components/RetryNotice.vue'
import SearchBox from '@/components/SearchBox.vue'
import UiButton from '@/components/ui/UiButton.vue'
import UiChip from '@/components/ui/UiChip.vue'
import UiSelect from '@/components/ui/UiSelect.vue'
import { formatExactTime, formatRelativeTime } from '@/utils/dateText'
import { parsePostsQuery, toPostsQuery } from '@/utils/postsQuery'
import {
  postAuthorName as authorName,
  postCategoryLabel as categoryLabel,
} from '@/utils/postRowText'
import { Link } from '@lucide/vue'

const SKELETON_COUNT = 5
// 서버가 최신순만 주므로 선택지는 하나다 (BOARD-02 정한 것 4번, FR-BID-01.39 5번). 고르기 칸이지만 요청은 없다
const SORT_OPTIONS = [{ value: 'latest', label: '최신순' }]

// FR-BOARD-03.7 목록 한 줄의 공고 칩. bid: { bidNoticeNo, title, status } (03.2 bid와 같은 키), 공고가 없으면 null.
// 객체이고 title이 빈 글자가 아닌 문자열일 때만 칩을 그린다. 취소(CANCELED)면 툴팁 · 읽기 글자에 「취소됨」.
// 서버 FR-BOARD-03.8(#1225, PR #1232)이 develop에 들어와 실제 응답으로 bid(연결 · null) · 관련 글 목록의 같은 bid를 확인했다 (2026-12-10).
function bidChipOf(item) {
  const bid = item?.bid
  if (!bid || typeof bid !== 'object' || typeof bid.title !== 'string') return null
  const title = bid.title.trim()
  if (!title) return null
  const canceled = bid.status === 'CANCELED'
  return {
    tooltip: canceled ? `${title} · 취소됨` : title,
    label: canceled ? `공고 연결: ${title}, 취소됨` : `공고 연결: ${title}`,
  }
}

const route = useRoute()
const router = useRouter()

const loading = ref(true)
const items = ref([])
const page = ref(1)
const size = ref(LIST_PAGE_SIZE)
const totalCount = ref(0)
const failed = ref(false)
const now = ref(new Date()) // 상대 날짜 기준. 응답을 받을 때 한 번 잡는다
// FR-MYPAGE-01.16 6번 (디자이너 3차 정리): 서버(GET /api/posts)는 keyword를 제목+본문에서만 찾고 최신순으로만 주므로
// 고를 것이 없는 「검색 범위」 · 「정렬」 고르기 상자(FR-BOARD-02.8)를 빼고, 건수 줄 오른쪽에 「최신순」 작은 글자만 둔다.
const keyword = ref('') // 검색창 글자. 주소의 검색어에서 채우고, 주소가 바뀌면 다시 맞춘다
const retrying = ref(false) // 「다시 시도」를 누른 뒤 응답이 올 때까지 true. 이 동안 오류 안내를 두고 버튼을 막는다

let latestRequest = 0 // 요청마다 올리는 번호. 마지막 번호의 응답만 반영한다

const condition = computed(() => parsePostsQuery(route.query))
const conditionKey = computed(() => JSON.stringify(condition.value))
// FR-BOARD-01.15 2번: 지금 고른 분류가 있으면 글쓰기 화면의 LNB 지금 항목이 그 분류가 되도록 ?category=를 넘긴다
const writeTo = computed(() =>
  condition.value.category
    ? { path: '/posts/new', query: { category: condition.value.category } }
    : '/posts/new',
)
const hasCondition = computed(() => !!(condition.value.category || condition.value.keyword))

function load(target) {
  const requestId = ++latestRequest
  loading.value = true
  failed.value = false

  // 없는 값은 키 자체를 보내지 않는다
  const params = Object.fromEntries(
    Object.entries(target).filter(([, value]) => value !== undefined),
  )
  params.size = LIST_PAGE_SIZE // 한 쪽 8개 (FR-BID-02.25)
  getPosts(params).then(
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
  conditionKey,
  () => {
    if (route.name !== 'posts' || route.query.tab === 'reviews') return // 다른 화면으로 떠나는 중
    retrying.value = false
    load(condition.value)
  },
  { immediate: true },
)

// 주소 조건이 바뀔 때마다(분류·쪽·뒤로 가기 포함) 검색창을 주소의 검색어로 맞춘다.
// 치다 만 글자는 남기지 않는다 (#702 리뷰).
watch(
  conditionKey,
  () => {
    if (route.name !== 'posts' || route.query.tab === 'reviews') return // 다른 화면으로 떠나는 중
    keyword.value = condition.value.keyword ?? ''
  },
  { immediate: true },
)

watch(loading, (value) => {
  if (!value) retrying.value = false
})

const view = computed(() => {
  if (failed.value || retrying.value) return 'error'
  if (loading.value) return 'loading'
  if (items.value.length > 0) return 'rows'
  if (totalCount.value > 0) return 'past-end'
  return hasCondition.value ? 'no-match' : 'empty'
})
const ready = computed(() => view.value !== 'loading' && view.value !== 'error')

function onRetry() {
  retrying.value = true
  load(condition.value)
}

// 조건(분류·검색어·쪽)을 모두 지우고 1쪽으로 간다. 조건이 있을 때만 보이는 버튼이라 지금 주소와 같을 일은 없다.
function resetSearch() {
  router.push({ name: 'posts', query: {} })
}

// 검색어(검색창이 앞뒤 공백을 지워 준다)를 넣고 1쪽으로 간다. 분류는 남기고, 비면 검색어를 뺀다.
// 정리한 주소가 지금과 같으면 이동하지 않는다.
function onSearch(text) {
  const query = toPostsQuery({ category: condition.value.category, keyword: text || undefined })
  if (JSON.stringify(query) === JSON.stringify(toPostsQuery(condition.value))) return
  router.push({ name: 'posts', query })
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

    <!-- 디자인 시안 v2 D1 (FR-BOARD-02.7): 검색은 흰 상자 안 한 줄, 그 아래 건수 줄.
         FR-BOARD-02.9 M2: 상자 ~ 건수 줄 간격은 공고 검색(BidSearchView의 SearchResultBar mt-8 = 32px)과 같게 mb-8 -->
    <div class="post-list-view__search-card ui-card ui-card--lg mb-8">
      <SearchBox
        class="post-list-view__search"
        v-model="keyword"
        placeholder="제목·내용 검색"
        aria-label="게시판 검색"
        @search="onSearch"
      />
    </div>
    <!-- FR-BOARD-02.9 M6: 「글쓰기」는 건수 줄 오른쪽 정렬 칸 옆 검정 버튼 하나다 (불러오는 중 · 오류에도 보이게 줄은 늘 그린다).
         비로그인은 /posts/new 가드가 로그인으로 보낸다 -->
    <div class="post-list-view__count-row mb-3">
      <p v-if="ready" class="post-list-view__count text-no-wrap">
        {{ hasCondition ? '검색 결과' : '전체' }}
        <span class="font-weight-bold">{{ totalCount.toLocaleString('ko-KR') }}</span>
        건
      </p>
      <div class="post-list-view__tools">
        <UiSelect
          v-if="ready"
          data-testid="post-sort"
          model-value="latest"
          :options="SORT_OPTIONS"
        />
        <UiButton
          variant="primary"
          :to="writeTo"
          class="post-list-view__write"
          data-testid="post-write"
          >글쓰기</UiButton
        >
      </div>
    </div>

    <div class="post-list-view__list">
      <template v-if="view === 'loading'">
        <div role="status">
          <span class="d-sr-only">글 목록을 불러오는 중입니다</span>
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
        message="글 목록을 불러오지 못했습니다"
        :retrying="retrying"
        @retry="onRetry"
      />

      <ul v-else-if="view === 'rows'" class="post-list-view__rows">
        <li v-for="item in items" :key="item.postId" class="post-list-view__row">
          <router-link :to="`/posts/${item.postId}`" class="post-list-view__link">
            <!-- FR-BOARD-02.9 M4: 분류 배지는 공고 목록의 분류 · 협상 칩과 같은 UiChip(soft) 크기, 줄 안 세로 가운데.
                 600 이상은 왼쪽 칸 가운데, 360은 제목 위 제목과 같은 시작선 -->
            <span class="post-list-view__category d-flex justify-start justify-sm-center">
              <UiChip v-if="categoryLabel(item.category)" tone="soft" class="post-list-view__badge">
                {{ categoryLabel(item.category) }}
              </UiChip>
            </span>
            <span class="post-list-view__body">
              <span class="d-flex align-center ga-2">
                <span class="post-list-view__title text-truncate">
                  {{ item.title }}
                </span>
                <!-- FR-BOARD-03.7 공고 칩: 줄 링크 안의 글자라 따로 가지 않는다. 마우스를 올리면 공고 제목 -->
                <span
                  v-if="bidChipOf(item)"
                  class="post-list-view__bid flex-0-0"
                  data-testid="post-bid-chip"
                >
                  <v-icon :icon="Link" size="16" aria-hidden="true" />
                  <span aria-hidden="true">공고</span>
                  <span class="d-sr-only">{{ bidChipOf(item).label }}</span>
                  <v-tooltip activator="parent" location="top" :text="bidChipOf(item).tooltip" />
                </span>
                <!-- FR-BOARD-04.14 댓글 수: 0이면 숨기고, 제목이 길면 제목이 줄고 수는 남는다 -->
                <span
                  v-if="item.commentCount > 0"
                  class="post-list-view__comment-count flex-0-0"
                  data-testid="post-comment-count"
                >
                  <span class="d-sr-only">댓글 </span>[{{ item.commentCount }}]
                </span>
              </span>
              <span class="post-list-view__meta d-block mt-1">
                <span class="post-list-view__author">{{ authorName(item.author) }}</span>
                <span>
                  ·
                  <time :datetime="item.createdAt" :title="formatExactTime(item.createdAt)">
                    {{ formatRelativeTime(item.createdAt, now) }}
                  </time>
                </span>
              </span>
            </span>
          </router-link>
        </li>
      </ul>

      <div v-else-if="view === 'past-end'" class="text-center py-8">
        <p class="text-body-1 mb-4">이 쪽에는 글이 없습니다</p>
        <v-btn color="grey-darken-4" @click="goPage(1)">첫 쪽으로</v-btn>
      </div>

      <div v-else-if="view === 'no-match'" class="text-center py-8">
        <p class="text-body-1 mb-4">조건에 맞는 글이 없습니다</p>
        <v-btn color="grey-darken-4" @click="resetSearch">검색 초기화</v-btn>
      </div>

      <div v-else class="text-center py-8">
        <p class="text-body-1 mb-4">아직 글이 없습니다</p>
        <v-btn color="grey-darken-4" :to="writeTo">첫 글 쓰기</v-btn>
      </div>
    </div>

    <div v-if="view === 'rows'" class="d-flex justify-center">
      <ListPagination :page="page" :size="size" :total-count="totalCount" @update:page="goPage" />
    </div>
  </div>
</template>

<style scoped>
.post-list-view__search-card {
  display: flex;
  align-items: center;
  gap: 10px;
  padding: 15px;
}

.post-list-view__search {
  flex: 1 1 0;
  min-width: 0;
}

.post-list-view__count-row {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
}

.post-list-view__tools {
  display: flex;
  align-items: center;
  gap: 8px;
  margin-left: auto;
}

/* 「글쓰기」 버튼 높이는 옆 정렬 칸과 같다 */
.post-list-view__write {
  height: var(--field-h) !important;
}

.post-list-view__count {
  font-size: var(--fs-small);
  color: var(--sub);
}

.post-list-view__count .font-weight-bold {
  color: var(--ink);
}

.post-list-view__list {
  border-top: 1px solid var(--line);
}

.post-list-view__rows {
  list-style: none;
  padding: 0;
  margin: 0;
}

.post-list-view__row {
  border-bottom: 1px solid var(--line);
}

/* 왼쪽 분류 칸(시안 108) + 제목 · 글쓴이 줄 */
.post-list-view__link {
  display: grid;
  grid-template-columns: 108px minmax(0, 1fr);
  align-items: center;
  min-width: 0;
  padding: 18px 8px;
  color: inherit;
  text-decoration: none;
}

.post-list-view__body {
  min-width: 0;
}

.post-list-view__title {
  min-width: 0;
  font-size: var(--fs-card-title);
  font-weight: 700;
  color: var(--ink);
}

/* FR-BOARD-03.7 공고 칩: 모서리 4 · 옅은 청록 바탕 (03.5 「연결된 공고」 칩을 줄인 모양) */
.post-list-view__bid {
  display: inline-flex;
  align-items: center;
  gap: 2px;
  padding: 1px 6px;
  border-radius: var(--radius-sm);
  background: var(--accent-soft);
  color: var(--accent-strong);
  font-size: var(--fs-small);
  font-weight: 600;
  white-space: nowrap;
}

.post-list-view__comment-count {
  font-size: var(--fs-small);
  color: var(--mute);
}

.post-list-view__meta {
  font-size: var(--fs-meta);
  color: var(--mute);
}

.post-list-view__author {
  font-weight: 700;
  color: var(--ink);
}

/* 360: 분류 칸은 제목 위로 */
@media (max-width: 599.98px) {
  .post-list-view__link {
    grid-template-columns: minmax(0, 1fr);
    gap: 6px;
  }
}
</style>
