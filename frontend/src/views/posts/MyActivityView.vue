<script setup>
// FR-MYPAGE-02.4 「내 활동」 `/posts/mine`: 내가 쓴 글 · 댓글 · 리뷰를 탭 셋으로 모아 본다 (로그인 필요, 커뮤니티 틀 안).
// 근거: docs/requirements/MYPAGE.md 「FR-MYPAGE-02.4 정한 것」 1~6번. 글 · 댓글 탭은 조회만 하고 수정·삭제 단추를 두지 않는다.
// FR-MYPAGE-02.6: 리뷰 탭은 기관 리뷰 탭과 똑같이 여기서 고치고 지운다 (composables/useReviewManage.js).
// 주소(?tab=comments|reviews, ?page=)가 유일한 출처다. 글 탭은 기본이라 주소에서 뺀다. 탭을 바꾸면 1쪽이다.
// 개수는 처음 열 때 세 목록 1쪽을 불러 totalCount로 채운다 (못 받은 탭은 숫자를 비운다).
// FR-MYPAGE-02.5: 세 목록은 서버 02.1~02.3(GET /api/members/me/posts · comments · reviews)을 실제로 부른다 (가짜 응답 없음).
// 화면 상태(view): loading · error · rows · empty(쓴 것 없음) · past-end(쪽 넘침, 저절로 옮기지 않고 「첫 쪽으로」).
import { computed, ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'

import { getMyComments, getMyPosts, getMyReviews } from '@/api/myActivity'
import CommunityTitle from '@/components/community/CommunityTitle.vue'
import ConfirmDialog from '@/components/ConfirmDialog.vue'
import ListPagination from '@/components/ListPagination.vue'
import PostListRow from '@/components/posts/PostListRow.vue'
import RetryNotice from '@/components/RetryNotice.vue'
import ReviewDialog from '@/components/review/ReviewDialog.vue'
import ReviewListRow from '@/components/review/ReviewListRow.vue'
import UiTabs from '@/components/ui/UiTabs.vue'
import { EDIT_FAILED, useReviewManage } from '@/composables/useReviewManage'
import { formatExactTime, formatRelativeTime } from '@/utils/dateText'
import { LIST_PAGE_SIZE } from '@/utils/listPageSize'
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

// 탭 숫자는 목록과 따로, 이미 반영한 것보다 나중에 보낸 요청이면 반영한다 (지운 뒤 목록을 받는 중에 탭을 옮겨도 숫자는 맞춘다)
let countRequest = 0
const appliedCount = { posts: 0, comments: 0, reviews: 0 }
function startCount(key) {
  const countId = ++countRequest
  return (value) => {
    if (countId < appliedCount[key]) return
    appliedCount[key] = countId
    counts.value[key] = value
  }
}

const root = ref(null)
// 리뷰 수정 · 삭제 (FR-MYPAGE-02.6). 처음 load가 바로 돌며 cancelEdit을 부르므로 load를 돌리는 watch보다 먼저 둔다
const {
  loadingId,
  editFailedId,
  editTarget,
  editOpen,
  askEdit,
  cancelEdit,
  confirmMounted,
  confirmOpen,
  deleting,
  deleteError,
  askDelete,
  confirmDelete,
  previousPage,
  forgetDeleted,
  restoreFocus,
} = useReviewManage({
  root,
  titleSelector: '.community-title',
  getItems: () => items.value,
  reload: () => reload({ deleted: true }),
})

// afterChange: 저장 · 삭제 뒤. 보이는 줄을 두고 받고, 빈 쪽이 됐으면 마지막 쪽 주소로 간다. deleted: 그중 삭제 뒤
function load({ afterChange = false, deleted = false } = {}) {
  const requestId = ++latestRequest
  const current = tab.value
  const currentPage = page.value
  const setCount = startCount(current)
  cancelEdit()
  if (!afterChange || items.value.length === 0) loading.value = true
  failed.value = false
  TABS[current].fetch({ page: currentPage, size: LIST_PAGE_SIZE }).then(
    (body) => {
      setCount(body.totalCount)
      if (requestId !== latestRequest) return
      const lastPage = afterChange ? previousPage(body, currentPage, LIST_PAGE_SIZE) : null
      if (lastPage !== null) {
        // 그 사이 화면을 떠난 사람을 끌고 오지 않는다
        if (route.name === 'my-activity') router.replace(pageLocation(lastPage))
        return
      }
      items.value = body.items
      totalCount.value = body.totalCount
      now.value = new Date()
      loading.value = false
      retrying.value = false
      restoreFocus()
    },
    () => {
      if (deleted) setCount(undefined) // 지우기 전 숫자를 남기지 않는다
      if (requestId !== latestRequest) return
      items.value = []
      failed.value = true
      loading.value = false
      retrying.value = false
      restoreFocus()
    },
  )
}

// 저장 · 삭제가 끝난 뒤. 그 사이 화면을 떠났으면 아무것도 하지 않고, 다른 탭이면 지운 때만 리뷰 탭 숫자를 갱신한다
function reload({ deleted = false } = {}) {
  if (route.name !== 'my-activity') return
  if (tab.value === 'reviews') {
    load({ afterChange: true, deleted })
    return
  }
  forgetDeleted()
  if (deleted) loadCount('reviews')
}

// 한 탭의 1쪽을 불러 개수만 채운다. 실패하면 그 탭 숫자는 비워 둔다
function loadCount(key) {
  const setCount = startCount(key)
  TABS[key].fetch({ page: 1, size: LIST_PAGE_SIZE }).then(
    (body) => setCount(body.totalCount),
    () => setCount(undefined),
  )
}

// 처음 열 때 지금 탭이 아닌 두 목록의 개수를 채운다 (지금 탭은 load가 채운다)
function loadOtherCounts() {
  for (const key of TAB_KEYS.filter((name) => name !== tab.value)) loadCount(key)
}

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
  forgetDeleted()
  router.push({ name: 'my-activity', query: next === 'posts' ? {} : { tab: next } })
}

