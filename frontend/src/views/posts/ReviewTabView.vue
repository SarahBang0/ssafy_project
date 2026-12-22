<script setup>
// FR-REVIEW-06 커뮤니티 「기관 리뷰」 탭 `/posts?tab=reviews` (와이어프레임 D4). 로그인 없이 본다.
// 주소의 q·sort·page가 유일한 출처다. 리뷰는 기관 상세에서만 쓴다.
// FR-REVIEW-06.6: 내 리뷰는 여기서도 고치고 지운다. 목록에는 60자로 자른 summaryLine만 오므로
// 수정 창은 기관별 목록(GET /api/agencies/{agencyCode}/reviews)에서 원문을 찾아 연다. 창은 줄이 아니라 여기에 둔다.
// 수정 · 삭제 로직은 「내 활동」 리뷰 탭과 함께 쓰는 composables/useReviewManage.js에 있다 (FR-MYPAGE-02.6).
// FR-REVIEW-06.4: 기관명 검색(q)과 「별점 낮은순」(sort=rating_asc)은 서버가 거르고 정렬한다 (서버 06.3).
// 쪽마다 size=8(FR-BID-02.25)로 한 번만 부른다. 주소의 sort 값은 06.2 그대로(rating_low)이고 요청에서만 rating_asc로 바꾼다.
// FR-REVIEW-06.5: 검색창은 공통 SearchBox(M7), 줄을 누르거나 줄 끝 단추를 누르면 세부 점수 3개가 펼쳐진다(M9, 한 줄은 components/review/ReviewListRow.vue).
import { computed, ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { useDisplay } from 'vuetify'

import { getReviews } from '@/api/reviews'
import ConfirmDialog from '@/components/ConfirmDialog.vue'
import ListPagination from '@/components/ListPagination.vue'
import RetryNotice from '@/components/RetryNotice.vue'
import ReviewDialog from '@/components/review/ReviewDialog.vue'
import ReviewListRow from '@/components/review/ReviewListRow.vue'
import SearchBox from '@/components/SearchBox.vue'
import UiEmpty from '@/components/ui/UiEmpty.vue'
import UiSelect from '@/components/ui/UiSelect.vue'
import { EDIT_FAILED, useReviewManage } from '@/composables/useReviewManage'
import { LIST_PAGE_SIZE } from '@/utils/listPageSize'

const PAGE_SIZE = LIST_PAGE_SIZE // 한 쪽 8개 (FR-BID-02.25, 전에는 20)
// value는 주소 값, request는 서버에 보내는 sort 값
const SORT_OPTIONS = [
  { value: 'latest', label: '최신순', request: 'latest' },
  { value: 'rating', label: '별점 높은순', request: 'rating' },
  { value: 'rating_low', label: '별점 낮은순', request: 'rating_asc' },
]
const requestSort = (sort) => SORT_OPTIONS.find((option) => option.value === sort).request

const route = useRoute()
const router = useRouter()
const { mdAndUp } = useDisplay()

// 서버는 q가 100자(코드포인트)를 넘으면 400이다. 입력칸(SearchBox의 최대 100자와 같다)은 100자까지만 받고, 주소로 더 길게 와도 앞 100자로 찾는다.
const KEYWORD_MAX = 100
const keywordOf = (q) =>
  typeof q === 'string' ? [...q.trim()].slice(0, KEYWORD_MAX).join('').trim() : ''

const condition = computed(() => {
  const { q, sort, page } = route.query
  const number = Number(page)
  return {
    keyword: keywordOf(q),
    sort: SORT_OPTIONS.some((option) => option.value === sort) ? sort : 'latest',
    page: Number.isInteger(number) && number >= 1 ? number : 1,
  }
})

const result = ref(null) // { items, totalCount }
const failed = ref(false)
const text = ref('')
let latest = 0
const root = ref(null)
// 수정 · 삭제 (FR-REVIEW-06.6). 처음 load가 바로 돌며 cancelEdit을 부르므로 load를 돌리는 watch보다 먼저 둔다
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
  titleSelector: '.review-tab__title',
  getItems: () => result.value?.items ?? [],
  reload: () => load({ afterChange: true }),
})

// afterChange: 저장 · 삭제 뒤. 목록을 비우지 않고 받고, 빈 쪽이 됐으면 마지막 쪽 주소로 간다
async function load({ afterChange = false } = {}) {
  const seq = ++latest
  const { keyword, sort, page } = condition.value
  cancelEdit()
  failed.value = false
  if (!afterChange) result.value = null
  try {
    // 검색어가 비면(앞뒤 공백뿐 포함) q를 보내지 않는다
    const body = await getReviews({
      q: keyword || undefined,
      sort: requestSort(sort),
      page,
      size: PAGE_SIZE,
    })
    if (seq !== latest) return
    const lastPage = afterChange ? previousPage(body, page, PAGE_SIZE) : null
    if (lastPage !== null) {
      go({ page: lastPage }, 'replace')
      return
    }
    result.value = { items: body.items, totalCount: body.totalCount }
  } catch {
    if (seq !== latest) return
    failed.value = true
  }
  restoreFocus()
}

