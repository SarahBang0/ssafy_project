<script setup>
// 구글 로그인에서 돌아오는 화면 /auth/google/callback (FR-USER-10.8 · 10.16).
// 동작은 공용 돌아오는 화면(OAuthCallback)에 있고, 이 화면은 구글 설정값만 넘긴다 (FR-USER-10.19).
import OAuthCallback from '@/components/auth/OAuthCallback.vue'
import { GOOGLE_CALLBACK_PROVIDER } from '@/components/auth/googleCallbackProvider'
</script>

<template>
  <OAuthCallback :provider="GOOGLE_CALLBACK_PROVIDER" />
</template>
