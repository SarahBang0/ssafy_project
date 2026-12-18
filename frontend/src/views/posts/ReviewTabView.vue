<script setup>
// FR-REVIEW-06 커뮤니티 「기관 리뷰」 탭 `/posts?tab=reviews` (와이어프레임 D4). 로그인 없이 본다.
// 주소의 q·sort·page가 유일한 출처다. 리뷰는 기관 상세에서만 쓴다.
// FR-REVIEW-06.4: 기관명 검색(q)과 「별점 낮은순」(sort=rating_asc)은 서버가 거르고 정렬한다 (서버 06.3).
// 쪽마다 size=8(FR-BID-02.25)로 한 번만 부른다. 주소의 sort 값은 06.2 그대로(rating_low)이고 요청에서만 rating_asc로 바꾼다.
// FR-REVIEW-06.5: 검색창은 공통 SearchBox(M7), 줄을 누르거나 줄 끝 단추를 누르면 세부 점수 3개가 펼쳐진다(M9).
import { computed, ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'

import { getReviews } from '@/api/reviews'
import CompanyLink from '@/components/follow/CompanyLink.vue'
import ListPagination from '@/components/ListPagination.vue'
import RetryNotice from '@/components/RetryNotice.vue'
import ReviewParticipationBadge from '@/components/review/ReviewParticipationBadge.vue'
import SearchBox from '@/components/SearchBox.vue'
import UiEmpty from '@/components/ui/UiEmpty.vue'
import UiSelect from '@/components/ui/UiSelect.vue'
import UiStars from '@/components/ui/UiStars.vue'
import { formatExactTime } from '@/utils/dateText'
import { LIST_PAGE_SIZE } from '@/utils/listPageSize'
import { RATING_FIELDS, reviewScore } from '@/utils/reviewText'
import { ChevronDown, ChevronRight, ChevronUp } from '@lucide/vue'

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
const openIds = ref(new Set()) // 세부 점수를 펼친 리뷰 reviewId (M9)
const failed = ref(false)
const text = ref('')
let latest = 0

async function load() {
  const seq = ++latest
  const { keyword, sort, page } = condition.value
  failed.value = false
  result.value = null
  openIds.value = new Set()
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

const search = (keyword) => go({ keyword, page: 1 })
const changeSort = (sort) => go({ sort, page: 1 })
const changePage = (page) => go({ page })

// 줄을 누르면 펼친다. 기관명 · 회사명 링크를 누른 것은 이동이라 펼치지 않는다 (단추는 자기 click에서 처리).
function toggle(reviewId) {
  const next = new Set(openIds.value)
  if (!next.delete(reviewId)) next.add(reviewId)
  openIds.value = next
}
function onRowClick(event, reviewId) {
  if (event.target.closest('a')) return
  toggle(reviewId)
}
const detailId = (reviewId) => `review-detail-${reviewId}`

const dateOf = (item) => formatExactTime(item.createdAt)?.slice(0, 10)
</script>

<template>
  <div class="review-tab">
    <h1 class="review-tab__title mb-4">기관 리뷰</h1>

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
        <li v-for="item in result.items" :key="item.reviewId">
          <div class="review-tab__row" @click="onRowClick($event, item.reviewId)">
            <div class="review-tab__agency">
              <router-link
                :to="`/agencies/${encodeURIComponent(item.agencyCode)}`"
                class="ui-link review-tab__agency-name"
              >
                <!-- 「›」가 혼자 다음 줄로 가지 않게 마지막 글자와 붙인다 (디자이너 검수 FR-USER-03.17) -->
                {{ (item.agencyName ?? '').slice(0, -1)
                }}<span class="text-no-wrap"
                  >{{ (item.agencyName ?? '').slice(-1)
                  }}<v-icon :icon="ChevronRight" size="16" aria-hidden="true"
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
              <div v-if="item.participation" class="review-tab__badge">
                <ReviewParticipationBadge :participation="item.participation" />
              </div>
            </div>
            <!-- 키보드는 이 단추로 연다 (줄 click은 마우스 편의) -->
            <button
              type="button"
              class="review-tab__toggle"
              :aria-expanded="openIds.has(item.reviewId) ? 'true' : 'false'"
              :aria-controls="detailId(item.reviewId)"
              :aria-label="openIds.has(item.reviewId) ? '세부 점수 접기' : '세부 점수 펼치기'"
              @click.stop="toggle(item.reviewId)"
            >
              <v-icon
                :icon="openIds.has(item.reviewId) ? ChevronUp : ChevronDown"
                size="24"
                aria-hidden="true"
              />
            </button>
          </div>
          <dl
            v-show="openIds.has(item.reviewId)"
            :id="detailId(item.reviewId)"
            class="review-tab__detail"
          >
            <div v-for="field in RATING_FIELDS" :key="field.key" class="review-tab__detail-item">
              <dt>{{ field.label }}</dt>
              <dd><UiStars :value="item[field.key]" show-value /></dd>
            </div>
          </dl>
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

.review-tab__agency-name {
  font-size: var(--fs-card-title);
  font-weight: 700;
}

.review-tab__meta {
  font-size: var(--fs-meta);
}

/* FR-REVIEW-04.9: 작성자 · 날짜 줄 바로 아래 한 줄 */
.review-tab__badge {
  display: flex;
  margin-top: 4px;
}

.review-tab__row {
  display: grid;
  grid-template-columns: 200px minmax(0, 1fr) auto;
  align-items: start;
  gap: 8px 24px;
  padding: 18px 8px;
  font-size: var(--fs-body);
  overflow-wrap: anywhere;
  cursor: pointer;
}

.review-tab__agency {
  word-break: keep-all;
  min-width: 0;
}

.review-tab__text {
  min-width: 0;
}

.review-tab__toggle {
  display: inline-flex;
  align-items: center;
  justify-content: center;
  width: 40px;
  height: 40px;
  margin: -8px 0;
  border-radius: var(--radius-sm);
  color: var(--sub);
}

.review-tab__toggle:hover,
.review-tab__toggle:focus-visible {
  background: var(--bg);
  color: var(--ink);
}

/* 펼친 칸: 세부 점수 3개만 (「전체 내용」은 서버가 목록에 content를 내리지 않아 없다, M9) */
.review-tab__detail {
  display: flex;
  flex-wrap: wrap;
  gap: 8px 32px;
  margin: 0 8px 18px;
  padding: 12px 16px;
  border-radius: var(--radius-md);
  background: var(--bg);
  font-size: var(--fs-small);
}

.review-tab__detail-item {
  display: flex;
  align-items: center;
  gap: 8px;
}

.review-tab__detail-item dt {
  color: var(--sub);
}

.review-tab__detail-item dd {
  margin: 0;
}

/* 360: 줄은 한 열이고(기관 · 한 줄 요약이 위아래로 쌓이고 단추만 오른쪽 위), 펼친 칸도 한 열 */
@media (max-width: 599px) {
  .review-tab__row {
    grid-template-columns: minmax(0, 1fr) auto;
  }

  .review-tab__toggle {
    grid-column: 2;
    grid-row: 1;
  }

  .review-tab__text {
    grid-column: 1;
  }

  .review-tab__detail {
    flex-direction: column;
  }
}
</style>
