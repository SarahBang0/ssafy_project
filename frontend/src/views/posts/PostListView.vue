<script setup>
// 게시판 목록 화면 (FR-BOARD-02.4·02.5·02.6). 주소(route.query의 page·category·keyword·sort)가 유일한 출처다.
// 조건이 바뀌면 getPosts로 다시 부르고, 쪽 이동은 router.push로 주소의 page만 바꾼다 (1쪽은 주소에서 뺀다).
// 검색은 검색어를 주소에 넣고 1쪽으로 간다 (분류·정렬은 남고, 지금과 같은 조건이면 이동하지 않는다).
// 틀린 분류·100자 넘는 검색어는 주소를 고치지 않고 요청에서만 뺀다.
// 화면 상태(view): loading · error · rows · empty(글 없음) · no-match(조건에 맞는 글 없음) · past-end(쪽 넘침).
// 오류면 건수·쪽 줄 없이 「다시 시도」만 두고, 쪽 넘침은 저절로 옮기지 않고 「첫 쪽으로」를 누르게 한다.
import { computed, inject, ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { useDisplay } from 'vuetify'

import { getPosts } from '@/api/posts'
import { LIST_PAGE_SIZE } from '@/utils/listPageSize'
import CommunityTitle from '@/components/community/CommunityTitle.vue'
import PostCategoryChips from '@/components/community/PostCategoryChips.vue'
import ListPagination from '@/components/ListPagination.vue'
import PostListRow from '@/components/posts/PostListRow.vue'
import RetryNotice from '@/components/RetryNotice.vue'
import SearchBox from '@/components/SearchBox.vue'
import UiButton from '@/components/ui/UiButton.vue'
import UiSelect from '@/components/ui/UiSelect.vue'
import { CATEGORY_CHIPS_KEY } from '@/utils/communityLayout'
import { parsePostsQuery, toPostsQuery } from '@/utils/postsQuery'

const SKELETON_COUNT = 5
const KEYWORD_MAX = 15 // 360에서 건수와 한 줄에 드는 글자 수
// FR-BOARD-02.11: 최신순은 기본이라 주소와 요청에 넣지 않는다
const SORT_OPTIONS = [
  { value: 'latest', label: '최신순' },
  { value: 'oldest', label: '오래된순' },
]

const route = useRoute()
const router = useRouter()
// FR-MYPAGE-01.32 [2]: md 미만이면 틀이 준 분류 칩을 건수 줄 위에 그린다 (960 이상은 LNB에 분류가 있다)
const { mdAndUp } = useDisplay()
const chips = inject(CATEGORY_CHIPS_KEY, null)

const loading = ref(true)
const items = ref([])
const page = ref(1)
const size = ref(LIST_PAGE_SIZE)
const totalCount = ref(0)
const failed = ref(false)
const now = ref(new Date()) // 상대 날짜 기준. 응답을 받을 때 한 번 잡는다
// FR-MYPAGE-01.16 6번 (디자이너 3차 정리): 서버(GET /api/posts)는 keyword를 제목+본문에서만 찾으므로 「검색 범위」 고르기 상자(FR-BOARD-02.8)는 두지 않는다.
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
// 건수 줄의 검색어 (FR-BOARD-02.10 6번). CSS 말줄임은 「…」과 닫는 따옴표 사이가 벌어져 글자 수로 줄인다.
const shortKeyword = computed(() => {
  const chars = [...(condition.value.keyword ?? '')]
  if (chars.length <= KEYWORD_MAX) return chars.join('')
  return `${chars.slice(0, KEYWORD_MAX).join('').trimEnd()}…`
})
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

// 조건(분류·검색어·정렬·쪽)을 모두 지우고 1쪽으로 간다. 조건이 있을 때만 보이는 버튼이라 지금 주소와 같을 일은 없다.
function resetSearch() {
  router.push({ name: 'posts', query: {} })
}

// 정렬을 바꾸면 1쪽으로 간다. 분류·검색어는 남는다 (FR-BOARD-02.11).
function changeSort(value) {
  const { category, keyword } = condition.value
  const sort = value === 'oldest' ? value : undefined
  router.push({ name: 'posts', query: toPostsQuery({ category, keyword, sort }) })
}

// 검색어(검색창이 앞뒤 공백을 지워 준다)를 넣고 1쪽으로 간다. 분류·정렬은 남기고, 비면 검색어를 뺀다.
// 정리한 주소가 지금과 같으면 이동하지 않는다.
// 검색 칸이 목록 아래에 있어, 검색하면 건수 줄이 보이게 위로 올린다 (FR-BOARD-02.10 6번).
async function onSearch(text) {
  const { category, sort } = condition.value
  const query = toPostsQuery({ category, keyword: text || undefined, sort })
  if (JSON.stringify(query) !== JSON.stringify(toPostsQuery(condition.value))) {
    await router.push({ name: 'posts', query })
  }
  window.scrollTo({ top: 0 })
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
    <CommunityTitle title="게시판" tab-named />
    <PostCategoryChips v-if="!mdAndUp && chips" :chips="chips" />
    <!-- FR-BOARD-02.9 M6: 「글쓰기」는 건수 줄 오른쪽 정렬 칸 옆 검정 버튼 하나다 (불러오는 중 · 오류에도 보이게 줄은 늘 그린다).
         비로그인은 /posts/new 가드가 로그인으로 보낸다 -->
    <div
      class="post-list-view__count-row mb-3"
      :class="{ 'post-list-view__count-row--keyword': ready && condition.keyword }"
    >
      <!-- FR-BOARD-02.10 6번: 검색 칸이 아래에 있어 무엇을 찾았는지 여기에 쓴다. 긴 검색어만 줄고 건수는 남는다 -->
      <p
        v-if="ready && condition.keyword"
        class="post-list-view__count post-list-view__count--keyword text-no-wrap"
      >
        <span class="post-list-view__keyword text-truncate" :title="condition.keyword"
          >'{{ shortKeyword }}'</span
        ><span class="flex-0-0 ml-1">
          검색 결과
          <span class="font-weight-bold">{{ totalCount.toLocaleString('ko-KR') }}</span>
          건
        </span>
      </p>
      <p v-else-if="ready" class="post-list-view__count text-no-wrap">
        {{ hasCondition ? '검색 결과' : '전체' }}
        <span class="font-weight-bold">{{ totalCount.toLocaleString('ko-KR') }}</span>
        건
      </p>
      <div class="post-list-view__tools">
        <!-- 불러오는 중에도 둔다: 정렬을 고른 뒤 칸이 사라지면 키보드 초점을 잃는다 (FR-BOARD-02.11) -->
        <UiSelect
          v-if="view !== 'error'"
          variant="outlined"
          data-testid="post-sort"
          :model-value="condition.sort ?? 'latest'"
          :options="SORT_OPTIONS"
          @update:model-value="changeSort"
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
        <PostListRow v-for="item in items" :key="item.postId" :item="item" :now="now" />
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

    <div v-if="view === 'rows'" class="post-list-view__pages d-flex justify-center">
      <ListPagination :page="page" :size="size" :total-count="totalCount" @update:page="goPage" />
    </div>

    <!-- FR-BOARD-02.10 6번: 검색 칸은 쪽 번호 다음 줄 오른쪽 끝(600 미만은 한 줄 전체). 쪽 번호가 없거나 0건 · 오류여도 늘 있다.
         페이지 바탕 위라 ui-field-on-page -->
    <div class="post-list-view__search-slot ui-field-on-page">
      <SearchBox
        class="post-list-view__search"
        v-model="keyword"
        placeholder="제목·내용 검색"
        aria-label="게시판 검색"
        @search="onSearch"
      />
    </div>
  </div>
</template>

<style scoped>
/* 높이는 건수 줄의 정렬 칸과 같다 (SearchBox는 --ctl-h를 쓴다) */
.post-list-view__search-slot {
  --ctl-h: var(--field-h);
  width: 320px;
  margin: 24px 0 0 auto;
}

/* 쪽 번호 아래 간격은 검색 칸의 24px 하나로 둔다 (쪽 번호가 없어도 같다) */
.post-list-view__pages :deep(.list-pagination) {
  margin-bottom: 0 !important;
}

@media (max-width: 599.98px) {
  .post-list-view__search-slot {
    width: 100%;
  }

  /* 정렬 · 글쓰기 옆에 검색어까지 들어갈 자리가 없어, 검색어가 있을 때만 건수를 윗줄에 둔다 */
  .post-list-view__count-row--keyword {
    flex-wrap: wrap;
  }

  .post-list-view__count--keyword {
    flex: 1 0 100%;
  }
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

.post-list-view__count--keyword {
  display: flex;
  min-width: 0;
}

.post-list-view__keyword {
  min-width: 0;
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
</style>
