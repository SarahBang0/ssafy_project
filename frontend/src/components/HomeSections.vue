<script setup>
import { computed, nextTick, reactive, ref, watch } from 'vue'

import BidCard from '@/components/BidCard.vue'
import BidCardSkeleton from '@/components/BidCardSkeleton.vue'
import BidRow from '@/components/BidRow.vue'
import RetryNotice from '@/components/RetryNotice.vue'
import HomeTodayFields from '@/components/home/HomeTodayFields.vue'
import UiCardRail from '@/components/ui/UiCardRail.vue'
import UiMoreLink from '@/components/ui/UiMoreLink.vue'
import WatchLoginDialog from '@/components/watch/WatchLoginDialog.vue'
import { useChangedBids } from '@/composables/useChangedBids'
import { useWatchToggle } from '@/composables/useWatchToggle'
import { watchFailureMessage } from '@/utils/watchMessage'

// FR-BID-01.10 홈 두 구역: 마감 임박·오늘 올라온 공고. API 연결·조립은 01.11.
// FR-BID-01.14 (디자인 시안 v2 F1 377:10612 · 377:10715): 왼쪽 정렬 머리(영문 작은 제목 + 큰 제목), 오늘 올라온 공고는 줄 목록(BidRow)이다.
// 시안 왼쪽의 분야 탭은 서버가 분야별 건수를 주지 않아 만들지 않는다.
// FR-BID-01.20 A6 · A8: 마감 임박은 ‹ › 버튼 없이 가로로 넘기는 카드 줄(UiCardRail: 5초 자동 넘김 · 스크롤 스냅 · 작은 막대)이고,
// FR-BID-01.27: 1200 이상 · 4건 이상이면 줄이 화면 끝까지 이어지며 양옆에 앞 · 다음 카드(꾸밈)와 가장자리 그라데이션이 보인다(loop),
// 오늘 올라온 공고는 두 홈 모두 3줄 + 아래 「전체 공고 보기 →」 한 번 더다.
// FR-BID-01.33 (배포 검수 3~10 · 27): 마감 임박 소제목 · 오늘 안내 문구 · 아래 「전체 공고 보기」를 없앤다(기준 시각은 히어로 알약).
// 오늘 구역은 분야 카드(HomeTodayFields: 건수 많은 중분류 3개 · 그 분야 최신 4줄, 분야가 없으면 오늘 3줄)이고,
// BUG-1349: 분야 카드는 분류 목록 · 검색 API 대신 홈 응답 today.fields(오늘 건수 · 오늘 최신 items)를 그대로 쓰고, 분야가 없으면 오늘 3줄이다.
// 「전체 공고 보기 →」는 제목과 한 줄 · 고른 분야 검색으로 간다. 목록 뒤에만 흰 판(위아래 경계 그라데이션)을 깐다.
// 하트(toggle-watch)는 FR-WATCH-01.7: 이 컴포넌트가 두 구역 카드의 찜 상태·로그인 안내·실패 문구를 함께 가진다.
const props = defineProps({
  // 07 홈 응답 data. 불러오기 전·실패면 null.
  data: { type: Object, default: null },
  status: {
    type: String,
    required: true,
    validator: (value) => ['loading', 'error', 'ready'].includes(value),
  },
  // 다시 부르는 중인가. true면 「다시 시도」 버튼이 모두 막힌다.
  retrying: { type: Boolean, default: false },
})

const emit = defineEmits(['retry'])

const MAX_CARDS = 6 // 마감 임박은 최대 6장 (BID.md 정한 것 8번)
const CLOSING_SKELETON_COUNT = 3
const TODAY_ROWS = 3 // FR-BID-01.20 A8: 오늘 올라온 공고는 두 홈 모두 3줄 (불러오는 중도 3줄)

// 자료가 없는 ready는 로딩처럼 보인다.
const view = computed(() => {
  if (props.status === 'error') return 'error'
  return props.status === 'ready' && props.data ? 'ready' : 'loading'
})

