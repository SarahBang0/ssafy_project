<script setup>
import { computed, onMounted, reactive, ref } from 'vue'
import { useRouter } from 'vue-router'
import { useDisplay } from 'vuetify'

import { getBoard } from '@/api/plans'
import { getRecommendedBids } from '@/api/recommended'
import { getWatches } from '@/api/watches'
import HomeHeroVisual from '@/components/home/HomeHeroVisual.vue'
import HomeMatched from '@/components/home/HomeMatched.vue'
import HomePickCards from '@/components/home/HomePickCards.vue'
import HomeTaskCards from '@/components/home/HomeTaskCards.vue'
import SearchBox from '@/components/SearchBox.vue'
import UiMoreLink from '@/components/ui/UiMoreLink.vue'
import { useAuthStore } from '@/stores/auth'
import { useNotificationStore } from '@/stores/notifications'
import { formatCollectedAt } from '@/utils/dateText'

// FR-BID-01.12 로그인 메인(F2) 첫 화면: 인사 · 제목 · 공고명 검색 · 할 일 카드.
// FR-BID-01.15 (디자인 시안 v2 F2 377:10797): 비로그인 히어로와 같은 두 칸. 왼쪽 글 열, 오른쪽 맞춤 공고 카드 묶음과 찰떡 말풍선.
// 「AI에게 묻기」 상자(FR-AI-01.14)는 뺐다 (D-95). 챗봇 창은 찰떡 말풍선 · 오른쪽 아래 버튼으로 연다.
// 숫자 API가 없어 시안 제목의 「오늘 맞춤 공고 n건」은 숫자 없는 문장으로 둔다 (BID.md 프론트 정한 것 3번).
// 맞춤 공고를 못 받았거나 0건이면 오른쪽은 히어로 오브젝트(정지 그림)다.
// FR-BID-01.18 (디자이너 검수 2차): 2구역 「우리 회사 맞춤 공고」가 상위 5건을 쓰므로 맞춤 공고는 size=5로 한 번 부르고
// 앞 3건을 카드 묶음에 쓴다. 보드도 여기서 한 번 불러 할 일 카드 숫자에 쓴다 (2구역 「찜 진행 중」은 FR-BID-01.41부터 찜 목록 응답을 쓴다).
// FR-BID-01.24: 맞춤 응답의 closingThisWeekCount를 2구역 「이번 주 마감」에, 헤더 종이 받아 둔 안 읽은 수 응답의
// commentUnreadCount를 할 일 넷째 칸에 쓴다 (따로 다시 부르지 않는다).
// FR-BID-01.41 3: 2구역 탭 「찜 진행 중」은 첫 화면에 수가 필요해 찜 목록(진행 중 · 공고 · 마감순 4건)을 처음에 한 번 부른다.
//   「오늘 새 공고」 칸은 없앴다(홈 응답 today.totalCount는 이제 여기서 쓰지 않는다).
const PICK_SIZE = 3
const MATCHED_SIZE = 5
const WATCH_SIZE = 4

const router = useRouter()
// FR-BID-01.69 9b: 960 미만은 「맞춤 공고 전체 보기」 · 할 일 4칸이 추천 카드 아래에 온다. CSS order가 아니라 DOM 순서를 바꾼다
const { mdAndUp } = useDisplay()
const auth = useAuthStore()
const notifications = useNotificationStore()

const matched = ref([])
const matchedTotal = ref(null)
const closingThisWeek = ref(null)
const matchedStatus = ref('loading')
const picks = computed(() => matched.value.slice(0, PICK_SIZE))
const collectedAt = ref(null)
const board = ref(null)
// FR-AI-01.21: 찰떡으로 여는 챗봇 창이 가리지 않을 왼쪽 글 · 버튼 덩어리
const leftEl = ref(null)
const watching = reactive({ status: 'loading', items: [], total: null })

async function loadWatching() {
  try {
    const page = await getWatches({
      status: 'ACTIVE',
      type: 'BID',
      sort: 'closeAt',
      page: 1,
      size: WATCH_SIZE,
    })
    watching.items = (Array.isArray(page?.items) ? page.items : [])
      .map((item) => item?.bid)
      .filter(Boolean)
      .slice(0, WATCH_SIZE)
    watching.total = Number.isFinite(page?.totalCount) ? page.totalCount : null
    watching.status = 'ready'
  } catch {
    watching.items = []
    watching.total = null
    watching.status = 'error'
  }
}

async function loadMatched() {
  try {
    const page = await getRecommendedBids({ size: MATCHED_SIZE })
    matched.value = Array.isArray(page?.items) ? page.items.slice(0, MATCHED_SIZE) : []
    matchedTotal.value = Number.isFinite(page?.totalCount) ? page.totalCount : null
    closingThisWeek.value = Number.isFinite(page?.closingThisWeekCount)
      ? page.closingThisWeekCount
      : null
    collectedAt.value = page?.collectedAt ?? null
    matchedStatus.value = 'ready'
  } catch {
    matched.value = []
    matchedStatus.value = 'error'
  }
}

