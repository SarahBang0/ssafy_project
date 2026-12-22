<script setup>
// FR-BID-03.12 공고 상세 화면 `/bids/:bidNo` (조립·API 연결)
// 상세 API(03.7)를 부르고 응답에 따라 내용(03.8·03.9·03.10)이나 상태 화면(03.11)을 보인다.
// 주소의 공고번호는 라우터가 디코딩한 값 그대로 보낸다 (정리·대문자는 서버, 정한 것 30번).
import { computed, nextTick, ref, shallowRef, watch } from 'vue'
import { useRoute } from 'vue-router'

import { getBidDetail } from '@/api/bids'
import { recordRecentBid } from '@/api/recentBids'
import BidDetailHeader from '@/components/BidDetailHeader.vue'
import BidDetailInfo from '@/components/BidDetailInfo.vue'
import BidDetailState from '@/components/BidDetailState.vue'
import BidDetailSummary from '@/components/BidDetailSummary.vue'
import BidAgencyCard from '@/components/biddetail/BidAgencyCard.vue'
import BidAiSummary from '@/components/biddetail/BidAiSummary.vue'
import BidChanges from '@/components/biddetail/BidChanges.vue'
import BidOpeningResult from '@/components/biddetail/BidOpeningResult.vue'
import BidDetailAnchors from '@/components/biddetail/BidDetailAnchors.vue'
import BidQualification from '@/components/biddetail/BidQualification.vue'
import BidRelatedPosts from '@/components/biddetail/BidRelatedPosts.vue'
import UiAiButton from '@/components/ui/UiAiButton.vue'
import UiPaperBackdrop from '@/components/ui/UiPaperBackdrop.vue'
import WatchLoginDialog from '@/components/watch/WatchLoginDialog.vue'
import WatchMemoLine from '@/components/watch/WatchMemoLine.vue'
import { useChatPageTarget } from '@/composables/useChatPageTarget'
import { useWatchToggle } from '@/composables/useWatchToggle'
import { useAuthStore } from '@/stores/auth'
import { useChatStore } from '@/stores/chat'
import { isClosedBid } from '@/utils/bidPickText'
import { bidChatTarget } from '@/utils/chatTarget'
import { watchFailureMessage } from '@/utils/watchMessage'

// 찾을 수 없음으로 보이는 오류 코드. 그 밖은 모두 오류 화면이다.
const NOT_FOUND_CODES = ['BID_NOT_FOUND', 'INVALID_INPUT']

const route = useRoute()
const auth = useAuthStore()

// 'loading' | 'ready' | 'not-found' | 'error'
const phase = ref('loading')
// 응답 객체를 같은 객체 그대로 조각에 넘기도록 얕은 반응형으로 둔다
const bid = shallowRef(null)
const now = ref(new Date())
const retrying = ref(false)

// 찜 하트 (FR-WATCH-01.7). 덮어쓴 값은 상세 응답이 새로 올 때마다 비운다.
const watchToggle = useWatchToggle('bid')
// 로그인 안내 창은 처음 필요할 때 그린다. v-dialog는 그려져 있는 동안 라우터 이동을 한 틱 늦추기 때문이다.
const loginMounted = ref(false)
const loginOpen = ref(false)
async function openLogin() {
  loginMounted.value = true
  await nextTick() // 닫힌 채로 그려진 뒤 열어야 창이 열기 전 포커스(하트)를 기억한다
  loginOpen.value = true
}
const watchMessage = ref(null)
const watched = computed(() => watchToggle.isWatched(bid.value?.bidNoticeNo, bid.value?.watched))
// 메모 줄에 보일 메모 (FR-WATCH-02.3). 상세 응답이 올 때마다 응답 값으로, 저장하면 서버가 돌려준 값으로,
// 해제가 성공하면 null로 맞춘다. 찜·해제가 실패해 되돌아가도 그대로 둔다.
const memo = ref(null)
// 마지막 변경 시각 (FR-BID-05 「변경됨」 배지). 변경 내역 구역이 알려 준다.
const changedAt = ref(null)
function onChangesLoaded({ latestChangedAt }) {
  changedAt.value = latestChangedAt
}

