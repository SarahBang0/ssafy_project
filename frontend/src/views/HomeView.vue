<script setup>
import { onMounted, ref, watch } from 'vue'

import { getHome } from '@/api/home'
import HomeHero from '@/components/HomeHero.vue'
import HomeIntro from '@/components/home/HomeIntro.vue'
import HomeMain from '@/components/home/HomeMain.vue'
import HomeScrollProgress from '@/components/home/HomeScrollProgress.vue'
import HomeSections from '@/components/HomeSections.vue'
import { useAuthStore } from '@/stores/auth'

// FR-BID-01.11 홈: 로그인 회원은 첫 영역 대신 로그인 메인(FR-BID-01.12), 비로그인은 그대로. 두 구역은 둘 다 같다.
// 들어올 때마다 getHome을 한 번 부른다 (캐시 없음).
// 실패하면 구역 자리에 오류 안내(토스트 없음). 「다시 시도」는 오류 상태에서만 다시 부르고,
// 부르는 동안 status는 error 그대로 두고 retrying으로 버튼만 막는다.
const status = ref('loading')
const data = ref(null)
const retrying = ref(false)

// 요청마다 올리는 번호. 로그인 상태가 바뀌어 다시 부를 때 앞 요청의 늦은 응답이 새 응답을 덮지 않게 한다.
let requestSeq = 0

async function load() {
  const seq = ++requestSeq
  try {
    const result = await getHome()
    if (seq !== requestSeq) return
    data.value = result
    status.value = 'ready'
  } catch {
    if (seq !== requestSeq) return
    status.value = 'error'
  }
}

async function retry() {
  if (status.value !== 'error' || retrying.value) return
  retrying.value = true
  try {
    await load()
  } finally {
    retrying.value = false
  }
}

onMounted(load)

// 로그인·로그아웃·세션 만료로 로그인 상태가 바뀌면 다시 불러온다 (watched가 달라진다, FR-WATCH-01.7).
const auth = useAuthStore()
watch(
  () => auth.isLoggedIn,
  () => load(),
)
</script>

<template>
  <!-- FR-BID-01.60: 오른쪽 세로 구역 점 표시(1280 이상). 구역은 data-home-section -->
  <HomeScrollProgress />
  <HomeMain v-if="auth.isLoggedIn" />
  <HomeHero v-else :collected-at="data?.collectedAt" :today-count="data?.today.totalCount" />
  <HomeSections :data="data" :status="status" :retrying="retrying" @retry="retry" />
  <!-- FR-BID-01.14: 홈 아래 서비스 소개 · 띠. FR-BID-01.41 5: 로그인 메인도 같은 띠를 두고 버튼만 「맞춤 공고 전체 보기」 -->
  <HomeIntro :logged-in="auth.isLoggedIn" />
</template>

<style>
/* FR-BID-01.53 (D-111): 홈은 브라우저 기본 스크롤이다 (한 구역씩 넘김 없음. 구역 점 표시는 01.60에서 되살림).
   첫 화면(로그인 전 히어로 · 로그인 메인 첫 구역)만 폭 960 · 높이 700 이상에서 「화면 높이 − 헤더」로 두고 내용은 세로 가운데.
   헤더(v-app-bar)가 위에 고정이라 헤더 높이를 뺀다 (min-height라 내용이 길면 늘어난다). 작은 화면(360 포함)은 내용 높이 그대로.
   아래 구역은 내용 높이 + 같은 위아래 여백(--home-section-pad, tokens.css) */
@media (min-width: 960px) and (min-height: 700px) {
  .home-hero,
  .home-main {
    display: flex;
    flex-direction: column;
    justify-content: center;
    min-height: calc(100svh - var(--header-h));
  }
}
</style>