async function loadBoard() {
  try {
    const result = await getBoard()
    board.value = Array.isArray(result?.items) ? result.items : null
  } catch {
    board.value = null
  }
}

onMounted(() => {
  loadMatched()
  loadBoard()
  loadWatching()
})

// FR-BID-01.37 L5: 인사는 「{이름} 님,」만 (회사 이름은 아래 큰 제목 가운데 줄로 옮겼다)
const greeting = computed(() => {
  const name = auth.member?.name
  return name ? `${name} 님,` : ''
})

// 큰 제목 가운데 줄 「{회사 이름}에 맞는 공고를」. 회사 이름이 없으면 「우리 회사」.
// FR-USER-07.16: 개인 회원이면 「내게 맞는 공고를」. 회원 종류를 받기 전에는 기업 문구로 자리만 잡고 글자를 가린다
// (07.11 메뉴 이름과 같은 방식, visibility: hidden). 회원 종류는 stores/auth.js memberType (07.8).
const titleCompany = computed(() => auth.member?.companyName || '우리 회사')
const titlePending = computed(
  () => auth.isRestoring || (auth.isLoggedIn && auth.memberType === null),
)
const titleWho = computed(() =>
  !titlePending.value && auth.memberType === 'PERSONAL' ? '내게' : `${titleCompany.value}에`,
)

// 「12월 5일 09:00 기준 · (주)한빛소프트 맞춤 조건」. 둘 다 없으면 알약이 없다.
// FR-USER-07.18: 개인 회원이면 회사 부분이 「내 맞춤 조건」(회사 이름과 관계없이). 회원 종류를 받기 전에는
// 회사 부분만 기업 글자로 자리를 잡고 가린다 (기준 시각은 그대로 보인다).
const pillPersonal = computed(() => !titlePending.value && auth.memberType === 'PERSONAL')
const pillTime = computed(() => formatCollectedAt(collectedAt.value))
const pillWho = computed(() => {
  if (pillPersonal.value) return '내 맞춤 조건'
  const company = auth.member?.companyName
  return company ? `${company} 맞춤 조건` : ''
})
const pillShown = computed(() => Boolean(pillTime.value || pillWho.value))

// 비면 /bids, 아니면 /bids?keyword=<검색어> (SearchBox가 앞뒤 공백을 지워 준다)
function onSearch(text) {
  router.push(text ? { path: '/bids', query: { keyword: text } } : { path: '/bids' })
}
</script>

<template>
  <section
    class="home-main"
    aria-labelledby="home-main-title"
    data-testid="home-main"
    data-home-section="첫 화면"
  >
    <div class="home-main__inner">
      <div ref="leftEl" class="home-main__left">
        <p v-if="pillShown" class="home-main__pill" data-testid="home-main-pill">
          <span class="home-main__dot" aria-hidden="true" /><span class="home-main__pill-text"
            >{{ pillTime }}{{ pillTime && pillWho ? ' · ' : ''
            }}<span
              v-if="pillWho"
              :class="{ 'home-main__pill-who--pending': titlePending }"
              data-testid="home-main-pill-who"
              >{{ pillWho }}</span
            ></span
          >
        </p>
        <p v-if="greeting" class="home-main__greeting" data-testid="home-main-greeting">
          {{ greeting }}
        </p>
        <h1 id="home-main-title" class="home-main__title">
          <span class="home-main__line">오늘도 </span>
          <span
            class="home-main__line home-main__line--accent"
            :class="{ 'home-main__line--pending': titlePending }"
            data-testid="home-main-company"
            >{{ titleWho }} 맞는 공고를
          </span>
          <span class="home-main__line">찾아 드리겠습니다</span>
        </h1>
        <SearchBox
          hero
          class="home-main__search"
          placeholder="공고명으로 검색하십시오"
          @search="onSearch"
        />
        <template v-if="mdAndUp">
          <HomeTaskCards :board="board" :comment-count="notifications.commentUnreadCount" />
          <UiMoreLink to="/recommended" class="home-main__more">맞춤 공고 전체 보기</UiMoreLink>
        </template>
      </div>
      <div class="home-main__right">
        <!-- BUG-1245: 추천을 받는 동안은 큰 히어로 찰떡 대신 카드 묶음 높이만큼 빈 자리를 둔다 (깜빡임 · 화면 밀림 방지) -->
        <div
          v-if="matchedStatus === 'loading'"
          class="home-main__pick-placeholder"
          data-testid="home-main-pick-placeholder"
          aria-hidden="true"
        ></div>
        <HomePickCards v-else-if="picks.length" :bids="picks" :left-el="leftEl" />
        <HomeHeroVisual v-else class="home-main__visual" />
      </div>
      <div
        v-if="!mdAndUp"
        class="home-main__below"
        :class="{ 'home-main__below--no-dots': picks.length === 1 }"
      >
        <UiMoreLink to="/recommended" class="home-main__more">맞춤 공고 전체 보기</UiMoreLink>
        <HomeTaskCards :board="board" :comment-count="notifications.commentUnreadCount" />
      </div>
    </div>
  </section>
  <HomeMatched
    :status="matchedStatus"
    :items="matched"
    :total-count="matchedTotal"
    :closing-this-week-count="closingThisWeek"
    :watch-status="watching.status"
    :watch-items="watching.items"
    :watch-total="watching.total"
    :company-name="auth.member?.companyName ?? null"
  />