// FR-AI-01 챗봇에 지금 보는 공고를 알려 준다
const chat = useChatStore()
const chatTarget = computed(() => (bid.value ? bidChatTarget(bid.value, now.value) : null))
useChatPageTarget(() => chatTarget.value)

// 요청마다 올리는 번호. 마지막 요청의 응답만 반영한다 (정한 것 30번).
let requestSeq = 0
// FR-BID-08.3 이 화면에서 「최근 본 공고」로 기록한 번호. 같은 공고를 다시 받아도 한 번만 기록한다.
let recordedNo = null

// 기다리지 않고, 실패해도 화면에는 아무것도 보이지 않는다
function recordViewed(bidNo) {
  if (!auth.isLoggedIn || recordedNo === bidNo) return
  recordedNo = bidNo
  recordRecentBid(bidNo).catch(() => {})
}

async function load(bidNo) {
  const seq = ++requestSeq
  now.value = new Date()
  try {
    const result = await getBidDetail(bidNo)
    if (seq !== requestSeq) return
    bid.value = result
    memo.value = result.memo ?? null
    // 서버 값이 새로 왔으니 덮어쓴 하트와 실패 문구를 비운다
    watchToggle.reset()
    watchMessage.value = null
    phase.value = 'ready'
    recordViewed(result.bidNoticeNo)
  } catch (error) {
    if (seq !== requestSeq) return
    bid.value = null
    phase.value = NOT_FOUND_CODES.includes(error?.code) ? 'not-found' : 'error'
  } finally {
    if (seq === requestSeq) retrying.value = false
  }
}

function startLoad(bidNo) {
  retrying.value = false
  phase.value = 'loading'
  bid.value = null
  changedAt.value = null
  recordedNo = null
  load(bidNo)
}

// 다시 부르는 동안은 03.11 버튼이 비활성이라 이벤트가 오지 않는다
function retry() {
  retrying.value = true
  load(route.params.bidNo)
}

watch(() => route.params.bidNo, startLoad, { immediate: true })

// 로그인·로그아웃·세션 만료로 로그인 상태가 바뀌면 같은 공고를 다시 부른다 (watched가 달라진다, FR-WATCH-01.7).
// 화면은 그대로 두고 응답이 오면 바꾼다.
watch(
  () => auth.isLoggedIn,
  () => load(route.params.bidNo),
)

async function onToggleWatch() {
  watchMessage.value = null // 다시 누르면 문구를 지운다
  const wasWatched = watched.value
  const result = await watchToggle.toggle(bid.value.bidNoticeNo, bid.value.watched)
  // 해제 성공: 성공은 null로 돌아오지만 연타·로그인 풀림도 null이라, 하트가 켜져 있다 꺼진 채로 남았는지로 안다
  if (result === null && wasWatched && !watched.value) memo.value = null
  if (result === 'login-required') await openLogin()
  else watchMessage.value = watchFailureMessage(result)
}

// 메모를 저장했다: 서버가 돌려준 값으로 바꾼다 (상세는 다시 부르지 않는다)
function onMemoSaved(value) {
  memo.value = value
}

// 메모 저장 · 체크리스트 담기(FR-PLAN-06.5)가 404 WATCH_NOT_FOUND: 상세를 다시 불러 서버 값을 따른다
function onMemoUnwatched() {
  load(route.params.bidNo)
}
</script>

