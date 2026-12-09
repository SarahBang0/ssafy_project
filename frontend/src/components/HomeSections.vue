<script setup>
import { computed, nextTick, reactive, ref, watch } from 'vue'

import BidCard from '@/components/BidCard.vue'
import BidCardSkeleton from '@/components/BidCardSkeleton.vue'
import BidRow from '@/components/BidRow.vue'
import RetryNotice from '@/components/RetryNotice.vue'
import UiDday from '@/components/ui/UiDday.vue'
import WatchLoginDialog from '@/components/watch/WatchLoginDialog.vue'
import { useChangedBids } from '@/composables/useChangedBids'
import { useWatchToggle } from '@/composables/useWatchToggle'
import { formatCollectedAt, formatDeadline } from '@/utils/dateText'
import { formatPrice } from '@/utils/moneyText'
import { watchFailureMessage } from '@/utils/watchMessage'

// FR-BID-01.10 홈 두 구역: 마감 임박(3장씩 넘기기)·오늘 올라온 공고. API 연결·조립은 01.11.
// FR-BID-01.14 (디자인 시안 v2 F1 377:10612 · 377:10715): 왼쪽 정렬 머리(영문 작은 제목 + 큰 제목), 마감 임박은 ←→ 버튼이 머리 오른쪽·진행 막대가 카드 아래,
// 오늘 올라온 공고는 줄 목록(BidRow)이다. 시안 왼쪽의 분야 탭은 서버가 분야별 건수를 주지 않아 만들지 않는다.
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
  // FR-BID-01.19 로그인 메인인가: 오늘 올라온 공고는 3개 · 불러오는 중 3줄, 구역은 내용 높이 · 멈춤 없음
  member: { type: Boolean, default: false },
})

const emit = defineEmits(['retry'])

const MAX_CARDS = 6 // 구역마다 최대 6장 (BID.md 정한 것 8번)
const PAGE_SIZE = 3 // 마감 임박은 3장씩 넘긴다 (정한 것 28번)
const CLOSING_SKELETON_COUNT = 3
const MEMBER_TODAY_ROWS = 3 // FR-BID-01.19 로그인 메인 오늘 올라온 공고
const todayLimit = computed(() => (props.member ? MEMBER_TODAY_ROWS : MAX_CARDS))

// 자료가 없는 ready는 로딩처럼 보인다.
const view = computed(() => {
  if (props.status === 'error') return 'error'
  return props.status === 'ready' && props.data ? 'ready' : 'loading'
})

const closingItems = computed(() => (props.data?.closingSoon?.items ?? []).slice(0, MAX_CARDS))
const todayItems = computed(() => (props.data?.today?.items ?? []).slice(0, todayLimit.value))
// FR-BID-05 「변경됨」 배지: 두 구역 카드를 합쳐 한 번 묻는다
const changedBids = useChangedBids(() => [...closingItems.value, ...todayItems.value])

const closingSubtitle = computed(() => {
  const base = '마감이 가까운 공고부터 보여 드립니다'
  const collected = view.value === 'ready' ? formatCollectedAt(props.data.collectedAt) : null
  return collected ? `${base} · ${collected}` : base
})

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

// 넘기기 (0부터). 데이터가 바뀌면 첫 쪽으로 돌아가고, 서버 값이 새로 왔으니 하트·문구도 비운다.
const page = ref(0)
watch(
  () => props.data,
  () => {
    page.value = 0
    watchToggle.reset()
    for (const no of Object.keys(failures)) delete failures[no]
  },
)

const pageCount = computed(() => Math.ceil(closingItems.value.length / PAGE_SIZE))
const hasPager = computed(() => closingItems.value.length > PAGE_SIZE)
const pageItems = computed(() =>
  closingItems.value.slice(page.value * PAGE_SIZE, (page.value + 1) * PAGE_SIZE),
)
// FR-BID-01.17 (디자이너 검수 2차, 시안 377:10612): 960 이상은 가운데 3장 + 양옆에 살짝 보이는 카드 1장씩.
// 양옆 카드는 꾸밈이다(누를 수 없음, 읽기 프로그램에서 감춤). 앞 쪽의 마지막 · 다음 쪽의 첫 공고를 돌려 보이고, 4건 미만이면 두지 않는다.
// 마지막 쪽의 오른쪽은 늘 첫 공고다 (3의 배수가 아닌 4 · 5건도, PR #1102 리뷰).
const peeks = computed(() => {
  const items = closingItems.value
  const n = items.length
  if (n <= PAGE_SIZE) return null
  const start = page.value * PAGE_SIZE
  const right = start + PAGE_SIZE >= n ? items[0] : items[start + PAGE_SIZE]
  return { left: items[(start - 1 + n) % n], right }
})
const peekPrice = (bid) => formatPrice(bid.estimatedPrice, bid.budgetAmount)
const peekNow = new Date()
const peekDeadline = (bid) => formatDeadline(bid.closeAt, peekNow)
const pad = (n) => String(n).padStart(2, '0')
const pageText = computed(() => `${pad(page.value + 1)} / ${pad(pageCount.value)}`)
const progress = computed(() => ((page.value + 1) / pageCount.value) * 100)
</script>