</template>

<style scoped>
.home-main {
  position: relative;
  padding: 96px var(--page-pad) 88px;
  /* 바탕은 비워 둔다: 뒤에 사이트 배경 그래픽(SiteBackdrop, FR-MYPAGE-01.18)이 보인다 */
  background: transparent;
}

/* FR-BID-01.61 (7차 추가 지시 S27) · FR-BID-01.63: 이 구역에서만 뒤 배경(SiteBackdrop) 선 · 점 · 빛 덩어리를 11% 연하게 (01.61의 28%에서 줄임).
   바탕색을 11% 덮으면 배경 그림과 바탕의 차이가 89%로 준다. 다른 화면 · 다른 구역은 그대로.
   아래 끝 240px은 smoothstep 곡선(정지점 9개, 01.27과 같은 방식)으로 0까지 줄여 다음 구역과의 경계가 보이지 않는다 */
.home-main::before {
  content: '';
  position: absolute;
  inset: 0;
  background: color-mix(in srgb, var(--page-bg) 11%, transparent);
  pointer-events: none;
  -webkit-mask-image: linear-gradient(
    to bottom,
    #000 calc(100% - 240px),
    rgb(0 0 0 / 0.957) calc(100% - 210px),
    rgb(0 0 0 / 0.844) calc(100% - 180px),
    rgb(0 0 0 / 0.684) calc(100% - 150px),
    rgb(0 0 0 / 0.5) calc(100% - 120px),
    rgb(0 0 0 / 0.316) calc(100% - 90px),
    rgb(0 0 0 / 0.156) calc(100% - 60px),
    rgb(0 0 0 / 0.043) calc(100% - 30px),
    transparent 100%
  );
  mask-image: linear-gradient(
    to bottom,
    #000 calc(100% - 240px),
    rgb(0 0 0 / 0.957) calc(100% - 210px),
    rgb(0 0 0 / 0.844) calc(100% - 180px),
    rgb(0 0 0 / 0.684) calc(100% - 150px),
    rgb(0 0 0 / 0.5) calc(100% - 120px),
    rgb(0 0 0 / 0.316) calc(100% - 90px),
    rgb(0 0 0 / 0.156) calc(100% - 60px),
    rgb(0 0 0 / 0.043) calc(100% - 30px),
    transparent 100%
  );
}

.home-main__inner {
  /* FR-BID-01.61: 글자 · 카드 · 그림은 배경 막 위 */
  position: relative;
  z-index: 1;
  display: grid;
  gap: 40px;
  min-width: 0;
}

.home-main__left,
.home-main__right,
.home-main__below {
  min-width: 0;
}

/* FR-BID-01.61: 글자 뒤 흰 빛이 이 덩어리 안에서 글자 아래에 깔리게 쌓임 기준을 만든다 */
.home-main__left {
  position: relative;
  isolation: isolate;
  /* BUG-1671: 오른쪽 3D 빛 · 캔버스보다 위에 그린다. 로그인 전 .home-hero__text와 같은 규칙 */
  z-index: 1;
}

/* FR-BID-01.61: 왼쪽 글자 덩어리 뒤 아주 옅은 흰 빛. 글자 상자 안에 꼭 맞는 타원(closest-side)이라 상자 끝에서 이미 0이다.
   FR-BID-01.63: 가운데 흰색 33% (01.61의 55%에서 줄임) → 바깥 0%를 smoothstep 곡선으로 줄여 빛의 둘레가 선으로 보이지 않는다. 오른쪽(그림 쪽)은 40px만 넘친다 */
