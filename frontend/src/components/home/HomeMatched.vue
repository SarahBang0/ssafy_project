<script setup>
import { computed, nextTick, reactive, ref, watch } from 'vue'

import { getRecommendedBids } from '@/api/recommended'
import BidRow from '@/components/BidRow.vue'
import UiMoreLink from '@/components/ui/UiMoreLink.vue'
import { useWatchToggle } from '@/composables/useWatchToggle'
import { useAuthStore } from '@/stores/auth'
import { endOfKstWeek } from '@/utils/dateText'
import { companyMenuNames } from '@/utils/memberMenu'
import { watchFailureMessage } from '@/utils/watchMessage'

// FR-BID-01.18 로그인 메인 2구역 「우리 회사 맞춤 공고」 (디자이너 검수 2차, 시안 377:10884).
// 맞춤 API 상위 5건(점수 높은 순)을 줄로 보인다. 100점 환산 없이 「n개 일치」(D-74), n은 맞은 조건 칩 개수(L6부터, 아래).
// 시안의 관심 키워드 탭 · 오른쪽 요약 상자는 셀 API가 없어 넣지 않는다.
// 맞춤 공고 · 찜한 공고 목록은 HomeMain이 한 번 불러 넘긴다.
// FR-BID-01.37 L6: 줄은 맞춤 공고 목록과 같은 BidRow(FR-MATCH-02.6 M1: 왼쪽 D-day, 제목 위 「n개 일치 [칩]」, 오른쪽 금액 · 마감 · 하트).
//   「n개 일치」의 n도 맞춤 목록과 같이 맞은 조건 칩 개수다. 하트는 맞춤 목록과 같은 찜 동작이다.
//   「맞춤 조건 바꾸기 →」는 링크 효과(UiMoreLink, G5).
// FR-BID-01.41 3(L3 최종 A안): 숫자 4칸 상자를 한 줄로 붙은 탭 3칸으로 바꿨다 (「오늘 새 공고」 칸은 없앴다).
//   「우리 회사 맞춤」(맞춤 totalCount) · 「이번 주 마감」(맞춤 closingThisWeekCount) · 「찜한 공고」(찜 목록 totalCount, FR-BID-01.51에서 「찜 진행 중」에서 이름이 바뀜). 수를 모르면 「—」.
//   고른 칸에 따라 아래 목록이 바뀐다 (처음은 맞춤, 자동 전환 없음). 이번 주 마감 목록은 그 칸을 처음 고를 때 맞춤 API를 한 번 더 불러
//   KST 일요일 23:59:59까지 마감 · 아직 마감 전인 것만 보인다. 키보드: ←→ 초점 이동(끝에서 처음으로), Enter · Space · 누르기로 고른다.
// FR-BID-01.51(5차 검수 S5): 고른 칸 표시(민트 바탕 · 청록 아래선)는 탭 줄 안의 요소 하나가 그리고, 탭을 바꾸면 그 요소가
//   약 0.25초 미끄러져 옮겨 간다 (탭은 같은 폭 flex 1 1 0이라 번호 × 100% 이동). 목록은 바뀔 때 약 0.2초 페이드. 동작 줄이기면 바로 바뀐다.
const props = defineProps({
  // 'loading' | 'ready' | 'error' (맞춤 공고)
  status: { type: String, required: true },
  items: { type: Array, default: () => [] },
  totalCount: { type: Number, default: null },
  // 맞춤 공고 중 이번 주(KST 일요일 끝까지) 마감 수. null이면 「—」
  closingThisWeekCount: { type: Number, default: null },
  // 찜한 공고 (GET /watches?status=ACTIVE&type=BID). 목록은 items[].bid (BidSummary)
  watchStatus: { type: String, default: 'loading' },
  watchItems: { type: Array, default: () => [] },
  watchTotal: { type: Number, default: null },
  companyName: { type: String, default: null },
  now: { type: Date, default: () => new Date() },
})

