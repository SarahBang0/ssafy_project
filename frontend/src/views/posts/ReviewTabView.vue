<script setup>
// TODO(API): GET /api/reviews에 기관명 검색(keyword)과 sort=rating_asc(별점 낮은순)가 없다.
// 둘 중 하나를 고르면 100개씩 모두 받아 화면에서 거르고 정렬한다 (최대 1,000개). API가 생기면 파라미터로 바꾼다.
//
// FR-REVIEW-06 커뮤니티 「기관 리뷰」 탭 `/posts?tab=reviews` (와이어프레임 D4). 로그인 없이 본다.
// 주소의 q·sort·page가 유일한 출처다. 리뷰는 기관 상세에서만 쓴다.
import { computed, ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'

import { getReviews } from '@/api/reviews'
import ListPagination from '@/components/ListPagination.vue'
import RetryNotice from '@/components/RetryNotice.vue'
import UiButton from '@/components/ui/UiButton.vue'
import UiEmpty from '@/components/ui/UiEmpty.vue'
import UiSortSelect from '@/components/ui/UiSortSelect.vue'
import UiStars from '@/components/ui/UiStars.vue'
import { formatExactTime } from '@/utils/dateText'
import { reviewAuthorName, reviewScore } from '@/utils/reviewText'

const PAGE_SIZE = 20
const FETCH_SIZE = 100
const MAX_FETCH_PAGES = 10
const SORT_OPTIONS = [
  { value: 'latest', label: '최신순' },
  { value: 'rating', label: '별점 높은순' },
  { value: 'rating_low', label: '별점 낮은순' },
]

const route = useRoute()
const router = useRouter()

const condition = computed(() => {
  const { q, sort, page } = route.query
  const number = Number(page)
  return {
    keyword: typeof q === 'string' ? q.trim() : '',
    sort: SORT_OPTIONS.some((option) => option.value === sort) ? sort : 'latest',
    page: Number.isInteger(number) && number >= 1 ? number : 1,
  }
})

const result = ref(null) // { items, totalCount }
const failed = ref(false)
const text = ref('')
let latest = 0

async function fetchAll(sort) {
  const items = []
  for (let page = 1; page <= MAX_FETCH_PAGES; page += 1) {
    const body = await getReviews({ sort, page, size: FETCH_SIZE })
    items.push(...body.items)
    if (items.length >= body.totalCount || body.items.length === 0) break
  }
  return items
}

async function load() {
  const seq = ++latest
  const { keyword, sort, page } = condition.value
  failed.value = false
  result.value = null
  try {
    if (!keyword && sort !== 'rating_low') {
      const body = await getReviews({ sort, page, size: PAGE_SIZE })
      if (seq === latest) result.value = { items: body.items, totalCount: body.totalCount }
      return
    }
    let items = await fetchAll(sort === 'rating_low' ? 'latest' : sort)
    if (keyword) {
      const needle = keyword.toLowerCase()
      items = items.filter((item) => item.agencyName.toLowerCase().includes(needle))
    }
    // sort는 같은 값의 순서(최신순)를 지킨다
    if (sort === 'rating_low') items = [...items].sort((a, b) => reviewScore(a) - reviewScore(b))
    if (seq !== latest) return
    const from = (page - 1) * PAGE_SIZE
    result.value = { items: items.slice(from, from + PAGE_SIZE), totalCount: items.length }
  } catch {
    if (seq === latest) failed.value = true
  }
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
function go(change) {
  const next = { ...condition.value, ...change }
  const query = { tab: 'reviews' }
  if (next.keyword) query.q = next.keyword
  if (next.sort !== 'latest') query.sort = next.sort
  if (next.page > 1) query.page = String(next.page)
  router.push({ path: '/posts', query })
}

const search = () => go({ keyword: text.value.trim(), page: 1 })
const changeSort = (sort) => go({ sort, page: 1 })
const changePage = (page) => go({ page })

const dateOf = (item) => formatExactTime(item.createdAt)?.slice(0, 10)
</script>

<template>
  <div class="review-tab">
    <h1 class="text-h5 font-weight-bold mb-4">기관 리뷰</h1>

    <form class="review-tab__search" role="search" @submit.prevent="search">
      <input
        v-model="text"
        type="search"
        class="review-tab__input"
        maxlength="100"
        aria-label="기관명 검색"
        placeholder="기관명으로 검색"
        autocomplete="off"
      />
      <UiButton type="submit" variant="primary">검색</UiButton>
    </form>

    <div class="d-flex align-center justify-space-between ga-2 mt-4 mb-2">
      <p v-if="result" class="text-body-2">
        {{ condition.keyword ? '검색 결과' : '전체' }}
        <strong>{{ result.totalCount.toLocaleString('ko-KR') }}</strong> 건
      </p>
      <span v-else />
      <UiSortSelect
        :model-value="condition.sort"
        :options="SORT_OPTIONS"
        @update:model-value="changeSort"
      />
    </div>

    <RetryNotice v-if="failed" message="기관 리뷰를 불러오지 못했습니다" @retry="load" />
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
        <li v-for="item in result.items" :key="item.reviewId" class="review-tab__row">
          <div class="review-tab__agency">
            <router-link
              :to="`/agencies/${encodeURIComponent(item.agencyCode)}`"
              class="ui-link font-weight-bold"
            >
              {{ item.agencyName }}
              <v-icon icon="mdi-chevron-right" size="16" aria-hidden="true" />
            </router-link>
            <div><UiStars :value="reviewScore(item)" show-value /></div>
          </div>
          <div class="review-tab__text">
            <p>{{ item.summaryLine }}</p>
            <p class="text-caption ui-sub mt-1">
              <slot name="author" :author="item.author">{{ reviewAuthorName(item.author) }}</slot>
              · {{ dateOf(item) }}
            </p>
          </div>
        </li>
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
  </div>
</template>

<style scoped>
.review-tab__search {
  display: flex;
  gap: 8px;
  padding: 14px;
  border-radius: var(--radius-sm);
  background: var(--bg);
}

.review-tab__input {
  flex: 1;
  min-width: 0;
  padding: 8px 12px;
  border: 1px solid var(--border);
  border-radius: var(--radius-sm);
  background: var(--white);
  font-size: 0.875rem;
}

.review-tab__input::placeholder {
  color: var(--placeholder);
}

.review-tab__row {
  display: flex;
  flex-wrap: wrap;
  gap: 8px 24px;
  padding: 16px 8px;
  font-size: 0.875rem;
  overflow-wrap: anywhere;
}

.review-tab__agency {
  flex: 0 0 180px;
  min-width: 0;
}

.review-tab__text {
  flex: 1 1 220px;
  min-width: 0;
}
</style>