.home-main__left::before {
  content: '';
  position: absolute;
  inset: -96px -40px -96px -120px;
  z-index: -1;
  background: radial-gradient(
    ellipse closest-side,
    rgb(255 255 255 / 0.33) 0%,
    rgb(255 255 255 / 0.316) 12.5%,
    rgb(255 255 255 / 0.279) 25%,
    rgb(255 255 255 / 0.226) 37.5%,
    rgb(255 255 255 / 0.165) 50%,
    rgb(255 255 255 / 0.104) 62.5%,
    rgb(255 255 255 / 0.051) 75%,
    rgb(255 255 255 / 0.014) 87.5%,
    transparent 100%
  );
  pointer-events: none;
}

/* HomePickCards 루트 실측 높이(폭 600 이상 421px, 599.98px 이하 280px)와 맞춰 카드가 나올 때 밀리지 않게 한다 */
.home-main__pick-placeholder {
  min-height: 421px;
}

/* FR-BID-01.37 L4: 로그인 전 홈 알약(HomeHero .home-hero__pill)과 같은 모양: 테두리 없이 그림자, 모서리 12 */
.home-main__pill {
  display: inline-flex;
  align-items: center;
  max-width: 100%;
  padding: 6px 14px;
  border-radius: var(--radius-lg);
  background: var(--white);
  box-shadow: var(--shadow-card);
  color: var(--ink);
  font-size: var(--fs-meta);
  overflow-wrap: anywhere;
}

/* 글자는 한 덩어리로 흐른다. 알약의 직접 자식이면 flex 칸이 나뉘어 ' · ' 끝 공백이 사라진다 (01.70) */
.home-main__pill-text {
  min-width: 0;
}

.home-main__pill-who--pending {
  visibility: hidden;
}

.home-main__dot {
  flex: none;
  width: 7px;
  height: 7px;
  margin-right: 8px;
  border-radius: 50%;
  background: var(--accent);
}

.home-main__greeting {
  margin: 28px 0 8px;
  color: var(--sub);
  font-size: var(--fs-card-title);
  font-weight: 500;
  overflow-wrap: anywhere;
}

.home-main__title {
  display: flex;
  flex-direction: column;
  margin: 0 0 32px;
  color: var(--ink);
  font-size: calc(var(--fs-hero) * 0.8);
  font-weight: 700;
  line-height: 1.24;
  word-break: keep-all;
  overflow-wrap: anywhere;
}

.home-main__line {
  animation: home-main-rise 0.7s cubic-bezier(0.2, 0.7, 0.2, 1) both;
}

.home-main__line:nth-child(2) {
  animation-delay: 0.12s;
}

.home-main__line:nth-child(3) {
  animation-delay: 0.24s;
}

.home-main__line--pending {
  visibility: hidden;
}

.home-main__line--accent {
  color: var(--accent-strong);
}

@keyframes home-main-rise {
  from {
    opacity: 0;
    transform: translateY(24px);
  }

  to {
    opacity: 1;
    transform: none;
  }
}

@media (prefers-reduced-motion: reduce) {
  .home-main__line {
    animation: none;
  }
}

.home-main__search {
  max-width: 624px;
  margin-bottom: 28px;
}

.home-main__more {
  display: inline-block;
  margin-top: 24px;
  font-size: var(--fs-small);
}

@media (max-width: 959.98px) {
  /* FR-BID-01.69 9b: 검색 → 말풍선 · 카드 → 「전체 보기」 → 할 일 4칸. 사이 간격은 검색 · 링크의 여백이 정한다 */
  .home-main__inner {
    gap: 0;
  }

  .home-main__below .home-main__more {
    margin: 12px 0 24px;
  }

  /* 공고가 1건이면 위치 선이 없어 링크가 카드에 붙는다: 카드 아래로 24px */
  .home-main__below--no-dots .home-main__more {
    margin-top: 24px;
  }

  /* FR-BID-01.61: 한 줄 배치에서는 글자 위아래 여백 안 · 화면 끝까지만, 아래 그림 쪽으로는 16px만 */
  .home-main__left::before {
    inset: -40px calc(var(--page-pad) * -1) -16px;
  }
}

/* FR-BID-01.69 13: 600~959는 검색 · 카드 · 할 일의 양 끝이 맞게 묶음 전체를 검색칸 최대 폭(624)으로 고정하고 가운데에 둔다 */
@media (min-width: 600px) and (max-width: 959.98px) {
  .home-main__inner {
    width: 100%;
    max-width: 624px;
    margin-inline: auto;
  }
}

@media (min-width: 960px) {
  .home-main__inner {
    grid-template-columns: minmax(0, 1fr) minmax(0, 1fr);
    align-items: center;
    gap: 64px;
  }
}

@media (max-width: 599.98px) {
  .home-main {
    padding-top: 40px;
    padding-bottom: 48px;
  }

  .home-main__title {
    margin-bottom: 24px;
    font-size: var(--fs-hero);
  }

  .home-main__pick-placeholder {
    min-height: 280px;
  }
}
</style>
