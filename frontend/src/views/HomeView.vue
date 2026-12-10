<script setup>
import { onMounted, onUnmounted, ref, watch } from 'vue'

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

// FR-BID-01.16 · FR-BID-01.20 A3: 두 홈에서만 구역마다 멈추는 스크롤. html에 클래스를 붙여 켜고, 화면을 떠나면 뗀다.
// 실제 규칙(폭 960 · 높이 700 이상 · 움직임 줄이기 아님)은 아래 style의 미디어 쿼리가 정한다.
const SNAP_ROOT = 'home-snap-root'
onMounted(() => document.documentElement.classList.add(SNAP_ROOT))
onUnmounted(() => document.documentElement.classList.remove(SNAP_ROOT))

// 로그인·로그아웃·세션 만료로 로그인 상태가 바뀌면 다시 불러온다 (watched가 달라진다, FR-WATCH-01.7).
const auth = useAuthStore()
watch(
  () => auth.isLoggedIn,
  () => load(),
)
</script>

<template>
  <!-- FR-BID-01.20 A4: 왼쪽 세로 진행 표시 (두 홈 · 폭 960 이상) -->
  <HomeScrollProgress />
  <HomeMain v-if="auth.isLoggedIn" :today-count="data?.today.totalCount ?? null" />
  <HomeHero v-else :collected-at="data?.collectedAt" :today-count="data?.today.totalCount" />
  <HomeSections :data="data" :status="status" :retrying="retrying" @retry="retry" />
  <!-- FR-BID-01.14: 홈 아래 서비스 소개 · 가입 띠. FR-BID-01.18: 로그인 메인도 같은 소개를 두고 가입 띠만 뺀다 -->
  <HomeIntro :cta="!auth.isLoggedIn" />
</template>

<style>
/* FR-BID-01.16 · FR-BID-01.20 A3 구역 높이: 폭 960 · 높이 700 이상에서만 구역마다 한 화면, 내용은 세로 가운데.
   헤더(v-app-bar)가 위에 고정이라 구역 높이는 「화면 높이 − 헤더」로 두어 구역 경계가 화면 경계와 맞게 한다 (min-height라 내용이 길면 늘어난다).
   내용이 화면보다 길면 그 구역 안에서는 자유롭게 스크롤된다. 작은 화면(360 포함)은 내용 높이 그대로 */
@media (min-width: 960px) and (min-height: 700px) {
  .home-snap {
    display: flex;
    flex-direction: column;
    justify-content: center;
    min-height: calc(100svh - var(--header-h));
  }
}

/* 구역 넘김(scroll-snap · 부드러운 스크롤)은 움직임 줄이기를 고르지 않은 경우에만. CSS만 쓰고 wheel 이벤트는 가로채지 않는다.
   푸터는 end에 맞춰 맨 아래까지 내려갈 수 있다 */
@media (min-width: 960px) and (min-height: 700px) and (prefers-reduced-motion: no-preference) {
  html.home-snap-root {
    scroll-snap-type: y mandatory;
    scroll-behavior: smooth;
    scroll-padding-top: var(--header-h);
  }

  .home-snap {
    scroll-snap-align: start;
  }

  html.home-snap-root .app-footer {
    scroll-snap-align: end;
  }
}
</style>
