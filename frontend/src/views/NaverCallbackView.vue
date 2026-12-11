<script setup>
// 네이버 로그인에서 돌아오는 화면 /auth/naver/callback (FR-USER-10.18).
// 동작은 공용 돌아오는 화면(OAuthCallback)에 있고, 이 화면은 네이버 설정값만 넘긴다 (FR-USER-10.19).
import OAuthCallback from '@/components/auth/OAuthCallback.vue'
import { NAVER_CALLBACK_PROVIDER } from '@/components/auth/naverCallbackProvider'
</script>

<template>
  <OAuthCallback :provider="NAVER_CALLBACK_PROVIDER" />
</template>
