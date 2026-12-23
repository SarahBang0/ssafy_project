<script setup>
import { computed, reactive, ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'

import { searchBids } from '@/api/bids'
import { getCategories } from '@/api/categories'
import { getPreSpecs } from '@/api/preSpecs'
import { toCategoryItems } from '@/utils/categoryItems'
import ListPagination from '@/components/ListPagination.vue'
import SearchFilterPanel from '@/components/SearchFilterPanel.vue'
import SearchResultBar from '@/components/SearchResultBar.vue'
import PreSpecResultList from '@/components/PreSpecResultList.vue'
import SearchResultList from '@/components/SearchResultList.vue'
import SearchTopBar from '@/components/SearchTopBar.vue'
import { useBidSearch } from '@/composables/useBidSearch'
import { useSectionCollectedAt } from '@/composables/useSectionCollectedAt'
import { useAuthStore } from '@/stores/auth'
import { firstValue, parseSearchQuery, toSearchParams, toSearchQuery } from '@/utils/searchQuery'

// FR-BID-02.17 `/bids` 화면 조립. 주소(route.query)가 유일한 출처다.
// 자식 이벤트 → 새 조건 → (지금과 다르면) router.push → 주소가 바뀌면 02.8로 읽어 02.16 search.
// BUG-1394: 분류 건수는 검색 조건(분류·쪽·정렬 제외)이 바뀔 때만 다시 부르고, 마지막 요청의 응답만 반영한다.
const route = useRoute()
const router = useRouter()
const auth = useAuthStore()

// FR-BID-02.37 탭: 주소 `tab=prespec`이면 「사전규격」, 그 밖은 「입찰 공고」. parseSearchQuery는 tab을 읽지 않고 여기서 첫 값으로 판정한다.
// 두 탭은 목록 상태를 따로 가진다. 화면은 지금 탭의 것만 보여 주므로 이전 탭의 늦은 응답은 나오지 않는다.
const tab = computed(() => (firstValue(route.query, 'tab') === 'prespec' ? 'prespec' : 'bids'))
const bidSearch = reactive(useBidSearch())
const preSpecSearch = reactive(useBidSearch(getPreSpecs))
const current = computed(() => (tab.value === 'prespec' ? preSpecSearch : bidSearch))
const loading = computed(() => current.value.loading)
const error = computed(() => current.value.error)
const items = computed(() => current.value.items)
const totalCount = computed(() => current.value.totalCount)
const page = computed(() => current.value.page)
const size = computed(() => current.value.size)
// 수집 시각은 LNB 아래 기준 시각 상자로 보낸다 (FR-MYPAGE-01.11). 지금 탭의 것만 보낸다.
useSectionCollectedAt(() => current.value.collectedAt)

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

// 사전규격에는 분류·협상·수요기관 코드가 없다 (정한 것 29·30번): 사전규격 탭에서는 이 셋을 조건에서 뺀다.
function withoutPreSpecKeys(source) {
  const rest = { ...source }
  delete rest.category
  delete rest.negotiation
  delete rest.agencyCode
  return rest
}
// 지금 탭의 조건 (요청·필터 있음 판정·주소 비교에 쓴다)
const activeCondition = computed(() =>
  tab.value === 'prespec' ? withoutPreSpecKeys(condition.value) : condition.value,
)
// 탭을 붙인 주소 쿼리. 사전규격 탭은 늘 tab=prespec을 맨 앞에 남긴다.
function toTabQuery(source, targetTab) {
  return targetTab === 'prespec'
    ? { tab: 'prespec', ...toSearchQuery(withoutPreSpecKeys(source)) }
    : toSearchQuery(source)
}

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

// 사전규격 탭의 필터 있음 판정은 분류·협상을 뺀 패널 키로 본다 (정한 것 34번)
const hasFilter = computed(() =>
  PANEL_KEYS.some(
    (key) => activeCondition.value[key] !== undefined && activeCondition.value[key] !== false,
  ),
)

// 패널에 실제로 주는 필터: 사전규격 탭은 분류·협상을 뺀다 (FR-BID-02.38)
const filterForPanel = computed(() =>
  tab.value === 'prespec' ? withoutPreSpecKeys(panelFilter.value) : panelFilter.value,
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

// FR-BID-01.68 (지은 댓글 91): 탭별로 알고 있는 건수. 탭 · 정렬 · 쪽을 바꿔도 두고 새 숫자가 오면 바꾼다.
const counts = reactive({ bids: null, prespec: null })
let countedTab = null
let commonSignature = null // 두 탭 공통 조건 (분류 · 협상 · 기관 코드 · 정렬 · 쪽 제외)
let ownSignature = null // 지금 탭의 요청 조건 (정렬 · 쪽 · 크기 제외)

// 조건이 바뀐 탭의 건수만 비운다: 공통 조건이면 두 탭, 같은 탭의 그 밖의 조건이면 지금 탭. 탭만 바뀌면 그대로 둔다.
// 다른 탭에 있던 동안의 건수는 공통 조건으로 센 것이라, 뒤로 가기로 분류 등이 되살아난 채 돌아오면 지금 탭을 비운다.
function clearStaleCounts(parsed, currentTab) {
  const signatureOf = (source) => {
    const params = toSearchParams(source)
    for (const key of ['sort', 'page', 'size']) delete params[key]
    return JSON.stringify(params)
  }
  const common = signatureOf(withoutPreSpecKeys(parsed))
  const own = signatureOf(activeCondition.value)
  if (common !== commonSignature) {
    counts.bids = null
    counts.prespec = null
  } else if (own !== (currentTab === countedTab ? ownSignature : common)) {
    counts[currentTab] = null
  }
  countedTab = currentTab
  commonSignature = common
  ownSignature = own
}

// FR-BID-02.39 다른 탭 건수: 공통 조건(분류·협상·기관 코드·정렬·쪽 제외)에 page=1·size=1로 부른 totalCount.
// 대상 탭과 조건이 지난번과 다를 때만 다시 부르고(정렬·쪽만 바뀌면 안 부름), 마지막 요청의 응답만 반영한다 (BUG-1394과 같은 방식).
let otherCountSignature = null
let otherCountRequestId = 0

function refreshOtherCount(parsed, currentTab) {
  const params = toSearchParams(withoutPreSpecKeys(parsed))
  delete params.sort
  Object.assign(params, { page: 1, size: 1 })
  const signature = JSON.stringify([currentTab, params])
  if (signature === otherCountSignature) return
  otherCountSignature = signature
  const requestId = ++otherCountRequestId
  const otherTab = currentTab === 'prespec' ? 'bids' : 'prespec'
  const fetchCount = otherTab === 'bids' ? searchBids : getPreSpecs
  fetchCount(params).then(
    (body) => {
      if (requestId === otherCountRequestId) counts[otherTab] = body?.totalCount ?? null
    },
    () => {
      if (requestId === otherCountRequestId) counts[otherTab] = null // 못 받으면 이름만 둔다
    },
  )
}

// 「다시 시도」를 누른 뒤 응답이 올 때까지 true. 이 동안 오류 안내를 두고 버튼을 막는다.
const retrying = ref(false)

// 탭이 바뀌면 그 탭의 기준 시각을 새 응답이 올 때까지 비운다 (FR-BID-02.37). 기준 시각 보내기보다 먼저 비우려고 sync로 건다.
watch(
  tab,
  () => {
    current.value.collectedAt = null
  },
  { flush: 'sync' },
)

watch(
  () => route.query,
  (query) => {
    if (route.name !== 'bids') return // 다른 화면으로 떠나는 중
    const parsed = parseSearchQuery(query)
    syncPanelFilter(parsed)
    retrying.value = false
    clearStaleCounts(parsed, tab.value)
    refreshOtherCount(parsed, tab.value)
    if (tab.value === 'prespec') {
      preSpecSearch.search(withoutPreSpecKeys(parsed)) // 사전규격 탭은 분류 건수와 공고 검색을 부르지 않는다
      return
    }
    refreshCategories(parsed)
    bidSearch.search(parsed)
  },
  { immediate: true },
)

// 로그인·로그아웃·세션 만료로 로그인 상태가 바뀌면 지금 탭만 같은 조건으로 다시 검색한다 (watched가 달라진다, FR-WATCH-01.7).
watch(
  () => auth.isLoggedIn,
  () => {
    if (route.name !== 'bids') return // 다른 화면으로 떠나는 중
    current.value.search(activeCondition.value)
  },
)

watch(loading, (value) => {
  if (!value) retrying.value = false
})

function go(changes) {
  const next = { ...condition.value, ...changes }
  const query = toTabQuery(next, tab.value)
  if (JSON.stringify(query) === JSON.stringify(toTabQuery(condition.value, tab.value))) return
  router.push({ name: 'bids', query })
}

// 탭 누르기 (FR-BID-02.37): 공통 조건은 남기고 쪽·분류·협상·기관 코드는 지운다. 지금 탭을 다시 누르면 아무 일도 없다.
function switchTab(target) {
  if (target === tab.value) return
  router.push({ name: 'bids', query: toTabQuery({ ...condition.value, page: 1 }, target) })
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
  current.value.retry()
}

const status = computed(() => {
  if (error.value || retrying.value) return 'error'
  return loading.value ? 'loading' : 'ready'
})
const ready = computed(() => status.value === 'ready')

// 지금 탭의 목록 응답을 건수에 반영한다 (오류면 이름만). post: route.query watch가 search()를 부른 뒤에 돌아야
// 전에 갔던 탭의 낡은 ready · totalCount를 새 값으로 잘못 쓰지 않는다.
watch(
  [tab, status, totalCount],
  ([currentTab, currentStatus, count]) => {
    if (currentStatus === 'ready') counts[currentTab] = count
    else if (currentStatus === 'error') counts[currentTab] = null
  },
  { flush: 'post' },
)

// 탭 이름 옆 건수 (FR-BID-02.37 · 02.39, FR-BID-01.68): 알고 있는 숫자가 없으면 이름만.
function tabCount(target) {
  const count = counts[target]
  return typeof count === 'number' ? count.toLocaleString('ko-KR') : ''
}

// 쪽 초과(빈 목록인데 건수가 있음)이면 페이지 줄을 숨긴다. 총 쪽수 1 이하는 02.15가 숨긴다.
const showPagination = computed(
  () => ready.value && page.value !== null && !(items.value.length === 0 && totalCount.value > 0),
)
</script>

<template>
  <!-- FR-BID-02.22 전체 공고 (확정 시안 B1): 공고 LNB 안 제목 · 회색 상자(검색 + 조건 검색) · 결과 줄 · 줄 목록 -->
  <div class="bid-search">
    <SearchTopBar :keyword="condition.keyword" @update:keyword="go({ keyword: $event, page: 1 })">
      <!-- FR-BID-02.38: 탭이 바뀌면 패널을 새로 만들어 적용하지 않은 입력을 버리고 주소 기준으로 다시 채운다 -->
      <SearchFilterPanel
        :key="tab"
        :filter="filterForPanel"
        :categories="categories"
        :pre-spec="tab === 'prespec'"
        @apply="applyFilter"
      />
    </SearchTopBar>

    <!-- FR-BID-02.37 탭 줄: 왼쪽 탭(이름 옆 건수), 오른쪽 끝 정렬. 모양은 맞춤 화면(RecommendedView)과 같고, 선택은 라우트 이름이 아니라 주소의 tab 판정값이다.
         좁아도 탭+정렬 한 줄 아래에 회색 선 (FR-BID-01.66 2차-2, 모양은 tokens.css .ui-sort-tabs) -->
    <div class="ui-sort-tabs mt-6 mb-2">
      <div class="bid-search__tabbar ui-sort-tabs__bar">
        <v-tabs :model-value="tab" align-tabs="start" hide-slider @update:model-value="switchTab">
          <v-tab value="bids" class="text-none">
            <span class="bid-search__steady" data-text="입찰 공고">입찰 공고</span
            ><span
              v-if="tabCount('bids')"
              class="bid-search__count bid-search__steady"
              :data-text="tabCount('bids')"
              >{{ tabCount('bids') }}</span
            >
          </v-tab>
          <v-tab value="prespec" class="text-none">
            <span class="bid-search__steady" data-text="사전규격">사전규격</span
            ><span
              v-if="tabCount('prespec')"
              class="bid-search__count bid-search__steady"
              :data-text="tabCount('prespec')"
              >{{ tabCount('prespec') }}</span
            >
          </v-tab>
        </v-tabs>
        <SearchResultBar
          class="ui-sort-tabs__sort"
          :sort="condition.sort"
          @update:sort="go({ sort: $event, page: 1 })"
        />
      </div>
    </div>

    <h2 class="d-sr-only">검색 결과</h2>
    <PreSpecResultList
      v-if="tab === 'prespec'"
      :items="ready ? items : null"
      :total-count="ready ? totalCount : null"
      :status="status"
      :retrying="retrying && loading"
      :has-filter="hasFilter"
      @retry="onRetry"
      @reset-filter="applyFilter()"
      @first-page="go({ page: 1 })"
    />
    <SearchResultList
      v-else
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

<style scoped>
/* 탭 줄 선과 겹쳐 두 줄로 보이지 않게, 이 화면에서만 목록 맨 위 윗선을 끈다 (두 탭 목록 부품의 rows 상자) */
.bid-search :deep(.search-result-list__rows),
.bid-search :deep(.pre-spec-result-list__rows) {
  border-top: 0;
}

/* 탭 건수는 이름 뒤 6px, 탭 글자와 같은 색 (RecommendedView와 같은 모양) */
.bid-search__count {
  margin-left: 6px;
  color: inherit;
}

/* FR-BID-01.68 1번: 고른 탭만 굵어져 옆 탭 이름이 밀리지 않게, 보이지 않는 굵은 글자로 폭을 미리 잡는다 */
.bid-search__steady {
  display: inline-grid;
}

.bid-search__steady::after {
  height: 0;
  overflow: hidden;
  visibility: hidden;
  font-weight: 700;
  content: attr(data-text);
}
</style>
