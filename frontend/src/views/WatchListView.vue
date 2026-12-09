<script setup>
import { computed, ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'

import BidCardSkeleton from '@/components/BidCardSkeleton.vue'
import ConfirmDialog from '@/components/ConfirmDialog.vue'
import ListPagination from '@/components/ListPagination.vue'
import RetryNotice from '@/components/RetryNotice.vue'
import PreSpecLinkedBanner from '@/components/watch/PreSpecLinkedBanner.vue'
import UiButton from '@/components/ui/UiButton.vue'
import UiChip from '@/components/ui/UiChip.vue'
import WatchCard from '@/components/watch/WatchCard.vue'
import { getBoard, undoGiveUp } from '@/api/plans'
import { unwatchBid, unwatchPreSpec } from '@/api/watches'
import { useChangedBids } from '@/composables/useChangedBids'
import { useWatchList } from '@/composables/useWatchList'
import { useSectionCollectedAt } from '@/composables/useSectionCollectedAt'
import { undoGiveUpFailureMessage } from '@/utils/watchMessage'

// 찜 목록 화면 (FR-WATCH-03.5 제목, FR-WATCH-03.7 목록). 주소(route.query.page)가 유일한 출처다.
// 쪽이 바뀌면 useWatchList.load로 다시 부르고, 쪽 이동은 router.push로 주소만 바꾼다.
// FR-PLAN-01.12 카드 왼쪽 아래: 포기한 카드는 「포기 되돌리기」(undoGiveUp, 성공하면 그 카드만 갱신).
// FR-MYPAGE-01.14 (디자이너 검수 2차, 시안 377:5813): 줄마다 있던 「보드에서 보기」는 빼고 목록 위 작은 링크 하나로(/plans).
// 목록 위 상태 탭(전체 · 진행 중 · 마감 지남 · 포기 · 취소)과 보드 단계 범례. 「포기」 · 「취소」는 한 탭 「포기 · 취소」다 (FR-MYPAGE-01.16 4번). 찜 목록 API에 상태 거르기가 없어
// 탭은 지금 쪽의 줄을 서버 값(gaveUpAt · canceled · closed)으로 거른다. 건수는 보드(GET /api/plans, 포기 뺀 전부 · 쪽 없음)로 센다:
// 진행 중 · 마감 지남 · 취소는 보드 카드, 포기는 전체 − 보드 카드 수. 보드를 못 받으면 건수 없이 탭만 둔다.
// 체크리스트 막대도 보드 카드의 checklistDone/Total을 watchId로 붙인다.
// FR-WATCH-03.8 카드 동작: 찜 해제(확인 창 → DELETE → 같은 쪽 다시 부르기)와 메모 저장·사라진 찜 처리를 카드와 연결한다.
const route = useRoute()
const router = useRouter()
const { loading, error, items, totalCount, page, size, collectedAt, load, retry } = useWatchList()
// 수집 시각은 LNB 아래 기준 시각 상자로 보낸다 (FR-MYPAGE-01.11)
useSectionCollectedAt(() => collectedAt.value)

// FR-BID-05.7 「변경됨」: 이 쪽의 찜한 공고 번호로 한 번 묻는다. 찜한 사전규격은 묻지 않는다.
const changedBids = useChangedBids(() =>
  items.value.filter((item) => item.targetType === 'BID').map((item) => item.bid),
)

const SKELETON_COUNT = 4 // 검색 결과(SearchResultList)와 같은 개수

// 주소의 쪽. 1 이상의 정수가 아니면 1쪽으로 보되 주소는 고쳐 쓰지 않는다.
const currentPage = computed(() => {
  const raw = route.query.page
  if (typeof raw !== 'string' || !/^\d+$/.test(raw)) return 1
  const parsed = Number(raw)
  return parsed >= 1 ? parsed : 1
})

const now = ref(new Date()) // 카드의 마감 계산 기준. 불러올 때마다 새로 잡는다

// FR-WATCH-03.8 찜 해제 상태
const confirmOpen = ref(false)
const pendingItem = ref(null) // 확인 창이 묻고 있는 카드의 찜
const busyIds = ref({}) // watchId → true. 해제 요청 중인 카드
const unwatchErrors = ref({}) // watchId → 실패 문구
const goneNotice = ref(false) // 메모 저장 중 찜이 이미 해제된 걸 알게 됐을 때 목록 위에 남기는 안내

const UNWATCH_FAILED = '찜을 해제하지 못했습니다'

// FR-MYPAGE-01.14 보드 (체크리스트 막대 · 탭 건수). 실패하면 null
const board = ref(null)
let boardRequest = 0
async function loadBoard() {
  const seq = ++boardRequest
  try {
    const data = await getBoard()
    if (seq === boardRequest) board.value = Array.isArray(data?.items) ? data.items : null
  } catch {
    if (seq === boardRequest) board.value = null
  }
}
loadBoard()

const checklistById = computed(() => {
  const map = new Map()
  for (const card of board.value ?? []) {
    map.set(card.watchId, { done: card.checklistDone ?? 0, total: card.checklistTotal ?? 0 })
  }
  return map
})

// 상태 탭: 한 줄은 한 탭에만 든다 (포기 · 취소 > 마감 지남 > 진행 중). 포기한 줄과 취소된 줄은 「포기 · 취소」 한 탭이다
const isGaveUp = (item) => item.gaveUpAt !== null && item.gaveUpAt !== undefined
function statusOf(item) {
  if (isGaveUp(item) || item.canceled) return 'stopped'
  if (item.closed) return 'closed'
  return 'active'
}
const STATUS_TABS = [
  { key: 'all', label: '전체' },
  { key: 'active', label: '진행 중' },
  { key: 'closed', label: '마감 지남' },
  { key: 'stopped', label: '포기 · 취소' },
]
const statusTab = ref('all')
const tabCounts = computed(() => {
  const counts = { all: totalCount.value }
  const cards = board.value
  if (!cards || !Number.isFinite(totalCount.value)) return counts
  counts.active = cards.filter((card) => !card.closed && !card.canceled).length
  counts.closed = cards.filter((card) => card.closed && !card.canceled).length
  // 포기 · 취소 = 포기(전체 − 보드 카드 수) + 취소(보드 카드 중 취소)
  const gaveUp = totalCount.value - cards.length
  if (gaveUp >= 0) counts.stopped = gaveUp + cards.filter((card) => card.canceled).length
  return counts
})
const visibleItems = computed(() =>
  statusTab.value === 'all'
    ? items.value
    : items.value.filter((item) => statusOf(item) === statusTab.value),
)
// 쪽이 여럿이면 탭은 지금 쪽 안에서만 거른다는 것을 알린다
const filterNote = computed(
  () =>
    statusTab.value !== 'all' &&
    Number.isFinite(totalCount.value) &&
    totalCount.value > items.value.length,
)

// 보드 단계 범례 (시안 「단계 색 범례」: 청록이 짙을수록 마감에 가까움)
const STAGE_LEGEND = [
  { label: '사전규격', tone: 'line' },
  { label: '공고', tone: 'stage-review' },
  { label: '준비', tone: 'stage-prep' },
  { label: '투찰', tone: 'stage-bid' },
  { label: '결과', tone: 'stage-result' },
]

watch(
  currentPage,
  (target) => {
    if (route.name !== 'watches') return // 다른 화면으로 떠나는 중
    now.value = new Date()
    goneNotice.value = false
    load(target)
  },
  { immediate: true },
)

const ready = computed(() => !loading.value && !error.value && page.value !== null)
const isEmpty = computed(() => ready.value && totalCount.value === 0)
const showPagination = computed(
  () => ready.value && items.value.length > 0 && totalCount.value > size.value,
)

// 쪽 초과(빈 목록인데 건수가 있음)이면 마지막 쪽으로 맞춘다. 기록을 쌓지 않는다(replace).
watch(ready, (value) => {
  if (!value || route.name !== 'watches') return
  if (items.value.length > 0 || !(totalCount.value > 0)) return
  router.replace({ name: 'watches', query: { page: Math.ceil(totalCount.value / size.value) } })
})

function askUnwatch(item) {
  if (busyIds.value[item.watchId]) return
  pendingItem.value = item
  confirmOpen.value = true
}

// 「해제」: 창을 먼저 닫고 그 카드만 잠근 채 DELETE를 한 번 보낸다. 성공하면 같은 쪽을 다시 부른다.
async function confirmUnwatch() {
  const item = pendingItem.value
  confirmOpen.value = false
  pendingItem.value = null
  if (!item || busyIds.value[item.watchId]) return // 연타
  const id = item.watchId
  busyIds.value = { ...busyIds.value, [id]: true }
  unwatchErrors.value = { ...unwatchErrors.value, [id]: '' }
  try {
    if (item.targetType === 'BID') await unwatchBid(item.bid.bidNoticeNo)
    else await unwatchPreSpec(item.preSpec.preSpecNo)
    load(currentPage.value)
    loadBoard()
  } catch {
    unwatchErrors.value = { ...unwatchErrors.value, [id]: UNWATCH_FAILED }
  } finally {
    busyIds.value = { ...busyIds.value, [id]: false }
  }
}

// FR-PLAN-01.12 포기 되돌리기: 확인 없이 한 번 보내고, 성공하면 다시 부르지 않고 그 카드의 포기 표시·단계만 바꾼다
const undoBusyIds = ref({}) // watchId → true. 되돌리기 요청 중인 카드
const undoErrors = ref({}) // watchId → 실패 문구

async function undoGiveUpOf(item) {
  const id = item.watchId
  if (undoBusyIds.value[id]) return // 요청 중에는 무시
  undoBusyIds.value = { ...undoBusyIds.value, [id]: true }
  undoErrors.value = { ...undoErrors.value, [id]: '' }
  try {
    const result = await undoGiveUp(id)
    item.gaveUpAt = null
    item.stage = result.stage
    loadBoard()
  } catch (error) {
    undoErrors.value = { ...undoErrors.value, [id]: undoGiveUpFailureMessage(error) }
  } finally {
    undoBusyIds.value = { ...undoBusyIds.value, [id]: false }
  }
}

// 메모 저장 성공: 다시 부르지 않고 그 카드의 메모만 바꾼다
function onMemoSaved(item, memo) {
  item.memo = memo
}

// 메모 저장이 404(이미 해제된 찜): 카드가 다시 부르면 사라지므로 안내를 목록 위에 남기고 같은 쪽을 다시 부른다
function onWatchGone() {
  goneNotice.value = true
  load(currentPage.value)
}

function goPage(next) {
  router.push({ name: 'watches', query: { page: next } })
}
</script>

<template>
  <div class="watch-list">
    <!-- FR-MYPAGE-01.8 (확정 시안 C2): 굵은 윗선 + 줄 목록.
         FR-MYPAGE-01.12 (디자이너 검수): 제목 옆에 건수만 연한 회색 얇은 글자, 아래 「찜한 공고 n건」 줄은 없다 -->
    <div class="d-flex align-baseline mb-4">
      <h1 class="watch-list__title">찜한 공고</h1>
      <span v-if="ready" class="watch-list__count ui-num" data-testid="watch-count"
        >{{ totalCount.toLocaleString('ko-KR') }}<span class="d-sr-only">건</span></span
      >
    </div>

    <p v-if="goneNotice" role="status" class="text-body-2 mb-4">찜이 해제된 공고입니다</p>

    <!-- 로딩: 읽기 프로그램에는 한 번만 알리고, 스켈레톤은 감춘다 -->
    <template v-if="loading">
      <div role="status">
        <span class="d-sr-only">찜 목록을 불러오는 중입니다</span>
      </div>
      <v-row aria-hidden="true">
        <v-col v-for="n in SKELETON_COUNT" :key="n" cols="12">
          <BidCardSkeleton />
        </v-col>
      </v-row>
    </template>

    <RetryNotice v-else-if="error" message="찜 목록을 불러오지 못했습니다" @retry="retry" />

    <div v-else-if="isEmpty" class="text-center py-8">
      <p class="text-body-1 mb-4">아직 찜한 공고가 없습니다</p>
      <v-btn color="grey-darken-4" to="/bids">공고 검색으로</v-btn>
    </div>

    <template v-else-if="ready">
      <PreSpecLinkedBanner :items="items" />
      <!-- FR-MYPAGE-01.14 상태 탭 -->
      <div class="watch-list__tabs" role="group" aria-label="상태로 거르기">
        <button
          v-for="tab in STATUS_TABS"
          :key="tab.key"
          type="button"
          class="watch-list__tab"
          :class="{ 'watch-list__tab--on': statusTab === tab.key }"
          :aria-pressed="statusTab === tab.key ? 'true' : 'false'"
          :data-testid="`watch-tab-${tab.key}`"
          @click="statusTab = tab.key"
        >
          {{ tab.label }}
          <span v-if="Number.isFinite(tabCounts[tab.key])" class="ui-num">{{
            tabCounts[tab.key].toLocaleString('ko-KR')
          }}</span>
        </button>
      </div>
      <div class="watch-list__head">
        <p class="watch-list__legend" data-testid="watch-stage-legend">
          <span class="watch-list__legend-title">보드 단계</span>
          <UiChip v-for="stage in STAGE_LEGEND" :key="stage.label" :tone="stage.tone">{{
            stage.label
          }}</UiChip>
        </p>
        <router-link to="/plans" class="watch-list__board" data-testid="watch-board-link"
          >보드에서 보기 →</router-link
        >
      </div>
      <p v-if="filterNote" class="watch-list__note" data-testid="watch-filter-note">
        지금 쪽 안에서 거른 결과입니다
      </p>
      <div class="watch-list__rows">
        <p v-if="!visibleItems.length" class="watch-list__note py-6 text-center">
          이 쪽에 해당하는 찜이 없습니다
        </p>
        <div v-for="item in visibleItems" :key="item.watchId">
          <WatchCard
            :item="item"
            :now="now"
            :checklist="checklistById.get(item.watchId) ?? null"
            :changed="item.targetType === 'BID' && changedBids.has(item.bid?.bidNoticeNo)"
            :busy="Boolean(busyIds[item.watchId])"
            :unwatch-error="unwatchErrors[item.watchId] ?? ''"
            @unwatch="askUnwatch"
            @memo-saved="onMemoSaved(item, $event)"
            @watch-gone="onWatchGone"
          >
            <template v-if="isGaveUp(item)" #actions>
              <UiButton
                small
                :loading="Boolean(undoBusyIds[item.watchId])"
                @click="undoGiveUpOf(item)"
              >
                포기 되돌리기
              </UiButton>
              <span v-if="undoErrors[item.watchId]" class="text-caption text-error" role="alert">
                {{ undoErrors[item.watchId] }}
              </span>
            </template>
          </WatchCard>
        </div>
      </div>
      <div class="d-flex justify-center mt-6">
        <ListPagination
          v-if="showPagination"
          :page="page"
          :size="size"
          :total-count="totalCount"
          @update:page="goPage"
        />
      </div>
    </template>

    <ConfirmDialog
      v-model="confirmOpen"
      title="찜 해제"
      message="찜을 해제하면 메모와 준비 체크리스트도 함께 지워집니다"
      confirm-text="해제"
      cancel-text="취소"
      @confirm="confirmUnwatch"
    />
  </div>
</template>

<style scoped>
.watch-list__title {
  font-size: 1.375rem;
  font-weight: 700;
  color: var(--ink);
}

.watch-list__count {
  margin-left: 8px;
  color: var(--mute);
  font-size: 1.375rem;
  font-weight: 400;
}

.watch-list__rows {
  border-top: 2px solid var(--ink);
}

/* 시안 「상태 고르기」: 고른 것은 검정 바탕 흰 글자, 나머지는 회색 바탕 */
.watch-list__tabs {
  display: flex;
  flex-wrap: wrap;
  gap: 10px;
  margin-bottom: 20px;
}

.watch-list__tab {
  padding: 4px 12px;
  border-radius: var(--radius-sm);
  background: var(--line);
  color: var(--sub);
  font-size: var(--fs-small);
  font-weight: 500;
  line-height: 1.8;
}

.watch-list__tab--on {
  background: var(--ink);
  color: var(--white);
  font-weight: 700;
}

.watch-list__tab:focus-visible {
  outline: 2px solid var(--accent);
  outline-offset: 2px;
}

.watch-list__head {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  justify-content: space-between;
  gap: 8px 16px;
  margin-bottom: 12px;
}

.watch-list__legend {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  gap: 6px;
}

.watch-list__legend-title {
  margin-right: 2px;
  color: var(--mute);
  font-size: var(--fs-meta);
  font-weight: 700;
}

.watch-list__board {
  color: var(--sub);
  font-size: var(--fs-meta);
  text-decoration: none;
}

.watch-list__board:hover,
.watch-list__board:focus-visible {
  color: var(--ink);
  text-decoration: underline;
}

.watch-list__note {
  margin-bottom: 8px;
  color: var(--sub);
  font-size: var(--fs-meta);
}
</style>