<template>
  <div class="home-sections">
    <!-- 로딩: 읽기 프로그램에는 한 번만 알리고, 스켈레톤은 감춘다 -->
    <div v-if="view === 'loading'" role="status">
      <span class="d-sr-only">공고를 불러오는 중입니다</span>
    </div>

    <section class="home-sections__closing home-sections__band home-snap">
      <div class="home-sections__head">
        <div class="home-sections__heading">
          <p class="home-sections__eyebrow" aria-hidden="true">CLOSING SOON</p>
          <h2 class="home-sections__title">마감 임박 · D-3 이내</h2>
          <p class="home-sections__sub">{{ closingSubtitle }}</p>
        </div>
        <div
          v-if="view === 'ready' && hasPager"
          class="home-sections__pager d-flex align-center ga-2"
        >
          <span class="home-sections__page">{{ pageText }}</span>
          <v-btn
            icon="mdi-arrow-left"
            aria-label="이전 공고"
            variant="outlined"
            class="home-sections__nav"
            :disabled="page === 0"
            @click="page -= 1"
          />
          <v-btn
            icon="mdi-arrow-right"
            aria-label="다음 공고"
            variant="outlined"
            class="home-sections__nav"
            :disabled="page === pageCount - 1"
            @click="page += 1"
          />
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

      <template v-else>
        <div class="home-sections__rail" data-testid="closing-rail">
          <v-row justify="center" no-gutters class="home-sections__cards">
            <div v-for="bid in pageItems" :key="bid.bidNoticeNo" class="home-sections__card">
              <BidCard
                :bid="bid"
                :changed="changedBids.has(bid.bidNoticeNo)"
                :watched="watchToggle.isWatched(bid.bidNoticeNo, bid.watched)"
                :watch-busy="watchToggle.isPending(bid.bidNoticeNo)"
                :watch-message="failureOf(bid, 'closing')"
                @toggle-watch="onToggleWatch(bid, 'closing')"
              />
            </div>
          </v-row>
          <template v-if="peeks">
            <div
              v-for="side in ['left', 'right']"
              :key="side"
              :class="['home-sections__peek', `home-sections__peek--${side}`]"
              :data-testid="`closing-peek-${side}`"
              aria-hidden="true"
              inert
            >
              <UiDday :close-at="peeks[side].closeAt" :now="peekNow" />
              <p class="home-sections__peek-title">{{ peeks[side].title }}</p>
              <p class="home-sections__peek-agency">{{ peeks[side].demandAgencyName }}</p>
              <p class="home-sections__peek-price">{{ peekPrice(peeks[side]) }}</p>
              <p class="home-sections__peek-agency">{{ peekDeadline(peeks[side]) }}</p>
            </div>
          </template>
          <!-- 양쪽 가장자리: 배경색으로 흐려지는 그라데이션 (카드가 이 사이로 흐르는 느낌) -->
          <span class="home-sections__fade home-sections__fade--left" aria-hidden="true" />
          <span class="home-sections__fade home-sections__fade--right" aria-hidden="true" />
        </div>

        <!-- 진행 막대: 본문 폭 전체 줄 위에 지금 쪽만큼 진하게 -->
        <div v-if="hasPager" class="home-sections__progress" aria-hidden="true">
          <span :style="{ width: `${progress}%` }" />
        </div>
      </template>
    </section>

    <!-- FR-BID-01.19: 로그인 메인에서는 한 화면 높이 · 멈춤(home-snap)을 빼고 내용 높이로 -->
    <section
      class="home-sections__today home-sections__band"
      :class="{ 'home-snap': !member }"
      data-testid="home-today"
    >
      <div class="home-sections__head">
        <div class="home-sections__heading">
          <p class="home-sections__eyebrow" aria-hidden="true">TODAY</p>
          <h2 class="home-sections__title">{{ todayTitle }}</h2>
          <p class="home-sections__sub">오늘 나라장터에 올라온 용역 공고입니다</p>
        </div>
        <router-link to="/bids" class="home-sections__all">전체 공고 보기 →</router-link>
      </div>

      <div v-if="view === 'loading'" class="home-sections__list" aria-hidden="true">
        <v-skeleton-loader
          v-for="n in todayLimit"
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

      <p v-else-if="todayItems.length === 0" class="home-sections__empty">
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
    </section>

    <WatchLoginDialog v-if="loginMounted" v-model="loginOpen" />
  </div>
</template>

<style scoped>
.home-sections {
  min-width: 0;
}

.home-sections__band {
  padding: 120px var(--page-pad);
}

.home-sections__closing {
  background:
    radial-gradient(60% 50% at 0% 0%, var(--accent-soft), transparent 70%),
    radial-gradient(50% 50% at 100% 100%, var(--accent-soft), transparent 70%), var(--page-bg);
}

.home-sections__today {
  background: var(--white);
}

