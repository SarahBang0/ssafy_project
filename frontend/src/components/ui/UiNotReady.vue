<script setup>
// 가짜 데이터 구역을 끈 상태(utils/mockMode.js)에서 그 자리에 보이는 빈 상태
import UiEmpty from '@/components/ui/UiEmpty.vue'
</script>

<template>
  <UiEmpty message="준비 중입니다" data-testid="not-ready" />
</template>