watch(
  () => route.fullPath,
  () => {
    if (route.name !== 'posts' || route.query.tab !== 'reviews') return
    text.value = condition.value.keyword
    load()
  },
  { immediate: true },
)

// 바꾸는 값만 넘긴다. 기본값(최신순·1쪽·빈 검색어)은 주소에 쓰지 않는다.
function go(change, method = 'push') {
  if (method === 'push') forgetDeleted() // 사용자가 쪽 · 정렬 · 검색을 바꾸면 초점을 옮기지 않는다
  const next = { ...condition.value, ...change }
  const query = { tab: 'reviews' }
  if (next.keyword) query.q = next.keyword
  if (next.sort !== 'latest') query.sort = next.sort
  if (next.page > 1) query.page = String(next.page)
  router[method]({ path: '/posts', query })
}

const search = (keyword) => go({ keyword, page: 1 })
const changeSort = (sort) => go({ sort, page: 1 })
const changePage = (page) => go({ page })
</script>

<template>
  <div ref="root" class="review-tab">
    <!-- FR-MYPAGE-01.32 2-5: md 미만은 위쪽 탭과 이름이 같아 눈에만 안 보인다. 초점은 그대로 받는다 -->
    <h1 class="review-tab__title mb-4" :class="{ 'd-sr-only': !mdAndUp }" tabindex="-1">
      기관 리뷰
    </h1>

    <!-- FR-REVIEW-06.5 M7: 검색은 게시판 목록(FR-BOARD-02.9)과 같은 흰 상자 안 공통 SearchBox (G2 회색 칸).
         상자 ~ 건수 줄 간격도 게시판 목록과 같게 mb-8 = 32px -->
    <div class="review-tab__search ui-card ui-card--lg mb-8" role="search">
      <SearchBox
        v-model="text"
        class="review-tab__search-box"
        placeholder="기관명으로 검색"
        aria-label="기관명 검색"
        @search="search"
      />
    </div>

    <div class="d-flex align-center justify-space-between ga-2 mb-2">
      <p v-if="result" class="review-tab__count">
        {{ condition.keyword ? '검색 결과' : '전체' }}
        <strong>{{ result.totalCount.toLocaleString('ko-KR') }}</strong> 건
      </p>
      <span v-else />
      <UiSelect
        variant="outlined"
        :model-value="condition.sort"
        :options="SORT_OPTIONS"
        @update:model-value="changeSort"
      />
    </div>

    <RetryNotice v-if="failed" message="기관 리뷰를 불러오지 못했습니다" @retry="load()" />
    <div v-else-if="!result" role="status">
      <span class="d-sr-only">기관 리뷰를 불러오는 중입니다</span>
      <v-skeleton-loader aria-hidden="true" boilerplate type="paragraph" color="transparent" />
    </div>
    <UiEmpty
      v-else-if="result.items.length === 0"
      :message="condition.keyword ? '조건에 맞는 리뷰가 없습니다' : '아직 리뷰가 없습니다'"
    />
    <template v-else>
      <ul class="ui-list">
        <ReviewListRow
          v-for="item in result.items"
          :key="item.reviewId"
          :item="item"
          manageable
          :busy="loadingId === item.reviewId"
          :error="editFailedId === item.reviewId ? EDIT_FAILED : ''"
          @edit="askEdit"
          @delete="askDelete"
        />
      </ul>
      <div class="d-flex justify-center">
        <ListPagination
          :page="condition.page"
          :size="PAGE_SIZE"
          :total-count="result.totalCount"
          @update:page="changePage"
        />
      </div>
    </template>

    <ReviewDialog
      v-if="editTarget"
      v-model="editOpen"
      :agency-code="editTarget.agencyCode"
      :agency-name="editTarget.agencyName"
      :review="editTarget.review"
      @saved="load({ afterChange: true })"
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
.review-tab__title {
  font-size: var(--fs-page-title);
  font-weight: 700;
  color: var(--ink);
}

.review-tab__search {
  display: flex;
  align-items: center;
  padding: 15px;
}

.review-tab__search-box {
  flex: 1 1 0;
  min-width: 0;
}

.review-tab__count {
  font-size: var(--fs-small);
  color: var(--sub);
}

.review-tab__count strong {
  color: var(--ink);
}
</style>