.home-sections__head {
  display: flex;
  flex-wrap: wrap;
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
  font-size: var(--fs-small);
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

.home-sections__sub {
  margin-top: 8px;
  color: var(--sub);
  font-size: var(--fs-small);
  overflow-wrap: anywhere;
}

.home-sections__page {
  margin-right: 8px;
  color: var(--sub);
  font-size: var(--fs-meta);
  font-variant-numeric: tabular-nums;
  white-space: nowrap;
}

.home-sections__nav.v-btn {
  width: var(--ctl-h);
  height: var(--ctl-h);
  border-color: var(--border);
  background: var(--white);
  color: var(--ink);
}

/* 마감 임박 카드: 시안 F1 흰 카드 · 그림자 · 테두리 없음 */
.home-sections__cards :deep(.bid-card) {
  height: 100%;
  padding: 30px !important;
  border: 0;
  border-radius: var(--radius-md);
  background: var(--white);
  box-shadow: var(--shadow-card);
}

/* FR-BID-01.17: 가운데 3장(1920에서 360 × 317, 사이 48) + 양옆 카드 + 가장자리 그라데이션 */
.home-sections__closing {
  overflow-x: clip;
}

.home-sections__rail {
  --closing-gap: 48px;
  --closing-card: calc((100% - 2 * var(--closing-gap)) / 3);
  position: relative;
}

.home-sections__cards {
  flex-wrap: nowrap;
  gap: var(--closing-gap);
}

.home-sections__card {
  flex: 0 0 var(--closing-card);
  min-width: 0;
  min-height: 317px;
}

.home-sections__peek {
  position: absolute;
  top: 0;
  bottom: 0;
  width: var(--closing-card);
  padding: 30px;
  overflow: hidden;
  border-radius: var(--radius-md);
  background: var(--white);
  box-shadow: var(--shadow-card);
  pointer-events: none;
}

.home-sections__peek--left {
  left: calc(-1 * (var(--closing-card) + var(--closing-gap)));
}

.home-sections__peek--right {
  right: calc(-1 * (var(--closing-card) + var(--closing-gap)));
}

.home-sections__peek-title {
  margin-top: 19px;
  color: var(--ink);
  font-size: var(--fs-row-title);
  font-weight: 700;
  line-height: 1.4;
  word-break: keep-all;
}

.home-sections__peek-agency {
  margin-top: 7px;
  color: var(--mute);
  font-size: var(--fs-small);
}

.home-sections__peek-price {
  margin-top: 28px;
  color: var(--ink);
  font-size: var(--fs-price);
  font-weight: 700;
}

/* 화면 끝에서 본문 안쪽 48px까지: 배경색 → 45% 지점 85% → 투명 (시안 377:10708) */
.home-sections__fade {
  position: absolute;
  z-index: 1;
  top: -32px;
  bottom: -32px;
  width: calc(50vw - 50% + var(--closing-gap));
  pointer-events: none;
}

.home-sections__fade--left {
  left: calc(50% - 50vw);
  background: linear-gradient(
    to right,
    var(--page-bg),
    color-mix(in srgb, var(--page-bg) 85%, transparent) 45%,
    transparent
  );
}

.home-sections__fade--right {
  right: calc(50% - 50vw);
  background: linear-gradient(
    to left,
    var(--page-bg),
    color-mix(in srgb, var(--page-bg) 85%, transparent) 45%,
    transparent
  );
}

@media (max-width: 1439.98px) {
  .home-sections__rail {
    --closing-gap: 32px;
  }

  .home-sections__card {
    min-height: 0;
  }
}

/* 960 미만: 한 줄에 한 장씩 쌓고 양옆 카드 · 그라데이션은 없다 */
@media (max-width: 959.98px) {
  .home-sections__cards {
    flex-direction: column;
    gap: 16px;
  }

  .home-sections__card {
    flex-basis: auto;
  }

  .home-sections__peek,
  .home-sections__fade {
    display: none;
  }
}

.home-sections__progress {
  position: relative;
  height: 2px;
  margin-top: 40px;
  background: var(--line);
}

.home-sections__progress span {
  position: absolute;
  inset: 0 auto 0 0;
  background: var(--ink);
  transition: width 0.4s ease;
}

.home-sections__all {
  color: var(--ink);
  font-size: var(--fs-small);
  font-weight: 500;
  text-decoration: none;
  white-space: nowrap;
}

.home-sections__all:hover {
  text-decoration: underline;
}

.home-sections__list {
  border-top: 2px solid var(--ink);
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

@media (prefers-reduced-motion: reduce) {
  .home-sections__progress span {
    transition: none;
  }
}

@media (max-width: 1439.98px) {
  .home-sections__band {
    padding-block: 88px;
  }
}

@media (max-width: 599.98px) {
  .home-sections__band {
    padding-block: 56px;
  }

  .home-sections__head {
    margin-bottom: 28px;
  }

  .home-sections__cards :deep(.bid-card) {
    padding: 20px !important;
  }
}
</style>