// 다른 query는 그대로 두고 page만 바꾼다. 1쪽은 주소에서 뺀다
function pageLocation(next) {
  const query = { ...route.query }
  delete query.page
  if (next !== 1) query.page = String(next)
  return { name: 'my-activity', query }
}

// 새 쪽은 목록 위부터 보인다
async function goPage(next) {
  forgetDeleted()
  await router.push(pageLocation(next))
  window.scrollTo({ top: 0 })
}
</script>

<template>
  <div ref="root" class="my-activity">
    <CommunityTitle title="내 활동" tab-named />

    <UiTabs
      class="my-activity__tabs"
      :model-value="tab"
      :tabs="tabs"
      label="내 활동 구분"
      @update:model-value="goTab"
    />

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
          <ReviewListRow
            v-for="item in items"
            :key="item.reviewId"
            :item="item"
            manageable
            :busy="loadingId === item.reviewId"
            :error="editFailedId === item.reviewId ? EDIT_FAILED : ''"
            @edit="askEdit"
            @delete="askDelete"
          />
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

    <ReviewDialog
      v-if="editTarget"
      v-model="editOpen"
      :agency-code="editTarget.agencyCode"
      :agency-name="editTarget.agencyName"
      :review="editTarget.review"
      @saved="reload()"
    />
    <ConfirmDialog
      v-if="confirmMounted"
      v-model="confirmOpen"
      title="리뷰 삭제"
      message="리뷰를 지우시겠습니까? 지우면 되돌릴 수 없습니다."
      confirm-text="삭제"
      :busy="deleting"
      :error="deleteError"
      @confirm="confirmDelete"
    />
  </div>
</template>

<style scoped>
.my-activity__rows {
  list-style: none;
  padding: 0;
  margin: 0;
  border-top: 0; /* 위 선은 탭 줄 아래 선(md 미만은 목록 칸의 위 선)이 맡는다 */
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

/* FR-MYPAGE-01.32 2-7 · 2-8: md 미만은 위쪽 탭과 밑줄이 겹쳐 보이지 않게 게시판 분류 칩(PostCategoryChips)과 같은 모양이다.
   모양만 바꾸고 탭 구조는 UiTabs 그대로다. 탭 줄 아래 선이 없어지므로 목록 위 선은 게시판처럼 목록 칸이 그린다 */
@media (max-width: 959.98px) {
  .my-activity__tabs.ui-tabs {
    margin-bottom: 16px;
    border-bottom: 0;
  }

  /* 가로 넘김 목록이 초점 테두리를 자르지 않게 한다 (PostCategoryChips와 같다) */
  .my-activity__tabs :deep(.ui-tabs__list) {
    gap: 8px;
    margin: -4px;
    padding: 4px;
  }

  .my-activity__tabs :deep(.ui-tabs__tab) {
    flex: 0 0 auto;
    padding: 4px 12px;
    border: 1px solid var(--border);
    border-radius: var(--radius-sm);
    color: var(--sub);
    font-size: 0.875rem;
    font-weight: 400;
    line-height: 1.425;
    letter-spacing: 0.0178571429em;
  }

  /* FR-NOTI-02.12: 칩 모양에는 UiTabs의 밑줄 선을 두지 않는다 */
  .my-activity__tabs :deep(.ui-tabs__tab)::after {
    display: none;
  }

  .my-activity__tabs :deep(.ui-tabs__tab--active) {
    background: var(--ink);
    border-color: var(--ink);
    color: var(--white);
    font-weight: 700;
  }

  .my-activity__panel {
    border-top: 1px solid var(--line);
  }
}
</style>
