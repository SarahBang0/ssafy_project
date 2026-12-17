<script setup>
import { computed, ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'

import BidCardSkeleton from '@/components/BidCardSkeleton.vue'
import ConfirmDialog from '@/components/ConfirmDialog.vue'
import ListPagination from '@/components/ListPagination.vue'
import RetryNotice from '@/components/RetryNotice.vue'
import PreSpecLinkedBanner from '@/components/watch/PreSpecLinkedBanner.vue'
import UiButton from '@/components/ui/UiButton.vue'
import UiSelect from '@/components/ui/UiSelect.vue'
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
// 목록 위 상태 탭(전체 · 진행 중 · 마감 지남 · 포기 · 취소)과 보드 단계 범례. 「포기」 · 「취소」는 한 탭 「포기 · 취소」다 (FR-MYPAGE-01.16 4번).
// FR-WATCH-03.10: 탭(status)과 종류 칩(type)은 서버가 거르고(GET /api/watches?status=&type=), 탭 건수는 응답 counts를 쓴다.
// 탭 · 종류 · 쪽은 주소(?status=ACTIVE&type=BID&page=2)에 남겨 뒤로 가기에도 유지된다. 거르기를 바꾸면 1쪽으로 간다.
// counts가 없으면 건수 없이 탭만 둔다. 체크리스트 막대는 그대로 보드 카드(GET /api/plans)의 checklistDone/Total을 watchId로 붙인다.
// FR-MYPAGE-01.22 (3차 시안 Z12): 줄 목록 → 2열 카드. 머리 오른쪽 끝 「보드에서 보기 →」, 보드 단계 범례는 없다. 종류 칩 → 드롭다운 「종류」,
// 드롭다운 「단계」는 서버에 거르기가 없어서 1쪽 size=100으로 받아 item.stage로 화면에서 거르고 쪽 넘김을 숨긴다 (?stage=PRE_SPEC|NOTICE|PREP|BID|RESULT).
// 받은 전체 건수가 100을 넘을 때만 「앞 100건 안에서 거른 결과입니다」. 단계를 바꾸면 1쪽, 「전체」면 지금처럼 8개씩 쪽 넘김.
// FR-WATCH-03.8 카드 동작: 찜 해제(확인 창 → DELETE → 같은 쪽 다시 부르기)와 메모 저장·사라진 찜 처리를 카드와 연결한다.
const route = useRoute()
const router = useRouter()
const { loading, error, items, totalCount, counts, page, size, collectedAt, load, retry } =
  useWatchList()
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

// FR-WATCH-03.10 주소의 거르기. 서버 값과 글자까지 같을 때만 쓰고, 아니면 전체로 보되 주소는 고쳐 쓰지 않는다
const STATUS_VALUES = ['ACTIVE', 'CLOSED', 'STOPPED']
const TYPE_VALUES = ['BID', 'PRE_SPEC']
const statusParam = computed(() => {
  const raw = route.query.status
  return STATUS_VALUES.includes(raw) ? raw : undefined
})
const typeParam = computed(() => {
  const raw = route.query.type
  return TYPE_VALUES.includes(raw) ? raw : undefined
})
// FR-MYPAGE-01.22 단계. 보드 단계 값(PRE_SPEC · NOTICE · PREP · BID · RESULT)과 글자까지 같을 때만 쓴다
const STAGE_VALUES = ['PRE_SPEC', 'NOTICE', 'PREP', 'BID', 'RESULT']
const STAGE_FETCH_SIZE = 100 // 서버 size 최대
const stageParam = computed(() => {
  const raw = route.query.stage
  return STAGE_VALUES.includes(raw) ? raw : undefined
})

// 쪽 · 거르기로 주소 쿼리를 만든다. 전체(거르지 않음)는 넣지 않고, 쪽은 지금처럼 늘 넣는다
// 「전체」는 status · type을 undefined로 넘기므로 기본값(구조 분해 기본값)이 아니라 키가 있는지로 가른다
function listQuery(change = {}) {
  const status = 'status' in change ? change.status : statusParam.value
  const type = 'type' in change ? change.type : typeParam.value
  const stage = 'stage' in change ? change.stage : stageParam.value
  const query = {}
  if (status) query.status = status
  if (type) query.type = type
  if (stage) query.stage = stage
  query.page = change.page ?? 1
  return query
}

const now = ref(new Date()) // 카드의 마감 계산 기준. 불러올 때마다 새로 잡는다

// FR-WATCH-03.8 찜 해제 상태
const confirmOpen = ref(false)
const pendingItem = ref(null) // 확인 창이 묻고 있는 카드의 찜
const busyIds = ref({}) // watchId → true. 해제 요청 중인 카드
const unwatchErrors = ref({}) // watchId → 실패 문구
const goneNotice = ref(false) // 메모 저장 중 찜이 이미 해제된 걸 알게 됐을 때 목록 위에 남기는 안내

const UNWATCH_FAILED = '찜을 해제하지 못했습니다'

// FR-MYPAGE-01.14 보드 (체크리스트 막대). 실패하면 null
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

// 상태 탭. key는 응답 counts의 키, status는 요청 값 (WATCH.md 정한 것 31 · 33번)
const isGaveUp = (item) => item.gaveUpAt !== null && item.gaveUpAt !== undefined
const STATUS_TABS = [
  { key: 'all', label: '전체', status: undefined },
  { key: 'active', label: '진행 중', status: 'ACTIVE' },
  { key: 'closed', label: '마감 지남', status: 'CLOSED' },
  { key: 'stopped', label: '포기 · 취소', status: 'STOPPED' },
]
// 드롭다운 「종류」 (FR-WATCH-03.10 4번 → FR-MYPAGE-01.22 6번). 「전체」 값은 ALL, 요청에는 type을 넣지 않는다
const ALL = 'ALL'
const TYPE_OPTIONS = [
  { value: ALL, label: '전체' },
  { value: 'BID', label: '공고' },
  { value: 'PRE_SPEC', label: '사전규격' },
]
// 드롭다운 「단계」 (FR-MYPAGE-01.22 6번)
const STAGE_OPTIONS = [
  { value: ALL, label: '전체' },
  { value: 'PRE_SPEC', label: '사전규격' },
  { value: 'NOTICE', label: '공고' },
  { value: 'PREP', label: '준비' },
  { value: 'BID', label: '투찰' },
  { value: 'RESULT', label: '결과' },
]
const statusTab = computed(
  () => STATUS_TABS.find((tab) => tab.status === statusParam.value)?.key ?? 'all',
)
const hasFilter = computed(() => Boolean(statusParam.value || typeParam.value || stageParam.value))
// 제목 옆 건수: 고른 종류의 전체 찜 수(counts.all). counts가 없으면 거르지 않았을 때만 totalCount
const headCount = computed(() => {
  if (counts.value) return counts.value.all
  return hasFilter.value ? null : totalCount.value
})
// 거른 결과가 비었을 때의 문구. 상태를 골랐으면 상태, 종류만 골랐으면 종류
const filteredEmptyText = computed(() => {
  if (stageParam.value) return '이 단계의 찜한 공고가 없습니다'
  return statusParam.value ? '이 상태의 찜이 없습니다' : '이 종류의 찜이 없습니다'
})

function chooseStatus(tab) {
  if (tab.status === statusParam.value) return
  router.push({ name: 'watches', query: listQuery({ status: tab.status }) })
}

const typeValue = computed(() => typeParam.value ?? ALL)
const stageValue = computed(() => stageParam.value ?? ALL)

function chooseType(value) {
  const type = value === ALL ? undefined : value
  if (type === typeParam.value) return
  router.push({ name: 'watches', query: listQuery({ type }) })
}

function chooseStage(value) {
  const stage = value === ALL ? undefined : value
  if (stage === stageParam.value) return
  router.push({ name: 'watches', query: listQuery({ stage }) })
}

// 지금 조건. 주소가 바뀌면(쪽 · 탭 · 종류 · 단계) 다시 부른다. 단계를 골랐으면 1쪽 size=100으로 받아 화면에서 거른다
function reload() {
  const filter = { status: statusParam.value, type: typeParam.value }
  if (stageParam.value) load(1, { ...filter, size: STAGE_FETCH_SIZE })
  else load(currentPage.value, filter)
}

watch(
  () => [currentPage.value, statusParam.value, typeParam.value, stageParam.value],
  () => {
    if (route.name !== 'watches') return // 다른 화면으로 떠나는 중
    now.value = new Date()
    goneNotice.value = false
    reload()
  },
  { immediate: true },
)

const ready = computed(() => !loading.value && !error.value && page.value !== null)
// 찜이 하나도 없음 (거르지 않았을 때만). 거른 결과가 빈 것은 탭을 두고 목록 자리에 문구를 보인다
const isEmpty = computed(() => ready.value && !hasFilter.value && totalCount.value === 0)
// 단계를 고르면 쪽 넘김은 없다 (한 번에 받은 100건을 화면에서 거른다)
const showPagination = computed(
  () => ready.value && !stageParam.value && items.value.length > 0 && totalCount.value > size.value,
)
// 단계 거르기: 받은 건 중 그 단계만. 받은 전체 건수가 100을 넘을 때만 안내한다
const shownItems = computed(() =>
  stageParam.value ? items.value.filter((item) => item.stage === stageParam.value) : items.value,
)
const showStageLimitNote = computed(
  () => ready.value && Boolean(stageParam.value) && totalCount.value > STAGE_FETCH_SIZE,
)

// 탭 줄: 한 번 그린 뒤에는 다시 부르는 동안 · 오류일 때도 둔다 (탭을 누를 때마다 서버를 다시 부르므로).
// 주소에 거르기가 있으면 처음부터 둔다. 찜이 하나도 없으면(isEmpty) 두지 않는다
const filtersSeen = ref(false)
watch(ready, (value) => {
  if (value && !isEmpty.value) filtersSeen.value = true
})
const showFilters = computed(
  () => !isEmpty.value && (ready.value || hasFilter.value || filtersSeen.value),
)

// 쪽 초과(빈 목록인데 건수가 있음)이면 마지막 쪽으로 맞춘다. 기록을 쌓지 않는다(replace).
watch(ready, (value) => {
  if (!value || route.name !== 'watches') return
  if (stageParam.value || items.value.length > 0 || !(totalCount.value > 0)) return
  router.replace({
    name: 'watches',
    query: listQuery({ page: Math.ceil(totalCount.value / size.value) }),
  })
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
    reload()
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
  reload()
}

function goPage(next) {
  router.push({ name: 'watches', query: listQuery({ page: next }) })
}
</script>

<template>
  <div class="watch-list">
    <!-- FR-MYPAGE-01.8 (확정 시안 C2): 굵은 윗선 + 줄 목록.
         FR-MYPAGE-01.12 (디자이너 검수): 제목 옆에 건수만 연한 회색 얇은 글자, 아래 「찜한 공고 n건」 줄은 없다 -->
    <div class="watch-list__head">
      <div class="d-flex align-baseline">
        <h1 class="watch-list__title">찜한 공고</h1>
        <span
          v-if="ready && Number.isFinite(headCount)"
          class="watch-list__count ui-num"
          data-testid="watch-count"
          >{{ headCount.toLocaleString('ko-KR') }}<span class="d-sr-only">건</span></span
        >
      </div>
      <!-- FR-MYPAGE-01.22 5번: 머리 오른쪽 끝. 다시 부르는 동안에도 남긴다 -->
      <router-link
        v-if="showFilters"
        to="/plans"
        class="watch-list__board"
        data-testid="watch-board-link"
        >보드에서 보기 →</router-link
      >
    </div>

    <p v-if="goneNotice" role="status" class="text-body-2 mb-4">찜이 해제된 공고입니다</p>

    <PreSpecLinkedBanner v-if="ready && !isEmpty" :items="items" />
    <!-- FR-MYPAGE-01.14 상태 탭 · FR-WATCH-03.10 종류 칩(탭 줄 오른쪽, 360px은 탭 아래 줄).
         다시 부르는 동안 · 오류일 때도 남겨 두어 깜빡이지 않고 조건을 바꿀 수 있다 -->
    <div v-if="showFilters" class="watch-list__filters" data-testid="watch-filters">
      <div class="watch-list__tabs" role="group" aria-label="상태로 거르기">
        <button
          v-for="tab in STATUS_TABS"
          :key="tab.key"
          type="button"
          class="watch-list__tab"
          :class="{ 'watch-list__tab--on': statusTab === tab.key }"
          :aria-pressed="statusTab === tab.key ? 'true' : 'false'"
          :data-testid="`watch-tab-${tab.key}`"
          @click="chooseStatus(tab)"
        >
          {{ tab.label }}
          <span v-if="counts" class="ui-num">{{ counts[tab.key].toLocaleString('ko-KR') }}</span>
        </button>
      </div>
      <!-- FR-MYPAGE-01.22 6번: 종류 · 단계 드롭다운(UiSelect 테두리형). 360은 칩 줄 아래에서 반씩 나눈다 -->
      <div class="watch-list__selects">
        <UiSelect
          class="watch-list__select"
          variant="outlined"
          label="종류"
          field-label="종류"
          :model-value="typeValue"
          :options="TYPE_OPTIONS"
          data-testid="watch-kind-select"
          @update:model-value="chooseType"
        />
        <UiSelect
          class="watch-list__select"
          variant="outlined"
          label="단계"
          field-label="단계"
          :model-value="stageValue"
          :options="STAGE_OPTIONS"
          data-testid="watch-stage-select"
          @update:model-value="chooseStage"
        />
      </div>
    </div>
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
      <p v-if="showStageLimitNote" class="watch-list__note" data-testid="watch-stage-limit-note">
        앞 100건 안에서 거른 결과입니다
      </p>
      <div class="watch-list__rows">
        <p
          v-if="!shownItems.length"
          class="watch-list__note watch-list__empty py-6 text-center"
          data-testid="watch-filtered-empty"
        >
          {{ filteredEmptyText }}
        </p>
        <div v-for="item in shownItems" :key="item.watchId">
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
.watch-list__head {
  display: flex;
  flex-wrap: wrap;
  align-items: baseline;
  justify-content: space-between;
  gap: 4px 16px;
  margin-bottom: 16px;
}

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

/* FR-MYPAGE-01.22 2열 카드(사이 20). 360(폭 600 미만)은 1열 */
.watch-list__rows {
  display: grid;
  grid-template-columns: repeat(2, minmax(0, 1fr));
  gap: 20px;
  /* 카드 그림자가 잘리지 않게 */
  padding: 4px 2px 8px;
}

.watch-list__rows > div {
  min-width: 0;
}

.watch-list__empty {
  grid-column: 1 / -1;
}

@media (max-width: 599.98px) {
  .watch-list__rows {
    grid-template-columns: minmax(0, 1fr);
  }
}

/* 상태 탭 줄: 탭 왼쪽 · 종류 칩 오른쪽. 600 미만은 칩이 탭 아래 줄로 (FR-WATCH-03.10) */
.watch-list__filters {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  justify-content: space-between;
  gap: 10px 16px;
  margin-bottom: 20px;
}

/* 시안 「상태 고르기」: 고른 것은 검정 바탕 흰 글자, 나머지는 회색 바탕 */
.watch-list__tabs {
  display: flex;
  flex-wrap: wrap;
  gap: 10px;
}

/* 종류 · 단계 드롭다운: 오른쪽 끝에 붙인다. 360은 칩 줄 아래에서 두 개가 반씩 */
.watch-list__selects {
  display: flex;
  gap: 10px;
  margin-left: auto;
}

@media (max-width: 599.98px) {
  .watch-list__selects {
    flex: 1 0 100%;
    margin-left: 0;
  }

  .watch-list__select {
    --ui-select-w: 100%;
    flex: 1 1 0;
    min-width: 0;
  }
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

.watch-list__board {
  color: var(--accent-deep);
  font-size: var(--fs-meta);
  font-weight: 700;
  text-decoration: none;
}

.watch-list__board:hover,
.watch-list__board:focus-visible {
  text-decoration: underline;
}

.watch-list__note {
  margin-bottom: 8px;
  color: var(--sub);
  font-size: var(--fs-meta);
}
</style>
