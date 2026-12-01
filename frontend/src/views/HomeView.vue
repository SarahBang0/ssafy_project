<script setup>
import { onMounted, ref } from 'vue'

import { getHome } from '@/api/home'
import HomeHero from '@/components/HomeHero.vue'
import HomeSections from '@/components/HomeSections.vue'

// FR-BID-01.11 홈: 들어올 때마다 getHome을 한 번 부른다 (캐시 없음).
// 실패하면 구역 자리에 오류 안내(토스트 없음). 「다시 시도」는 오류 상태에서만 다시 부르고,
// 부르는 동안 status는 error 그대로 두고 retrying으로 버튼만 막는다.
const status = ref('loading')
const data = ref(null)
const retrying = ref(false)

async function load() {
  try {
    data.value = await getHome()
    status.value = 'ready'
  } catch {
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
</script>

<template>
  <HomeHero :collected-at="data?.collectedAt" :today-count="data?.today.totalCount" />
  <HomeSections :data="data" :status="status" :retrying="retrying" @retry="retry" />
</template>
