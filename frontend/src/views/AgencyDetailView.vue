<script setup>
// FR-REVIEW-01 기관 상세 `/agencies/:agencyCode` (와이어프레임 D5). 로그인 없이 본다.
// 머리 + 정보 요약 8칸 + 탭(진행 중 공고 · 최근 공고 · 리뷰, FR-REVIEW-02). 「리뷰 쓰기」는 비로그인이면 로그인으로 보낸다.
// 주소의 코드가 바뀌면 다시 부르고 늦게 온 앞 응답은 버린다.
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
import UiStatGrid from '@/components/ui/UiStatGrid.vue'
import UiTabs from '@/components/ui/UiTabs.vue'
import { useAuthStore } from '@/stores/auth'
import { formatCollectedAt } from '@/utils/dateText'

const route = useRoute()
const router = useRouter()
const auth = useAuthStore()

// 'loading' | 'ready' | 'not-found' | 'error'
const phase = ref('loading')
const agency = shallowRef(null)
const now = ref(new Date())
const retrying = ref(false)
const tab = ref('open')
let latest = 0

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
    tab.value = 'open'
    dialogOpen.value = false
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

const stats = computed(() => {
  const { openBids, recentBids, reviewSummary } = agency.value
  const { averages, reviewCount, companyCount } = reviewSummary
  return [
    { label: '진행 중 공고', value: `${openBids.totalCount.toLocaleString('ko-KR')}건` },
    { label: '전체 공고', value: `${recentBids.totalCount.toLocaleString('ko-KR')}건` },
    { label: '리뷰', value: `${reviewCount.toLocaleString('ko-KR')}건` },
    { label: '리뷰를 남긴 회사', value: `${(companyCount ?? 0).toLocaleString('ko-KR')}곳` },
    { label: '과업 변경 빈도', value: score(averages.change) },
    { label: '대금 지급', value: score(averages.payment) },
    { label: '소통', value: score(averages.communication) },
    { label: '기관 코드', value: agency.value.agencyCode, small: true },
  ]
})

// FR-REVIEW-01.8: 공고 탭(진행 중 · 최근)의 기준 시각은 서버의 collectedAt(공고 수집 마지막 성공 시각, FR-REVIEW-01.9).
// 값이 없거나(null) 읽을 수 없으면 그 줄을 숨긴다. 리뷰 탭은 공공데이터가 아니라 보이지 않는다.
const collectedText = computed(() => formatCollectedAt(agency.value?.collectedAt))

const tabs = computed(() => [
  { key: 'open', label: '진행 중 공고', count: agency.value.openBids.totalCount },
  { key: 'recent', label: '최근 공고', count: agency.value.recentBids.totalCount },
  { key: 'review', label: '리뷰', count: agency.value.reviewSummary.reviewCount },
])
</script>

<template>
  <PageBody>
    <UiBack fallback="/posts" label="뒤로" />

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
      <header class="agency-head mb-5">
        <UiAvatar :name="agency.agencyName" :size="56" />
        <h1 class="agency-head__name">{{ agency.agencyName }}</h1>
        <div class="agency-head__actions">
          <AgencyFollowButton
            :agency-code="agency.agencyCode"
            :agency-name="agency.agencyName"
            :following="agency.following === true"
          />
          <UiButton variant="primary" class="agency-head__write" @click="openDialog()">
            <v-icon icon="mdi-pencil-outline" size="16" class="mr-1" aria-hidden="true" />리뷰 쓰기
          </UiButton>
        </div>
      </header>

      <UiStatGrid :items="stats" :columns="4" class="mb-6" />

      <!-- 왼쪽 탭·목록 + 오른쪽 리뷰 요약 (FR-REVIEW-03). md 미만에서는 요약이 아래로 간다 -->
      <div class="agency-columns">
        <div class="agency-columns__main">
          <UiTabs v-model="tab" :tabs="tabs" label="기관 정보 구분" class="mb-2" />
          <p
            v-if="collectedText && tab !== 'review'"
            class="agency-collected ui-num"
            data-testid="agency-collected"
          >
            {{ collectedText }} · 실시간이 아닙니다
          </p>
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
              @edit="openDialog"
              @changed="onReviewChanged"
            />
          </section>
        </div>
        <ReviewSummaryPanel :summary="agency.reviewSummary" @write="openDialog()" />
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
.agency-head {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  gap: 16px;
}

.agency-collected {
  margin: 0 0 8px;
  font-size: var(--fs-meta);
  color: var(--sub);
  text-align: right;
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

.agency-head__actions {
  display: inline-flex;
  flex-wrap: wrap;
  align-items: center;
  gap: 8px;
  margin-left: auto;
}

.agency-head__name {
  min-width: 0;
  font-size: var(--fs-page-title);
  font-weight: 700;
  color: var(--ink);
  word-break: keep-all;
  overflow-wrap: anywhere;
}
</style>