// FR-BID-01.19 (시안 377:10797): 상위 4개. 요청은 01.18 그대로 size=5 (카드 묶음이 같은 응답을 쓴다)
const ROWS = 4

const TABS = [
  { key: 'matched', label: '우리 회사 맞춤' },
  { key: 'closing-week', label: '이번 주 마감' },
  { key: 'watching', label: '찜한 공고' },
]

// FR-USER-07.18: 개인 회원이면 제목 「내게 맞는 공고」 · 첫 칸 「내 맞춤」. 회원 종류를 받기 전에는 기업 글자로 자리만 잡고 가린다.
const auth = useAuthStore()
const typePending = computed(() => companyMenuNames(auth).pending)
const personal = computed(
  () => !typePending.value && auth.isLoggedIn && auth.memberType === 'PERSONAL',
)
const titleText = computed(() => (personal.value ? '내게 맞는 공고' : '우리 회사 맞춤 공고'))
const tabLabel = (item) => (item.key === 'matched' && personal.value ? '내 맞춤' : item.label)

const tab = ref('matched')
// 고른 칸 표시 자리: 탭은 같은 폭이라 번호 × 100%(표시 자기 폭 기준)만큼 옮긴다
const indicatorStyle = computed(() => ({
  width: `${100 / TABS.length}%`,
  transform: `translateX(${TABS.findIndex((item) => item.key === tab.value) * 100}%)`,
}))
const tabRefs = ref([])

// 이번 주 마감 목록: idle(아직 안 고름) | loading | ready | error
const closing = reactive({ status: 'idle', items: [] })

async function loadClosing() {
  closing.status = 'loading'
  try {
    const page = await getRecommendedBids({ sort: 'closeAt', page: 1, size: ROWS })
    const end = endOfKstWeek(props.now).getTime()
    const start = props.now.getTime()
    closing.items = (Array.isArray(page?.items) ? page.items : []).filter((bid) => {
      const close = bid.closeAt ? new Date(bid.closeAt).getTime() : NaN
      return close >= start && close <= end
    })
    closing.status = 'ready'
  } catch {
    closing.items = []
    closing.status = 'error'
  }
}

function select(key) {
  tab.value = key
  if (key === 'closing-week' && (closing.status === 'idle' || closing.status === 'error')) {
    loadClosing()
  }
}

// ←→: 초점만 옮긴다 (끝에서 처음으로 돈다). 고르는 것은 Enter · Space · 누르기 (버튼 기본 동작)
async function onTabKeydown(event, index) {
  const step = { ArrowRight: 1, ArrowLeft: -1 }[event.key]
  if (!step) return
  event.preventDefault()
  const next = (index + step + TABS.length) % TABS.length
  await nextTick()
  tabRefs.value[next]?.focus()
}

const counts = computed(() => ({
  matched: props.totalCount,
  'closing-week': props.closingThisWeekCount,
  watching: props.watchTotal,
}))

const countText = (key) =>
  Number.isFinite(counts.value[key]) ? counts.value[key].toLocaleString('ko-KR') : null

// 고른 칸의 목록 · 상태 · 안내 문구
const panel = computed(() => {
  if (tab.value === 'closing-week') {
    return {
      status: closing.status === 'idle' ? 'loading' : closing.status,
      rows: closing.items.slice(0, ROWS),
      loading: '이번 주 마감 공고를 불러오는 중입니다',
      error: '이번 주 마감 공고를 불러오지 못했습니다.',
      empty: '이번 주에 마감하는 맞춤 공고가 없습니다.',
    }
  }
  if (tab.value === 'watching') {
    return {
      status: props.watchStatus,
      rows: props.watchItems.slice(0, ROWS),
      loading: '찜한 공고를 불러오는 중입니다',
      error: '찜한 공고를 불러오지 못했습니다.',
      empty: '진행 중인 찜한 공고가 없습니다.',
    }
  }
  return {
    status: props.status,
    rows: props.items.slice(0, ROWS),
    loading: '맞춤 공고를 불러오는 중입니다',
    error: '맞춤 공고를 불러오지 못했습니다.',
    empty: '아직 맞춤 공고가 없습니다.',
  }
})

