<script setup>
// FR-REVIEW-01 기관 상세 `/agencies/:agencyCode` (와이어프레임 D5). 로그인 없이 본다.
// 머리(기관명 · 기관 코드) + 숫자 카드 4칸 + 탭(진행 중 공고 · 최근 공고 · 리뷰, FR-REVIEW-02). 「리뷰 쓰기」는 비로그인이면 로그인으로 보낸다.
// 주소의 코드가 바뀌면 다시 부르고 늦게 온 앞 응답은 버린다.
// FR-REVIEW-01.11: 숫자 카드 4칸 · 기관 코드는 기관명 아래 · 탭 이름에 숫자 없음 · 탭은 주소 `?tab=open|recent|reviews`(바꿀 때 replace) · 기준 시각은 탭 줄 오른쪽 끝.
// FR-MYPAGE-01.34: 리뷰 탭의 정렬 칸은 탭 줄 오른쪽 끝에 있다 (정렬 값은 여기서 갖고 목록에 넘긴다. 탭을 오가도 남고 기관이 바뀌면 처음 값).
// FR-FOLLOW-03.9 머리줄에 기관 팔로우 버튼을 「리뷰 쓰기」 앞에 둔다 (둘은 한 묶음, 오른쪽 끝).
// 와이어프레임의 지역·유형·평균 추정가격·계약 방법·주요 분야는 서버가 주지 않아 서버에 있는 값으로 칸을 채웠다.
import { computed, ref, shallowRef, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'

import { getAgency } from '@/api/agencies'
import AgencyFollowButton from '@/components/follow/AgencyFollowButton.vue'
import AgencyOpenBids from '@/components/review/AgencyOpenBids.vue'
import AgencyRecentBids from '@/components/review/AgencyRecentBids.vue'
import AgencyReviewList from '@/components/review/AgencyReviewList.vue'
import ReviewDialog from '@/components/review/ReviewDialog.vue'
import ReviewSummaryPanel from '@/components/review/ReviewSummaryPanel.vue'
import RetryNotice from '@/components/RetryNotice.vue'
import PageBody from '@/components/ui/PageBody.vue'
import UiAvatar from '@/components/ui/UiAvatar.vue'
import UiBack from '@/components/ui/UiBack.vue'
import UiButton from '@/components/ui/UiButton.vue'
import UiEmpty from '@/components/ui/UiEmpty.vue'
import UiSelect from '@/components/ui/UiSelect.vue'
import UiTabs from '@/components/ui/UiTabs.vue'
import { useAuthStore } from '@/stores/auth'
import { formatCollectedAt } from '@/utils/dateText'
import { Pencil } from '@lucide/vue'

const SORT_OPTIONS = [
  { value: 'latest', label: '최신순' },
  { value: 'rating', label: '별점 높은순' },
]

const route = useRoute()
const router = useRouter()
const auth = useAuthStore()

// 'loading' | 'ready' | 'not-found' | 'error'
const phase = ref('loading')
const agency = shallowRef(null)
const now = ref(new Date())
const retrying = ref(false)
let latest = 0

// 탭은 주소 쿼리 `tab`이 원본이다. 코드 안 키는 'review'이고 주소는 'reviews'다.
const TAB_QUERY = { open: 'open', recent: 'recent', review: 'reviews' }
const tabFromQuery = (value) =>
  value === 'recent' ? 'recent' : value === 'reviews' ? 'review' : 'open'
const tab = ref(tabFromQuery(route.query.tab))

// 탭을 고르면 바로 보이고, 주소는 기록을 쌓지 않고(replace) 바꾼다. 다른 쿼리는 그대로 둔다.
function selectTab(key) {
  tab.value = key
  router.replace({ query: { ...route.query, tab: TAB_QUERY[key] } })
}

// 뒤로 가기 등으로 주소가 바뀌면 탭이 따라간다
watch(
  () => route.query.tab,
  (value) => {
    if (route.name === 'agency-detail') tab.value = tabFromQuery(value)
  },
)

const sort = ref('latest') // 리뷰 정렬

// 리뷰 쓰기·고치기 창
const dialogOpen = ref(false)
const editing = ref(null) // 고칠 리뷰 (없으면 새로 쓰기)
const reviewReload = ref(0)

function openDialog(review = null) {
  if (auth.isRestoring) return
  if (!auth.isLoggedIn) {
    router.push({ path: '/login', query: { redirect: route.fullPath } })
    return
  }
  editing.value = review
  dialogOpen.value = true
}

// 리뷰가 바뀌면 목록과 요약(기관 상세에 들어 있다)을 다시 받는다
function onReviewChanged() {
  reviewReload.value += 1
  load(route.params.agencyCode)
}

async function load(code) {
  const seq = ++latest
  now.value = new Date()
  try {
    const body = await getAgency(code)
    if (seq !== latest) return
    agency.value = body
    phase.value = 'ready'
  } catch (error) {
    if (seq !== latest) return
    agency.value = null
    phase.value = error?.code === 'AGENCY_NOT_FOUND' ? 'not-found' : 'error'
  } finally {
    if (seq === latest) retrying.value = false
  }
}

watch(
  () => route.params.agencyCode,
  (code) => {
    if (route.name !== 'agency-detail') return
    phase.value = 'loading'
    agency.value = null
    tab.value = tabFromQuery(route.query.tab)
    dialogOpen.value = false
    sort.value = 'latest'
    load(code)
  },
  { immediate: true },
)

// 로그인 상태가 바뀌면 watched가 달라지므로 화면은 둔 채 다시 부른다
watch(
  () => auth.isLoggedIn,
  () => {
    if (route.name === 'agency-detail') load(route.params.agencyCode)
  },
)

function retry() {
  retrying.value = true
  load(route.params.agencyCode)
}

const score = (value) => (value === null || value === undefined ? '-' : value.toFixed(1))

// FR-REVIEW-01.11 1번: 숫자 카드 4칸. 평균 별점은 서버 averages.overall(REVIEW-03.4)이고 수가 아니면 「-」다.
const stats = computed(() => {
  const { openBids, recentBids, reviewSummary } = agency.value
  const { averages, reviewCount, companyCount, verifiedCount } = reviewSummary
  const overall = Number.isFinite(averages?.overall) ? averages.overall : null
  // FR-REVIEW-04.10 (D-106): 참가가 확인된 리뷰가 0개(키가 있고 0, 리뷰는 있음)면 평균 별점 칸 아래에 안내 한 줄
  const noVerified = verifiedCount === 0 && reviewCount > 0
  return [
    { label: '진행 중 공고', value: `${openBids.totalCount.toLocaleString('ko-KR')}건` },
    { label: '전체 공고', value: `${recentBids.totalCount.toLocaleString('ko-KR')}건` },
    {
      label: '평균 별점',
      value: noVerified ? '-' : score(overall),
      note: `리뷰 ${reviewCount.toLocaleString('ko-KR')}`,
      extra: noVerified ? '참가가 확인된 리뷰가 없습니다' : null,
    },
    // FR-REVIEW-04.10 (D-106): 「리뷰를 남긴 회사」 → 「참가가 확인된 회사」 (값은 companyCount 그대로)
    { label: '참가가 확인된 회사', value: `${(companyCount ?? 0).toLocaleString('ko-KR')}곳` },
  ]
})

// FR-REVIEW-01.8: 공고 탭(진행 중 · 최근)의 기준 시각은 서버의 collectedAt(공고 수집 마지막 성공 시각, FR-REVIEW-01.9).
// 값이 없거나(null) 읽을 수 없으면 그 줄을 숨긴다. 리뷰 탭은 공공데이터가 아니라 보이지 않는다.
const collectedText = computed(() => formatCollectedAt(agency.value?.collectedAt))
const showCollected = computed(() => Boolean(collectedText.value) && tab.value !== 'review')

// FR-REVIEW-01.11 3번: 탭 이름에는 숫자를 붙이지 않는다 (숫자는 위 카드에 있다)
const tabs = [
  { key: 'open', label: '진행 중 공고' },
  { key: 'recent', label: '최근 공고' },
  { key: 'review', label: '리뷰' },
]
</script>

<template>
  <PageBody>
    <UiBack class="agency-back" fallback="/posts" label="뒤로" />

    <div v-if="phase === 'loading'">
      <div role="status"><span class="d-sr-only">기관 정보를 불러오는 중입니다</span></div>
      <v-skeleton-loader
        aria-hidden="true"
        boilerplate
        type="heading, paragraph, paragraph"
        color="transparent"
        class="ui-skeleton-delay"
      />
    </div>

    <UiEmpty v-else-if="phase === 'not-found'" message="기관을 찾을 수 없습니다" />

    <RetryNotice
      v-else-if="phase === 'error'"
      message="기관 정보를 불러오지 못했습니다"
      :retrying="retrying"
      @retry="retry"
    />

    <template v-else>
      <div class="agency-top mb-5">
        <header class="agency-head">
          <UiAvatar class="agency-head__avatar" :name="agency.agencyName" :size="56" />
          <h1 class="agency-head__name">{{ agency.agencyName }}</h1>
          <div class="agency-head__actions">
            <AgencyFollowButton
              :agency-code="agency.agencyCode"
              :agency-name="agency.agencyName"
              :following="agency.following === true"
            />
            <UiButton variant="primary" class="agency-head__write" @click="openDialog()">
              <v-icon :icon="Pencil" size="16" class="mr-1" aria-hidden="true" />리뷰 쓰기
            </UiButton>
          </div>
        </header>
        <!-- FR-REVIEW-01.11 2번: 기관 코드는 기관명 아래 작은 회색 글 -->
        <p class="agency-code ui-num" data-testid="agency-code">
          기관 코드 {{ agency.agencyCode }}
        </p>
      </div>

      <!-- FR-REVIEW-01.11 1번: 칸마다 흰 그림자 카드 4칸 (UiStatGrid는 다른 화면의 칸 모양이라 이 화면에서만 따로 그린다) -->
      <dl class="agency-stats mb-6">
        <div v-for="item in stats" :key="item.label" class="agency-stats__cell">
          <dt>{{ item.label }}</dt>
          <dd>
            <span class="ui-num">{{ item.value }}</span>
            <span v-if="item.note" class="agency-stats__note ui-num">{{ item.note }}</span>
            <small v-if="item.extra" class="agency-stats__extra" data-testid="agency-no-verified">{{
              item.extra
            }}</small>
          </dd>
        </div>
      </dl>

      <!-- 왼쪽 탭·목록 + 오른쪽 리뷰 요약 (FR-REVIEW-03). md 미만에서는 요약이 아래로 간다 -->
      <div class="agency-columns">
        <div class="agency-columns__main">
          <UiTabs
            :model-value="tab"
            :tabs="tabs"
            label="기관 정보 구분"
            class="agency-tabs mb-2"
            :class="{ 'agency-tabs--collected': showCollected }"
            sort-row
            @update:model-value="selectTab"
          >
            <!-- FR-REVIEW-01.11 9번: 기준 시각은 탭 줄 오른쪽 끝 (600 미만은 탭 줄 바로 아래 오른쪽, FR-MYPAGE-01.34) -->
            <template #end>
              <p
                v-if="showCollected"
                class="agency-collected ui-num"
                data-testid="agency-collected"
              >
                {{ collectedText }} · 실시간이 아닙니다
              </p>
              <UiSelect
                v-else-if="tab === 'review'"
                v-model="sort"
                class="agency-sort"
                variant="outlined"
                :options="SORT_OPTIONS"
              />
            </template>
          </UiTabs>
          <section role="tabpanel">
            <AgencyOpenBids v-if="tab === 'open'" :bids="agency.openBids.items" :now="now" />
            <AgencyRecentBids
              v-else-if="tab === 'recent'"
              :bids="agency.recentBids.items"
              :agency-name="agency.agencyName"
              :agency-code="agency.agencyCode"
              :now="now"
            />
            <AgencyReviewList
              v-else
              :agency-code="agency.agencyCode"
              :reload-key="reviewReload"
              :sort="sort"
              @edit="openDialog"
              @changed="onReviewChanged"
            />
          </section>
        </div>
        <ReviewSummaryPanel :summary="agency.reviewSummary" />
      </div>

      <ReviewDialog
        v-if="dialogOpen"
        v-model="dialogOpen"
        :agency-code="agency.agencyCode"
        :agency-name="agency.agencyName"
        :review="editing"
        @saved="onReviewChanged"
      />
    </template>
  </PageBody>
</template>

<style scoped>
/* 「뒤로」 아래 여백은 공고 상세 머리(BidDetailHeader 「뒤로」 줄)와 같게 (48, 600 미만 32) */
.ui-back.agency-back {
  margin-bottom: 48px;
}

/* 머리: 아바타 · 기관명(위) · 기관 코드(아래) · 팔로우/리뷰 쓰기 묶음(오른쪽 끝). header는 격자에 자식을 그대로 내준다 */
.agency-top {
  display: grid;
  grid-template-columns: 56px minmax(0, 1fr) auto;
  column-gap: 16px;
  align-items: center;
}

.agency-head {
  display: contents;
}

.agency-head__avatar {
  grid-column: 1;
  grid-row: 1 / span 2;
}

.agency-head__name {
  grid-column: 2;
  grid-row: 1;
  align-self: end;
  min-width: 0;
  font-size: var(--fs-page-title);
  font-weight: 700;
  color: var(--ink);
  word-break: keep-all;
  overflow-wrap: anywhere;
}

.agency-code {
  grid-column: 2;
  grid-row: 2;
  align-self: start;
  margin: 2px 0 0;
  font-size: var(--fs-meta);
  color: var(--sub);
}

.agency-head__actions {
  grid-column: 3;
  grid-row: 1 / span 2;
  display: inline-flex;
  flex-wrap: wrap;
  align-items: center;
  gap: 8px;
  justify-self: end;
}

/* 숫자 카드 4칸: 칸마다 흰 그림자 카드 */
.agency-stats {
  display: grid;
  grid-template-columns: repeat(4, minmax(0, 1fr));
  gap: 16px;
  margin: 0;
}

.agency-stats__cell {
  min-width: 0;
  padding: 14px 20px;
  border-radius: var(--radius-md);
  background: var(--white);
  box-shadow: var(--shadow-card);
}

.agency-stats dt {
  color: var(--mute);
  font-size: var(--fs-chip);
}

.agency-stats dd {
  margin: 4px 0 0;
  font-size: var(--fs-body);
  font-weight: 700;
  overflow-wrap: anywhere;
}

.agency-stats__note {
  margin-left: 8px;
  color: var(--sub);
  font-size: var(--fs-chip);
  font-weight: 500;
}

.agency-stats__extra {
  display: block;
  margin-top: 2px;
  color: var(--sub);
  font-size: var(--fs-small);
  font-weight: 500;
}

/* 기준 시각: 탭 줄 오른쪽 끝, 글자 밑을 탭 글자 밑과 맞춘다 */
.agency-collected {
  align-self: flex-end;
  margin: 0;
  padding-bottom: 12px;
  font-size: var(--fs-meta);
  color: var(--sub);
  white-space: nowrap;
}

.agency-columns {
  display: grid;
  gap: 24px;
  align-items: start;
}

.agency-columns__main {
  min-width: 0;
}

@media (min-width: 960px) {
  .agency-columns {
    grid-template-columns: minmax(0, 1fr) 260px;
  }
}

@media (max-width: 599.98px) {
  .ui-back.agency-back {
    margin-bottom: 32px;
  }

  .agency-top {
    grid-template-columns: 56px minmax(0, 1fr);
  }

  .agency-head__actions {
    grid-column: 1 / -1;
    grid-row: 3;
    margin-top: 12px;
  }

  .agency-stats {
    grid-template-columns: repeat(2, minmax(0, 1fr));
    gap: 12px;
  }

  .agency-stats__cell {
    padding: 12px;
  }

  /* FR-MYPAGE-01.34: 「별점 높은순」이 안 잘리는 폭 */
  .agency-sort {
    --ui-select-w: 104px;
  }

  /* FR-MYPAGE-01.34: 기준 시각은 탭 줄 바로 아래 오른쪽 (위에 두면 리뷰 탭으로 바꿀 때 탭이 올라간다).
     탭 · 밑줄 · 선 자리는 리뷰 탭(한 줄)과 같다. 선을 목록의 border로 그리면 목록의 안쪽 여백 4(초점 테두리 자리)만큼
     어긋나서 ::after로 목록 바로 아래에 긋는다 */
  .ui-tabs.agency-tabs--collected {
    flex-wrap: wrap;
    row-gap: 0;
    border-bottom: 0;
  }

  .ui-tabs.agency-tabs--collected :deep(.ui-tabs__list) {
    flex: 1 1 100%;
    align-items: flex-end;
    min-height: 50px; /* 리뷰 탭 줄 안쪽 42(43 - 선 1) + 위아래 안쪽 여백 8 */
  }

  .ui-tabs.agency-tabs--collected::after {
    content: '';
    order: 1;
    flex: 0 0 100%;
    height: 1px;
    background: var(--line);
  }

  .agency-collected {
    order: 2;
    flex: 1 0 100%;
    padding: 8px 0 0;
    text-align: right;
  }
}
</style>
