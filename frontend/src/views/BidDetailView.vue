<script setup>
// FR-BID-03.12 공고 상세 화면 `/bids/:bidNo` (조립·API 연결)
// 상세 API(03.7)를 부르고 응답에 따라 내용(03.8·03.9·03.10)이나 상태 화면(03.11)을 보인다.
// 주소의 공고번호는 라우터가 디코딩한 값 그대로 보낸다 (정리·대문자는 서버, 정한 것 30번).
import { ref, shallowRef, watch } from 'vue'
import { useRoute } from 'vue-router'

import { getBidDetail } from '@/api/bids'
import BidDetailHeader from '@/components/BidDetailHeader.vue'
import BidDetailInfo from '@/components/BidDetailInfo.vue'
import BidDetailState from '@/components/BidDetailState.vue'
import BidDetailSummary from '@/components/BidDetailSummary.vue'

// 찾을 수 없음으로 보이는 오류 코드. 그 밖은 모두 오류 화면이다.
const NOT_FOUND_CODES = ['BID_NOT_FOUND', 'INVALID_INPUT']

const route = useRoute()

// 'loading' | 'ready' | 'not-found' | 'error'
const phase = ref('loading')
// 응답 객체를 같은 객체 그대로 조각에 넘기도록 얕은 반응형으로 둔다
const bid = shallowRef(null)
const now = ref(new Date())
const retrying = ref(false)

// 요청마다 올리는 번호. 마지막 요청의 응답만 반영한다 (정한 것 30번).
let requestSeq = 0

async function load(bidNo) {
  const seq = ++requestSeq
  now.value = new Date()
  try {
    const result = await getBidDetail(bidNo)
    if (seq !== requestSeq) return
    bid.value = result
    phase.value = 'ready'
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
  load(bidNo)
}

// 다시 부르는 동안은 03.11 버튼이 비활성이라 이벤트가 오지 않는다
function retry() {
  retrying.value = true
  load(route.params.bidNo)
}

watch(() => route.params.bidNo, startLoad, { immediate: true })

// 찜은 FR-WATCH-01이 한다. 받아도 아무 일도 하지 않는다 (정한 것 28번).
function onToggleWatch() {}
</script>

<template>
  <v-container v-if="phase === 'ready'" class="bid-detail">
    <BidDetailHeader :bid="bid" @toggle-watch="onToggleWatch" />
    <BidDetailSummary :bid="bid" :now="now" class="mt-6" />
    <BidDetailInfo :bid="bid" class="mt-6" />
  </v-container>

  <v-container v-else-if="phase === 'loading'" class="bid-detail">
    <BidDetailState status="loading" />
  </v-container>

  <BidDetailState v-else :status="phase" :retrying="retrying" @retry="retry" />
</template>