<template>
  <!-- FR-BID-03.22 9번: 사이트 배경 무늬가 내용 뒤로 진하게 비치지 않게 종이 배경을 깐다 (공통 부품, 사전규격 상세도 씀) -->
  <UiPaperBackdrop>
    <v-container v-if="phase === 'ready'" class="bid-detail">
      <BidDetailHeader
        :bid="bid"
        :watched="watched"
        :watch-busy="watchToggle.isPending(bid.bidNoticeNo)"
        :watch-message="watchMessage"
        :changed-at="changedAt"
        @toggle-watch="onToggleWatch"
      >
        <template #ai>
          <UiAiButton class="bid-detail__ai ml-sm-auto" @click="chat.showWith(chatTarget)" />
        </template>
      </BidDetailHeader>
      <!-- FR-BID-03.16 (디자이너 검수 2차): 제목 아래 기관 요약 카드. 기관 코드가 없거나 못 받으면 없다 -->
      <BidAgencyCard
        :agency-code="bid.demandAgencyCode"
        :bid-notice-no="bid.bidNoticeNo"
        class="mt-4"
      />
      <!-- FR-BID-01.66 2차-5: 메모는 기관 카드 다음, 위아래 간격은 카드 사이와 같다 (24) -->
      <WatchMemoLine
        v-if="watched"
        kind="BID"
        :number="bid.bidNoticeNo"
        :memo="memo"
        class="mt-6"
        @saved="onMemoSaved"
        @unwatched="onMemoUnwatched"
      />
      <BidDetailSummary :bid="bid" :now="now" class="mt-6" />
      <!-- FR-BID-03.19 2번: 탭 이름 = 구역 제목, 개수 · 「기관 정보」 탭 없음 -->
      <BidDetailAnchors class="mt-10" />
      <div id="bid-info">
        <BidDetailInfo :bid="bid" class="mt-6" />
      </div>
      <!-- FR-BID-06 자격 검사 · FR-BID-03.14 판정 상자 오른쪽에 3줄 요약 (없으면 숨는다) -->
      <BidQualification
        :bid-no="bid.bidNoticeNo"
        :watched="watched"
        :watch-id="watched ? (bid.watchId ?? null) : null"
        class="mt-8"
        @unwatched="onMemoUnwatched"
      >
        <template #aside>
          <BidAiSummary
            :bid-no="bid.bidNoticeNo"
            :closed="bid.status === 'CANCELED' || isClosedBid(bid.closeAt, now)"
          />
        </template>
      </BidQualification>
      <!-- FR-BID-05 변경 내역 -->
      <BidChanges
        :bid-no="bid.bidNoticeNo"
        :canceled="bid.status === 'CANCELED'"
        class="mt-8"
        @loaded="onChangesLoaded"
      />
      <!-- FR-BID-07.6 개찰 결과 (입찰 흐름 순서: 공고·자격·변경·결과, 개찰 전·취소면 구역 없음) -->
      <BidOpeningResult :bid-no="bid.bidNoticeNo" class="mt-8" />
      <!-- FR-BID-04.2 해당 공고 관련 게시물 (실패해도 이 구역만 안내, 나머지는 그대로) -->
      <BidRelatedPosts :bid-no="bid.bidNoticeNo" class="mt-8" />
    </v-container>

    <v-container v-else-if="phase === 'loading'" class="bid-detail">
      <BidDetailState status="loading" />
    </v-container>

    <BidDetailState v-else :status="phase" :retrying="retrying" @retry="retry" />

    <WatchLoginDialog v-if="loginMounted" v-model="loginOpen" />
  </UiPaperBackdrop>
</template>

<style scoped>
/* FR-BID-03.19 2번(배포 검수 50): 마지막 구역과 푸터 사이를 넉넉히 */
.bid-detail {
  padding-bottom: 120px;
}

/* FR-BID-03.20 2번(배포 검수 47): 상세 구역 제목은 18 Bold (자격 검사 · 변경 내역 · 관련 게시물) */
.bid-detail :deep(.ui-section-head__title) {
  font-size: var(--fs-detail-section);
}

@media (max-width: 599.98px) {
  .bid-detail {
    padding-bottom: 72px;
  }
}

/* FR-BID-03.22 10번: 360 본문 좌우 여백 20px (전에는 16) */
@media (max-width: 599.98px) {
  .bid-detail {
    padding-right: 20px;
    padding-left: 20px;
  }
}
</style>