const closingItems = computed(() => (props.data?.closingSoon?.items ?? []).slice(0, MAX_CARDS))
const todayItems = computed(() => (props.data?.today?.items ?? []).slice(0, TODAY_ROWS))
// 오늘 구역 분야 카드에서 고른 분야와 그 줄 (FR-BID-01.33 5번)
const field = ref({ category: null, items: [] })
// FR-BID-05 「변경됨」 배지: 두 구역 카드를 합쳐 한 번 묻는다
const changedBids = useChangedBids(() => [
  ...closingItems.value,
  ...todayItems.value,
  ...field.value.items,
])
const todayTitle = computed(() =>
  view.value === 'ready'
    ? `오늘 올라온 공고 · ${props.data.today.totalCount}건`
    : '오늘 올라온 공고',
)

// 하트. 같은 공고가 두 구역에 있으면 찜 상태는 같이 바뀌지만 실패 문구는 누른 구역의 카드에만 둔다.
const watchToggle = useWatchToggle('bid')
// 로그인 안내 창은 처음 필요할 때 그린다. v-dialog는 그려져 있는 동안 라우터 이동을 한 틱 늦추기 때문이다.
const loginMounted = ref(false)
const loginOpen = ref(false)
async function openLogin() {
  loginMounted.value = true
  await nextTick() // 닫힌 채로 그려진 뒤 열어야 창이 열기 전 포커스(하트)를 기억한다
  loginOpen.value = true
}
// 공고번호 → { section, text } (공고마다 하나)
const failures = reactive({})

async function onToggleWatch(bid, section) {
  const no = bid.bidNoticeNo
  delete failures[no] // 다시 누르면 문구를 지운다
  const result = await watchToggle.toggle(no, bid.watched)
  if (result === 'login-required') {
    await openLogin()
    return
  }
  const text = watchFailureMessage(result)
  if (text) failures[no] = { section, text }
}

const failureOf = (bid, section) =>
  failures[bid.bidNoticeNo]?.section === section ? failures[bid.bidNoticeNo].text : null

// 데이터가 바뀌면 카드 줄을 처음부터 다시 그리고(첫 카드 · 5초 세기 처음부터), 서버 값이 새로 왔으니 하트·문구도 비운다.
const railKey = ref(0)
watch(
  () => props.data,
  () => {
    railKey.value += 1
    watchToggle.reset()
    for (const no of Object.keys(failures)) delete failures[no]
  },
)
</script>