// 하트 (FR-WATCH-01.7, 맞춤 목록과 같다). 목록이 새로 오면 덮어쓴 값과 문구를 비운다.
// 로그인 메인이라 'login-required'(세션 만료)는 문구 없이 둔다 (요청 쪽이 로그인 화면으로 보낸다).
const watchToggle = useWatchToggle('bid')
const failures = reactive({})

async function onToggleWatch(bid) {
  const no = bid.bidNoticeNo
  delete failures[no]
  // 찜한 공고 줄은 하트가 켜진 채다 (찜 목록 응답이면 watched가 없어도 찜한 공고)
  const serverWatched = tab.value === 'watching' ? (bid.watched ?? true) : bid.watched
  const text = watchFailureMessage(await watchToggle.toggle(no, serverWatched))
  if (text) failures[no] = text
}

const isWatched = (bid) =>
  watchToggle.isWatched(
    bid.bidNoticeNo,
    tab.value === 'watching' ? (bid.watched ?? true) : bid.watched,
  )

watch(
  () => [props.items, props.watchItems],
  () => {
    watchToggle.reset()
    for (const no of Object.keys(failures)) delete failures[no]
  },
)
</script>

<template>
  <section
    class="home-matched"
    aria-labelledby="home-matched-title"
    data-testid="home-matched"
    data-home-section="맞춤 공고"
  >
    <div>
      <div class="home-matched__head">
        <div>
          <p v-if="companyName" class="home-matched__eyebrow">FOR {{ companyName }}</p>
          <h2
            id="home-matched-title"
            class="home-matched__title"
            :class="{ 'home-matched__pending': typePending }"
            data-testid="home-matched-title"
          >
            {{ titleText }}
          </h2>
        </div>
        <UiMoreLink to="/company/conditions" class="home-matched__more"
          >맞춤 조건 바꾸기</UiMoreLink
        >
      </div>

      <div class="home-matched__tabs" role="tablist" aria-label="공고 보기">
        <span
          class="home-matched__indicator"
          :style="indicatorStyle"
          aria-hidden="true"
          data-testid="home-tab-indicator"
        ></span>
        <button
          v-for="(item, index) in TABS"
          :id="`home-matched-tab-${item.key}`"
          :key="item.key"
          ref="tabRefs"
          type="button"
          role="tab"
          class="home-matched__tab"
          :class="{ 'home-matched__tab--on': tab === item.key }"
          :aria-selected="tab === item.key ? 'true' : 'false'"
          aria-controls="home-matched-panel"
          :tabindex="tab === item.key ? 0 : -1"
          :data-testid="`home-tab-${item.key}`"
          @click="select(item.key)"
          @keydown="onTabKeydown($event, index)"
        >
          <span
            class="home-matched__tab-name"
            :class="{ 'home-matched__pending': typePending && item.key === 'matched' }"
            >{{ tabLabel(item) }}</span
          >
          <span class="home-matched__tab-count">
            <template v-if="countText(item.key) !== null"
              ><span class="home-matched__tab-num ui-num">{{ countText(item.key) }}</span
              ><span class="home-matched__tab-unit">건</span></template
            >
            <span v-else class="home-matched__tab-num" aria-label="알 수 없음">—</span>
          </span>
        </button>
      </div>

      <div
        id="home-matched-panel"
        class="home-matched__panel"
        role="tabpanel"
        :aria-labelledby="`home-matched-tab-${tab}`"
        data-testid="home-matched-panel"
      >
        <Transition name="home-matched-fade" mode="out-in">
          <div :key="tab">
            <p v-if="panel.status === 'loading'" class="home-matched__note">{{ panel.loading }}</p>
            <p v-else-if="panel.status === 'error'" class="home-matched__note">
              {{ panel.error }}
              <router-link v-if="tab === 'matched'" to="/recommended" class="home-matched__link"
                >맞춤 공고 화면에서 보기 →</router-link
              >
            </p>
            <p v-else-if="!panel.rows.length" class="home-matched__note">
              {{ panel.empty }}
              <router-link
                v-if="tab === 'matched'"
                to="/company/conditions"
                class="home-matched__link"
                >맞춤 조건 정하기 →</router-link
              >
            </p>
            <ol v-else class="home-matched__list">
              <li v-for="bid in panel.rows" :key="bid.bidNoticeNo" class="home-matched__row">
                <BidRow
                  :bid="bid"
                  :now="now"
                  :matched-keywords="bid.matchedKeywords ?? []"
                  :matched-category="bid.matchedCategory ?? null"
                  :watched="isWatched(bid)"
                  :watch-busy="watchToggle.isPending(bid.bidNoticeNo)"
                  :watch-message="failures[bid.bidNoticeNo] ?? null"
                  @toggle-watch="onToggleWatch(bid)"
                />
              </li>
            </ol>
          </div>
        </Transition>
      </div>
    </div>
  </section>
