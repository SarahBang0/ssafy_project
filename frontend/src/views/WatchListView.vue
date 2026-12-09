<script setup>
import { computed, ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'

import BidCardSkeleton from '@/components/BidCardSkeleton.vue'
import ConfirmDialog from '@/components/ConfirmDialog.vue'
import ListPagination from '@/components/ListPagination.vue'
import RetryNotice from '@/components/RetryNotice.vue'
import PreSpecLinkedBanner from '@/components/watch/PreSpecLinkedBanner.vue'
import UiButton from '@/components/ui/UiButton.vue'
import WatchCard from '@/components/watch/WatchCard.vue'
import { undoGiveUp } from '@/api/plans'
import { unwatchBid, unwatchPreSpec } from '@/api/watches'
import { useChangedBids } from '@/composables/useChangedBids'
import { useWatchList } from '@/composables/useWatchList'
import { useSectionCollectedAt } from '@/composables/useSectionCollectedAt'
import { undoGiveUpFailureMessage } from '@/utils/watchMessage'

// 찜 목록 화면 (FR-WATCH-03.5 제목, FR-WATCH-03.7 목록). 주소(route.query.page)가 유일한 출처다.
// 쪽이 바뀌면 useWatchList.load로 다시 부르고, 쪽 이동은 router.push로 주소만 바꾼다.
// FR-PLAN-01.12 카드 왼쪽 아래: 포기한 카드는 「포기 되돌리기」(undoGiveUp, 성공하면 그 카드만 갱신), 아닌 카드는 「보드에서 보기」(/plans).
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
      <div class="watch-list__rows">
        <div v-for="item in items" :key="item.watchId">
          <WatchCard
            :item="item"
            :now="now"
            :changed="item.targetType === 'BID' && changedBids.has(item.bid?.bidNoticeNo)"
            :busy="Boolean(busyIds[item.watchId])"
            :unwatch-error="unwatchErrors[item.watchId] ?? ''"
            @unwatch="askUnwatch"
            @memo-saved="onMemoSaved(item, $event)"
            @watch-gone="onWatchGone"
          >
            <template #actions>
              <template v-if="item.gaveUpAt !== null && item.gaveUpAt !== undefined">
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
              <!-- 보조 버튼, 위 글자 줄과 왼쪽 선이 맞다 (FR-MYPAGE-01.12) -->
              <UiButton v-else small to="/plans">보드에서 보기</UiButton>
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
</style>
