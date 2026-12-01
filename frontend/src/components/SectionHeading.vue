<script setup>
// 홈 구역 머리: 가운데 정렬 굵은 제목 + 짧은 밑줄 + 소제목 (FR-BID-01.10).
defineProps({
  title: { type: String, required: true },
  subtitle: { type: String, default: '' },
})
</script>

<template>
  <header class="section-heading text-center mb-8">
    <h2 class="text-h5 font-weight-bold">{{ title }}</h2>
    <v-divider length="40" thickness="2" color="grey-darken-4" class="mx-auto my-3 opacity-100" />
    <p v-if="subtitle" class="text-body-2 text-medium-emphasis">{{ subtitle }}</p>
  </header>
</template>