</template>

<style scoped>
.home-matched {
  /* FR-BID-01.53: 홈 아래 구역은 같은 위아래 여백(--home-section-pad, 폭마다 tokens.css가 바꾼다) */
  padding-inline: var(--page-pad);
  padding-block: var(--home-section-pad);
  /* 바탕은 비워 둔다: 뒤에 사이트 배경 그래픽(SiteBackdrop, FR-MYPAGE-01.18)이 보인다 */
  background: transparent;
}

.home-matched__head {
  display: flex;
  flex-wrap: wrap;
  align-items: flex-end;
  justify-content: space-between;
  gap: 12px;
}

.home-matched__eyebrow {
  margin-bottom: 8px;
  color: var(--accent-strong);
  font-size: var(--fs-small);
  font-weight: 700;
  letter-spacing: 0.04em;
  overflow-wrap: anywhere;
}

.home-matched__title {
  color: var(--ink);
  font-size: var(--fs-display);
  font-weight: 700;
  line-height: 1.3;
}

.home-matched__pending {
  visibility: hidden;
}

.home-matched__link {
  /* 작은 청록 글자 링크는 흰 바탕 대비 4.5 이상인 --accent-deep (5.85, FR-MYPAGE-01.19) */
  color: var(--accent-deep);
  font-size: var(--fs-small);
  font-weight: 700;
  text-decoration: none;
}

.home-matched__link:hover,
.home-matched__link:focus-visible {
  text-decoration: underline;
}

/* FR-BID-01.41 3: 한 줄로 붙은 탭 3칸. 칸 사이 세로선 없음 · 바깥만 그림자 · 모서리 4 · 흰 바탕 (할 일 카드와 같은 그림자).
   칸마다 이름은 왼쪽, 「000건」은 오른쪽. 칸 높이 72 · 좌우 여백 24 */
.home-matched__tabs {
  position: relative;
  display: flex;
  margin: 40px 0 32px;
  border-radius: var(--radius-sm);
  background: var(--white);
  box-shadow: var(--shadow-card);
  overflow: hidden;
}

.home-matched__tab {
  position: relative;
  display: flex;
  flex: 1 1 0;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
  min-width: 0;
  height: 72px;
  padding: 0 24px;
  border: 0;
  background: transparent;
  color: var(--ink);
  font: inherit;
  text-align: left;
  cursor: pointer;
}

/* 마우스 올림: 고른 칸보다 옅은 민트 그라데이션 */
.home-matched__tab:hover {
  background: linear-gradient(
    to top,
    color-mix(in srgb, var(--teal-50) 55%, transparent),
    transparent
  );
}

/* 고른 칸: 청록 글자. 바탕 · 아래선은 아래 .home-matched__indicator가 그리고 칸 사이를 미끄러진다 (FR-BID-01.51) */
.home-matched__tab--on,
.home-matched__tab--on:hover {
  background: transparent;
  color: var(--accent-deep);
}