<template>
  <div class="home-sections">
    <!-- 로딩: 읽기 프로그램에는 한 번만 알리고, 스켈레톤은 감춘다 -->
    <div v-if="view === 'loading'" role="status">
      <span class="d-sr-only">공고를 불러오는 중입니다</span>
    </div>

    <section
      class="home-sections__closing home-sections__band home-snap"
      data-snap-label="마감 임박"
    >
      <div class="home-sections__head">
        <div class="home-sections__heading">
          <p class="home-sections__eyebrow" aria-hidden="true">CLOSING SOON</p>
          <h2 class="home-sections__title">마감 임박 · D-3</h2>
        </div>
      </div>

      <v-row v-if="view === 'loading'" aria-hidden="true">
        <v-col v-for="n in CLOSING_SKELETON_COUNT" :key="n" cols="12" md="4">
          <BidCardSkeleton />
        </v-col>
      </v-row>

      <!-- 알림(role="alert")은 첫 구역만. 두 구역이 함께 실패해도 읽기 프로그램은 한 번만 읽는다 -->
      <RetryNotice v-else-if="view === 'error'" :retrying="retrying" @retry="emit('retry')" />

      <p v-else-if="closingItems.length === 0" class="home-sections__empty">
        3일 안에 마감되는 공고가 없습니다
      </p>

      <UiCardRail
        v-else
        :key="railKey"
        label="마감 임박 공고"
        dots-label="마감 임박 카드 위치"
        :count="closingItems.length"
        loop
        class="home-sections__rail home-sections__board"
        data-testid="closing-rail"
      >
        <div v-for="bid in closingItems" :key="bid.bidNoticeNo" class="home-sections__card">
          <BidCard
            :bid="bid"
            :changed="changedBids.has(bid.bidNoticeNo)"
            :watched="watchToggle.isWatched(bid.bidNoticeNo, bid.watched)"
            :watch-busy="watchToggle.isPending(bid.bidNoticeNo)"
            :watch-message="failureOf(bid, 'closing')"
            @toggle-watch="onToggleWatch(bid, 'closing')"
          />
        </div>
        <!-- FR-BID-01.27 양옆 · 이어 보이는 꾸밈 카드 (카드 줄이 aria-hidden · inert로 감싼다) -->
        <template #clone="{ index }">
          <div class="home-sections__card">
            <BidCard
              :bid="closingItems[index]"
              :changed="changedBids.has(closingItems[index].bidNoticeNo)"
              :watched="
                watchToggle.isWatched(closingItems[index].bidNoticeNo, closingItems[index].watched)
              "
              decorative
            />
          </div>
        </template>
      </UiCardRail>
    </section>

    <!-- FR-BID-01.20 A3: 두 홈 모두 다른 구역처럼 한 화면 높이 · 멈춤(home-snap) -->
    <section
      class="home-sections__today home-sections__band home-snap"
      data-snap-label="오늘 올라온 공고"
      data-testid="home-today"
    >
      <div class="home-sections__head">
        <div class="home-sections__heading">
          <p class="home-sections__eyebrow" aria-hidden="true">TODAY</p>
          <h2 class="home-sections__title">{{ todayTitle }}</h2>
        </div>
        <!-- FR-BID-01.36 H3: 「… →」 링크 효과(G5) -->
        <UiMoreLink to="/bids" class="home-sections__all" data-testid="today-all"
          >전체 공고 보기</UiMoreLink
        >
      </div>

      <div v-if="view === 'loading'" class="home-sections__list" aria-hidden="true">
        <v-skeleton-loader
          v-for="n in TODAY_ROWS"
          :key="n"
          boilerplate
          type="list-item-two-line"
          color="transparent"
          class="bid-card-skeleton home-sections__row-skeleton"
        />
      </div>

      <RetryNotice
        v-else-if="view === 'error'"
        :retrying="retrying"
        :announce="false"
        @retry="emit('retry')"
      />

      <HomeTodayFields
        v-else
        :fields="data?.today?.fields ?? []"
        class="home-sections__board"
        @change="field = $event"
      >
        <template #rows="{ items }">
          <BidRow
            v-for="bid in items"
            :key="bid.bidNoticeNo"
            :bid="bid"
            :changed="changedBids.has(bid.bidNoticeNo)"
            :watched="watchToggle.isWatched(bid.bidNoticeNo, bid.watched)"
            :watch-busy="watchToggle.isPending(bid.bidNoticeNo)"
            :watch-message="failureOf(bid, 'today')"
            @toggle-watch="onToggleWatch(bid, 'today')"
          />
        </template>
        <template #fallback>
          <p v-if="todayItems.length === 0" class="home-sections__empty">
            오늘 올라온 공고가 아직 없습니다
          </p>
          <div v-else class="home-sections__list">
            <BidRow
              v-for="bid in todayItems"
              :key="bid.bidNoticeNo"
              :bid="bid"
              :changed="changedBids.has(bid.bidNoticeNo)"
              :watched="watchToggle.isWatched(bid.bidNoticeNo, bid.watched)"
              :watch-busy="watchToggle.isPending(bid.bidNoticeNo)"
              :watch-message="failureOf(bid, 'today')"
              @toggle-watch="onToggleWatch(bid, 'today')"
            />
          </div>
        </template>
      </HomeTodayFields>
    </section>

    <WatchLoginDialog v-if="loginMounted" v-model="loginOpen" />
  </div>
</template>

<style scoped>
.home-sections {
  min-width: 0;
}

