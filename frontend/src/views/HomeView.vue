<script setup>
import HomeHero from '@/components/HomeHero.vue'
import HomeSections from '@/components/HomeSections.vue'

// FR-BID-01.11 홈 — 껍데기. 아직 API를 부르지 않고 로딩 상태만 그린다. 구현은 Green 단계에서 한다.
</script>

<template>
  <HomeHero />
  <HomeSections :data="null" status="loading" />
</template>