/* 고른 칸 표시: 아래에서 위로 옅어지는 민트 + 양끝이 투명해지는 청록 아래선. 탭(position: relative) 뒤에 깔린다 */
.home-matched__indicator {
  position: absolute;
  top: 0;
  bottom: 0;
  left: 0;
  background: linear-gradient(to top, var(--teal-50), transparent);
  pointer-events: none;
  transition: transform 0.25s ease;
}

.home-matched__indicator::after {
  content: '';
  position: absolute;
  right: 0;
  bottom: 0;
  left: 0;
  height: 2px;
  background: linear-gradient(to right, transparent, var(--accent-strong), transparent);
}

.home-matched__tab:focus-visible {
  outline: 2px solid var(--accent-strong);
  outline-offset: -2px;
}

.home-matched__tab-name {
  min-width: 0;
  font-size: var(--fs-card-title);
  font-weight: 600;
  word-break: keep-all;
  overflow-wrap: anywhere;
}

.home-matched__tab-count {
  flex: none;
  white-space: nowrap;
}

.home-matched__tab-num {
  font-size: 22px;
  font-weight: 700;
  line-height: 1.2;
}

/* 「건」은 작은 글자로 숫자와 2px 띄운다 */
.home-matched__tab-unit {
  margin-left: 2px;
  font-size: var(--fs-small);
  font-weight: 500;
}

/* 목록 최소 높이는 BidRow 4줄이다. 3건 이하 · 문구만 있을 때도 이 높이를 지키고, 내용이 더 길면 늘어난다.
   실측(12/11): 줄 124(아래 선 포함) × 4 + 위 굵은 선 2 = 498.
   600 미만(FR-BID-01.67, 12/22 폭 360 실측): 공고명이 한 줄이면 줄 161.4(「협상 계약」 배지가 없으면 158.4) × 4 + 위 선 1 = 647. 전 882는 줄이 더 높던 때 값이라 아래가 비었다 */
.home-matched__panel {
  min-height: 498px;
  border-top: 1px solid var(--line);
}

/* 탭을 바꿀 때 목록 페이드 (약 0.2초, out-in) */
.home-matched-fade-enter-active,
.home-matched-fade-leave-active {
  transition: opacity 0.2s ease;
}

.home-matched-fade-enter-from,
.home-matched-fade-leave-to {
  opacity: 0;
}

.home-matched__note {
  padding: 32px 0;
  color: var(--sub);
  font-size: var(--fs-body);
}

/* FR-BID-01.37 L6: 줄은 맞춤 공고 목록과 같은 BidRow (위 굵은 선, 줄마다 흰 바탕 · 아래 선, 위아래 여백이 같다) */
.home-matched__more {
  font-size: var(--fs-small);
}

.home-matched__list {
  /* BidRow가 줄 폭을 보고 좁은 모양으로 바뀌게 한다 (BUG-1716) */
  container-type: inline-size;
  margin: 0;
  padding: 0;
  list-style: none;
}

/* 360: 줄은 BidRow의 360 모양 */
@media (max-width: 599.98px) {
  .home-matched__panel {
    min-height: 647px;
  }

  /* 600 미만은 칸 안에서 이름 위 · 숫자 아래로 쌓고 좌우 여백 12 */
  .home-matched__tabs {
    margin: 24px 0 24px;
  }

  .home-matched__tab {
    flex-direction: column;
    align-items: flex-start;
    justify-content: center;
    gap: 2px;
    padding: 0 12px;
  }

  .home-matched__tab-name {
    font-size: 13px;
  }
}

/* 동작 줄이기: 표시 이동 · 목록 페이드 없이 바로 바뀐다 */
@media (prefers-reduced-motion: reduce) {
  .home-matched__indicator,
  .home-matched-fade-enter-active,
  .home-matched-fade-leave-active {
    transition: none;
  }
}
</style>
