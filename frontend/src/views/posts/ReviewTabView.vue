<script setup>
// FR-REVIEW-06 커뮤니티 「기관 리뷰」 탭 `/posts?tab=reviews` (와이어프레임 D4). 로그인 없이 본다.
// 주소의 q·sort·page가 유일한 출처다. 리뷰는 기관 상세에서만 쓴다.
// FR-REVIEW-06.6: 내 리뷰는 여기서도 고치고 지운다. 목록에는 60자로 자른 summaryLine만 오므로
// 수정 창은 기관별 목록(GET /api/agencies/{agencyCode}/reviews)에서 원문을 찾아 연다. 창은 줄이 아니라 여기에 둔다.
// FR-REVIEW-06.4: 기관명 검색(q)과 「별점 낮은순」(sort=rating_asc)은 서버가 거르고 정렬한다 (서버 06.3).
// 쪽마다 size=8(FR-BID-02.25)로 한 번만 부른다. 주소의 sort 값은 06.2 그대로(rating_low)이고 요청에서만 rating_asc로 바꾼다.
// FR-REVIEW-06.5: 검색창은 공통 SearchBox(M7), 줄을 누르거나 줄 끝 단추를 누르면 세부 점수 3개가 펼쳐진다(M9, 한 줄은 components/review/ReviewListRow.vue).
import { computed, nextTick, onBeforeUnmount, ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { useDisplay } from 'vuetify'

import { deleteReview, getAgencyReviews, getReviews } from '@/api/reviews'
import ConfirmDialog from '@/components/ConfirmDialog.vue'
import ListPagination from '@/components/ListPagination.vue'
import RetryNotice from '@/components/RetryNotice.vue'
import ReviewDialog from '@/components/review/ReviewDialog.vue'
import ReviewListRow from '@/components/review/ReviewListRow.vue'
import SearchBox from '@/components/SearchBox.vue'
import UiEmpty from '@/components/ui/UiEmpty.vue'
import UiSelect from '@/components/ui/UiSelect.vue'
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
// 원문 받기 상태 (FR-REVIEW-06.6). 처음 load가 바로 돌며 비우므로 load보다 먼저 둔다
const loadingId = ref(null) // 원문을 받는 중인 reviewId
const editFailedId = ref(null)
let editSeq = 0
// 삭제 뒤 초점 (FR-REVIEW-06.6 2차 10번): 지운 줄의 자리(0부터). 다음 목록을 받으면 한 번 쓰고 비운다
const root = ref(null)
let deletedIndex = null

// 지운 줄의 「삭제」 단추에 있던 초점을 그 자리에 온 줄의 기관 이름(마지막이었으면 앞 줄)으로, 줄이 없으면 제목으로 옮긴다
async function restoreFocus() {
  if (deletedIndex === null) return
  const index = deletedIndex
  deletedIndex = null
  await nextTick()
  // 그 사이 다른 칸을 누른 사람의 초점은 뺏지 않는다
  if (!root.value || document.activeElement !== document.body) return
  const names = root.value.querySelectorAll('.review-tab__agency-name')
  const next = names[Math.min(index, names.length - 1)]
  ;(next ?? root.value.querySelector('.review-tab__title')).focus()
}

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
    const lastPage = Math.ceil(body.totalCount / PAGE_SIZE)
    if (afterChange && body.items.length === 0 && lastPage > 0 && lastPage < page) {
      // 지운 줄의 앞 줄은 앞 쪽의 맨 끝 줄이다
      if (deletedIndex !== null) deletedIndex = PAGE_SIZE - 1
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
  if (method === 'push') deletedIndex = null // 사용자가 쪽 · 정렬 · 검색을 바꾸면 초점을 옮기지 않는다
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

// 수정 (FR-REVIEW-06.6 3 · 4번)
const EDIT_FAILED = '리뷰 원문을 불러오지 못했습니다. 잠시 후 다시 시도하십시오'
const FIND_SIZE = 100
const editTarget = ref(null) // { review, agencyCode, agencyName }
const editOpen = ref(false)

// 받는 중인 원문을 버린다 (늦게 온 응답으로 창을 열지 않는다). 이미 열린 창은 그대로 둔다
function cancelEdit() {
  editSeq++
  loadingId.value = null
  editFailedId.value = null
}
onBeforeUnmount(cancelEdit)

async function findReview(item, seq) {
  for (let page = 1; seq === editSeq; page++) {
    const body = await getAgencyReviews(item.agencyCode, {
      sort: 'latest',
      page,
      size: FIND_SIZE,
    })
    const found = body.items.find((review) => review.reviewId === item.reviewId)
    if (found) return found
    if (body.items.length === 0 || page * FIND_SIZE >= body.totalCount) break
  }
  return null
}

async function askEdit(item) {
  if (loadingId.value !== null) return
  cancelEdit()
  const seq = editSeq
  loadingId.value = item.reviewId
  let review = null
  try {
    review = await findReview(item, seq)
  } catch {
    // 아래에서 알린다
  }
  if (seq !== editSeq) return
  loadingId.value = null
  if (typeof review?.content !== 'string') {
    editFailedId.value = item.reviewId
    return
  }
  editTarget.value = { review, agencyCode: item.agencyCode, agencyName: item.agencyName }
  // 창을 먼저 붙인 뒤 열어야 닫을 때 초점이 「수정」 단추로 돌아온다
  await nextTick()
  editOpen.value = true
}

// 삭제 (FR-REVIEW-06.6 5번, 기관 상세 AgencyReviewList와 같다)
const target = ref(null)
const confirmMounted = ref(false)
const confirmOpen = ref(false)
const deleting = ref(false)
const deleteError = ref('')

async function askDelete(item) {
  cancelEdit()
  target.value = item
  deleteError.value = ''
  confirmMounted.value = true
  await nextTick()
  confirmOpen.value = true
}

async function confirmDelete() {
  if (deleting.value) return
  deleting.value = true
  deleteError.value = ''
  try {
    await deleteReview(target.value.reviewId)
  } catch (error) {
    // 이미 지워진 리뷰는 지운 것과 같다
    if (error?.code !== 'REVIEW_NOT_FOUND') {
      deleting.value = false
      deleteError.value = '리뷰를 지우지 못했습니다'
      return
    }
  }
  deleting.value = false
  confirmOpen.value = false
  const index = result.value?.items.findIndex((x) => x.reviewId === target.value.reviewId) ?? -1
  deletedIndex = index === -1 ? null : index
  load({ afterChange: true })
}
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
