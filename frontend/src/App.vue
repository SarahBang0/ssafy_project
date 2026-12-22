<script setup>
import { computed } from 'vue'
import { useRoute } from 'vue-router'

import ChatWidget from '@/components/chat/ChatWidget.vue'
import AppFooter from '@/components/layout/AppFooter.vue'
import AppHeader from '@/components/layout/AppHeader.vue'
import BackToTop from '@/components/layout/BackToTop.vue'
import SectionShell from '@/components/layout/SectionShell.vue'
import SiteBackdrop from '@/components/layout/SiteBackdrop.vue'
import UiToast from '@/components/ui/UiToast.vue'
import WatchRemoveHost from '@/components/watch/WatchRemoveHost.vue'

// 공고 · 입찰 관리 · 우리 회사 화면은 묶음 머리띠 + LNB 틀 안에 그린다 (FR-MYPAGE-01.7, 라우트 meta.section)
const route = useRoute()
const section = computed(() => route.meta.section)
</script>

<template>
  <v-app>
    <!-- FR-MYPAGE-01.18 모든 화면 뒤 배경 그래픽 (빛 덩어리 · 궤도 선 · 빛 점) -->
    <SiteBackdrop />
    <AppHeader />
    <v-main class="app-main">
      <SectionShell v-if="section" :section="section">
        <router-view />
      </SectionShell>
      <router-view v-else />
    </v-main>
    <AppFooter />
    <!-- FR-BID-01.32 3 맨 위로 (챗봇 왼쪽) -->
    <BackToTop />
    <!-- FR-AI-01 오른쪽 아래 챗봇 -->
    <ChatWidget />
    <!-- FR-BID-01.64 4번 토스트: 한 곳에서만 그린다 (문구는 stores/toast.js) -->
    <UiToast />
    <!-- FR-WATCH-01.10 하트의 찜 해제 확인 창: 한 곳에서만 그린다 -->
    <WatchRemoveHost />
  </v-app>
</template>
