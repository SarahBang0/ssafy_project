<script setup>
import { onMounted, ref, watch } from 'vue'

import { getHome } from '@/api/home'
import HomeHero from '@/components/HomeHero.vue'
import HomeIntro from '@/components/home/HomeIntro.vue'
import HomeMain from '@/components/home/HomeMain.vue'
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
  <HomeMain v-if="auth.isLoggedIn" />
  <HomeHero v-else :collected-at="data?.collectedAt" :today-count="data?.today.totalCount" />
  <HomeSections :data="data" :status="status" :retrying="retrying" @retry="retry" />
  <!-- FR-BID-01.14: 비로그인 홈 아래 서비스 소개 · 가입 띠 -->
  <HomeIntro v-if="!auth.isLoggedIn" />
</template>
