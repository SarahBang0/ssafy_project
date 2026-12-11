<script setup>
import { computed, ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'

import { getCategories } from '@/api/categories'
import { toCategoryItems } from '@/utils/categoryItems'
import ListPagination from '@/components/ListPagination.vue'
import SearchFilterPanel from '@/components/SearchFilterPanel.vue'
import SearchResultBar from '@/components/SearchResultBar.vue'
import SearchResultList from '@/components/SearchResultList.vue'
import SearchTopBar from '@/components/SearchTopBar.vue'
import { useBidSearch } from '@/composables/useBidSearch'
import { useSectionCollectedAt } from '@/composables/useSectionCollectedAt'
import { useAuthStore } from '@/stores/auth'
import { parseSearchQuery, toSearchParams, toSearchQuery } from '@/utils/searchQuery'

// FR-BID-02.17 `/bids` 화면 조립. 주소(route.query)가 유일한 출처다.
// 자식 이벤트 → 새 조건 → (지금과 다르면) router.push → 주소가 바뀌면 02.8로 읽어 02.16 search.
// BUG-1394: 분류 건수는 검색 조건(분류·쪽·정렬 제외)이 바뀔 때만 다시 부르고, 마지막 요청의 응답만 반영한다.
const route = useRoute()
const router = useRouter()
const auth = useAuthStore()
const { loading, error, items, totalCount, page, size, collectedAt, search, retry } = useBidSearch()
// 수집 시각은 LNB 아래 기준 시각 상자로 보낸다 (FR-MYPAGE-01.11)
useSectionCollectedAt(() => collectedAt.value)

const PANEL_KEYS = [
  'agency',
  'minPrice',
  'maxPrice',
  'closeFrom',
  'closeTo',
  'category',
  'negotiation',
  'includeClosed',
]

const condition = computed(() => parseSearchQuery(route.query))

// 패널에 주는 필터: 주소의 패널 조건이 바뀌었을 때만 새 객체로 바꾼다 (검색어·정렬·쪽만 바뀌면 그대로).
// 새 객체가 되면 패널이 칸을 다시 채운다.
const panelFilter = ref({})
let panelSignature = null

function syncPanelFilter(current) {
  const picked = Object.fromEntries(
    PANEL_KEYS.filter((key) => key in current).map((key) => [key, current[key]]),
  )
  const signature = JSON.stringify(picked)
  if (signature === panelSignature) return
  panelSignature = signature
  panelFilter.value = picked
}

const hasFilter = computed(() =>
  PANEL_KEYS.some((key) => condition.value[key] !== undefined && condition.value[key] !== false),
)

const categories = ref([])
let categoriesSignature = null
let categoriesRequestId = 0

// 분류 건수에 반영하지 않는 조건(분류·쪽·크기·정렬)을 뺀 검색 조건이 지난번과 다를 때만 부른다
function refreshCategories(current) {
  const params = toSearchParams(current)
  for (const key of ['category', 'page', 'size', 'sort']) delete params[key]
  const signature = JSON.stringify(params)
  if (signature === categoriesSignature) return
  categoriesSignature = signature
  const requestId = ++categoriesRequestId
  const request = Object.keys(params).length > 0 ? getCategories(params) : getCategories()
  request.then(
    (data) => {
      if (requestId === categoriesRequestId) categories.value = toCategoryItems(data?.groups)
    },
    () => {}, // 분류를 못 받아도 검색은 쓴다 (처음이면 선택지가 비어 있고, 다시 부르기면 이전 선택지를 둔다)
  )
}

// 「다시 시도」를 누른 뒤 응답이 올 때까지 true. 이 동안 오류 안내를 두고 버튼을 막는다.
const retrying = ref(false)

watch(
  () => route.query,
  (query) => {
    if (route.name !== 'bids') return // 다른 화면으로 떠나는 중
    const current = parseSearchQuery(query)
    syncPanelFilter(current)
    refreshCategories(current)
    retrying.value = false
    search(current)
  },
  { immediate: true },
)

// 로그인·로그아웃·세션 만료로 로그인 상태가 바뀌면 같은 조건으로 다시 검색한다 (watched가 달라진다, FR-WATCH-01.7).
watch(
  () => auth.isLoggedIn,
  () => {
    if (route.name !== 'bids') return // 다른 화면으로 떠나는 중
    search(condition.value)
  },
)

watch(loading, (value) => {
  if (!value) retrying.value = false
})

function go(changes) {
  const next = { ...condition.value, ...changes }
  const query = toSearchQuery(next)
  if (JSON.stringify(query) === JSON.stringify(toSearchQuery(condition.value))) return
  router.push({ name: 'bids', query })
}

const withoutPanel = Object.fromEntries(PANEL_KEYS.map((key) => [key, undefined]))

// 패널 「적용」·「초기화」(빈 필터)와 결과 「필터 초기화」는 같은 처리: 패널 키를 모두 바꾸고 쪽 1
// BUG-1395 수요기관 코드는 패널에 없으므로, 패널이 올린 기관명이 지금과 같을 때만 남기고 아니면 뺀다
function applyFilter(filter = {}) {
  const agencyCode =
    filter.agency !== undefined && filter.agency === condition.value.agency
      ? condition.value.agencyCode
      : undefined
  go({ ...withoutPanel, negotiation: false, includeClosed: false, ...filter, agencyCode, page: 1 })
}

function onRetry() {
  retrying.value = true
  retry()
}

const status = computed(() => {
  if (error.value || retrying.value) return 'error'
  return loading.value ? 'loading' : 'ready'
})
const ready = computed(() => status.value === 'ready')

// 쪽 초과(빈 목록인데 건수가 있음)이면 페이지 줄을 숨긴다. 총 쪽수 1 이하는 02.15가 숨긴다.
const showPagination = computed(
  () => ready.value && page.value !== null && !(items.value.length === 0 && totalCount.value > 0),
)
</script>

<template>
  <!-- FR-BID-02.22 전체 공고 (확정 시안 B1): 공고 LNB 안 제목 · 회색 상자(검색 + 조건 검색) · 결과 줄 · 줄 목록 -->
  <div class="bid-search">
    <SearchTopBar :keyword="condition.keyword" @update:keyword="go({ keyword: $event, page: 1 })">
      <SearchFilterPanel :filter="panelFilter" :categories="categories" @apply="applyFilter" />
    </SearchTopBar>

    <h2 class="d-sr-only">검색 결과</h2>
    <SearchResultBar
      class="mt-8 mb-3"
      :sort="condition.sort"
      :total-count="ready ? totalCount : null"
      @update:sort="go({ sort: $event, page: 1 })"
    />
    <SearchResultList
      :items="ready ? items : null"
      :total-count="ready ? totalCount : null"
      :status="status"
      :retrying="retrying && loading"
      :has-filter="hasFilter"
      @retry="onRetry"
      @reset-filter="applyFilter()"
      @first-page="go({ page: 1 })"
    />
    <div class="d-flex justify-center mt-6">
      <ListPagination
        v-if="showPagination"
        :page="page"
        :size="size"
        :total-count="totalCount"
        @update:page="go({ page: $event })"
      />
    </div>
  </div>
</template>
