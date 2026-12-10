<script setup>
// FR-REVIEW-06 커뮤니티 「기관 리뷰」 탭 `/posts?tab=reviews` (와이어프레임 D4). 로그인 없이 본다.
// 주소의 q·sort·page가 유일한 출처다. 리뷰는 기관 상세에서만 쓴다.
// FR-REVIEW-06.4: 기관명 검색(q)과 「별점 낮은순」(sort=rating_asc)은 서버가 거르고 정렬한다 (서버 06.3).
// 쪽마다 size=8(FR-BID-02.25)로 한 번만 부른다. 주소의 sort 값은 06.2 그대로(rating_low)이고 요청에서만 rating_asc로 바꾼다.
import { computed, ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'

import { getReviews } from '@/api/reviews'
import CompanyLink from '@/components/follow/CompanyLink.vue'
import ListPagination from '@/components/ListPagination.vue'
import RetryNotice from '@/components/RetryNotice.vue'
import UiButton from '@/components/ui/UiButton.vue'
import UiEmpty from '@/components/ui/UiEmpty.vue'
import UiSortSelect from '@/components/ui/UiSortSelect.vue'
import UiStars from '@/components/ui/UiStars.vue'
import { formatExactTime } from '@/utils/dateText'
import { LIST_PAGE_SIZE } from '@/utils/listPageSize'
import { reviewScore } from '@/utils/reviewText'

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

// 서버는 q가 100자(코드포인트)를 넘으면 400이다. 입력칸은 100자까지만 받고, 주소로 더 길게 와도 앞 100자로 찾는다.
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

async function load() {
  const seq = ++latest
  const { keyword, sort, page } = condition.value
  failed.value = false
  result.value = null
  try {
    // 검색어가 비면(앞뒤 공백뿐 포함) q를 보내지 않는다
    const body = await getReviews({
      q: keyword || undefined,
      sort: requestSort(sort),
      page,
      size: PAGE_SIZE,
    })
    if (seq === latest) result.value = { items: body.items, totalCount: body.totalCount }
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
    <h1 class="review-tab__title mb-4">기관 리뷰</h1>

    <!-- 디자인 시안 v2 D4 (FR-BOARD-02.7): 검색은 흰 상자(ui-card--lg) 안 한 줄 -->
    <form class="review-tab__search ui-card ui-card--lg" role="search" @submit.prevent="search">
      <input
        v-model="text"
        type="search"
        class="review-tab__input"
        :maxlength="KEYWORD_MAX"
        aria-label="기관명 검색"
        placeholder="기관명으로 검색"
        autocomplete="off"
      />
      <UiButton type="submit" variant="primary" class="review-tab__submit">검색</UiButton>
    </form>

    <div class="d-flex align-center justify-space-between ga-2 mt-4 mb-2">
      <p v-if="result" class="review-tab__count">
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
              class="ui-link review-tab__agency-name"
            >
              <!-- 「›」가 혼자 다음 줄로 가지 않게 마지막 글자와 붙인다 (디자이너 검수 FR-USER-03.17) -->
              {{ (item.agencyName ?? '').slice(0, -1)
              }}<span class="text-no-wrap"
                >{{ (item.agencyName ?? '').slice(-1)
                }}<v-icon icon="mdi-chevron-right" size="16" aria-hidden="true"
              /></span>
            </router-link>
            <div><UiStars :value="reviewScore(item)" show-value /></div>
          </div>
          <div class="review-tab__text">
            <p>{{ item.summaryLine }}</p>
            <p class="review-tab__meta ui-sub mt-1">
              <CompanyLink :author="item.author" />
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
.review-tab__title {
  font-size: var(--fs-page-title);
  font-weight: 700;
  color: var(--ink);
}

.review-tab__search {
  display: flex;
  gap: 8px;
  padding: 15px;
}

.review-tab__submit {
  height: var(--ctl-h) !important;
}

.review-tab__count {
  font-size: var(--fs-small);
  color: var(--sub);
}

.review-tab__count strong {
  color: var(--ink);
}

.review-tab__agency-name {
  font-size: var(--fs-card-title);
  font-weight: 700;
}

.review-tab__meta {
  font-size: var(--fs-meta);
}

.review-tab__input {
  flex: 1;
  min-width: 0;
  height: var(--ctl-h);
  padding: 0 14px;
  border: 1px solid var(--border);
  border-radius: var(--radius-sm);
  background: var(--white);
  font-size: var(--fs-body);
}

.review-tab__input::placeholder {
  color: var(--placeholder);
}

.review-tab__row {
  display: flex;
  flex-wrap: wrap;
  gap: 8px 24px;
  padding: 18px 8px;
  font-size: var(--fs-body);
  overflow-wrap: anywhere;
}

.review-tab__agency {
  flex: 0 0 200px;
  word-break: keep-all;
  min-width: 0;
}

.review-tab__text {
  flex: 1 1 220px;
  min-width: 0;
}
</style>