.home-sections__band {
  position: relative;
  /* 흰 판(::before, z-index −1)이 사이트 배경 위 · 구역 내용 아래에 오게 */
  isolation: isolate;
  padding: 120px var(--page-pad);
  /* 화면 폭 흰 판(100vw)이 스크롤 막대가 폭을 차지하는 화면에서 가로 스크롤을 만들지 않게 */
  overflow-x: clip;
}

/* FR-BID-01.33 7번(배포 검수 27): 목록 뒤에만 흰 판. 화면 폭 끝까지, 위아래 경계는 배경으로 녹인다 */
.home-sections__board {
  position: relative;
}

.home-sections__board::before {
  content: '';
  position: absolute;
  inset: -56px calc(50% - 50vw);
  z-index: -1;
  background: linear-gradient(
    to bottom,
    var(--board-white-0),
    var(--board-white) 56px,
    var(--board-white) calc(100% - 56px),
    var(--board-white-0)
  );
  pointer-events: none;
}

/* FR-BID-01.32 4(배포 검수 26): 구역마다 깐 바탕(모서리 빛 · 흰 70% 띠)을 걷어 사이트 배경 한 장이 구역 경계에서 잘리지 않고 이어진다.
   FR-BID-01.27의 마감 임박 가로 넘침 막기(overflow-x: clip)는 위 .home-sections__band가 두 구역 모두에 준다 */

.home-sections__head {
  display: flex;
  /* FR-BID-01.33 4번: 제목과 「전체 공고 보기 →」는 모든 폭에서 한 줄(양 끝). 좁으면 제목 안에서 줄을 바꾼다 */
  flex-wrap: nowrap;
  align-items: flex-end;
  justify-content: space-between;
  gap: 16px 24px;
  margin-bottom: 48px;
}

.home-sections__heading {
  min-width: 0;
}

.home-sections__eyebrow {
  margin-bottom: 12px;
  color: var(--accent-strong);
  /* FR-BID-01.33 2 · 4번(배포 검수 5 · 6): 2px 키움 */
  font-size: calc(var(--fs-small) + 2px);
  font-weight: 700;
  letter-spacing: 0.04em;
}

.home-sections__title {
  color: var(--ink);
  font-size: var(--fs-display);
  font-weight: 700;
  line-height: 1.24;
  word-break: keep-all;
  overflow-wrap: anywhere;
}

/* 마감 임박 카드: 시안 F1 흰 카드 · 그림자 · 테두리 없음. 줄 폭 · 넘김은 UiCardRail이 정한다 (FR-BID-01.20 A6)
   FR-BID-01.27: 높이는 내용만큼(고정 없음), 한 줄 카드는 가장 긴 카드 높이로 같고 금액 · 마감은 카드 아래에 붙는다 */
.home-sections__card :deep(.bid-card) {
  display: flex;
  flex-direction: column;
  height: 100%;
  padding: 30px !important;
  border: 0;
  border-radius: var(--radius-md);
  background: var(--white);
  box-shadow: var(--shadow-card);
}

.home-sections__card :deep(.bid-card > .v-divider) {
  margin-top: auto !important;
}

/* 가장 긴 카드도 구분선 위 간격(12px)은 남긴다 */
.home-sections__card :deep(.bid-card > :has(+ .v-divider)) {
  margin-bottom: 12px;
}

.home-sections__all {
  font-size: var(--fs-small);
  white-space: nowrap;
}

.home-sections__list {
  border-top: 1px solid var(--line);
}

.home-sections__row-skeleton {
  border-bottom: 1px solid var(--line);
}

.home-sections__empty {
  padding: 32px 0;
  color: var(--sub);
  font-size: var(--fs-body);
  text-align: center;
}

@media (max-width: 1439.98px) {
  /* 1150×800에서 오늘 구역(제목 ~ 3번째 줄 + 아래 링크)이 한 화면(727)을 넘지 않게 */
  .home-sections__band {
    padding-block: 72px;
  }
}

@media (max-width: 599.98px) {
  .home-sections__band {
    padding-block: 56px;
  }

  .home-sections__head {
    margin-bottom: 28px;
  }

  .home-sections__card :deep(.bid-card) {
    padding: 20px !important;
  }
}
</style>
