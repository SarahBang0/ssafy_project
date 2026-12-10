<script setup>
import { computed } from 'vue'
import { useRoute } from 'vue-router'

import ChatWidget from '@/components/chat/ChatWidget.vue'
import AppFooter from '@/components/layout/AppFooter.vue'
import AppHeader from '@/components/layout/AppHeader.vue'
import BackToTop from '@/components/layout/BackToTop.vue'
import SectionShell from '@/components/layout/SectionShell.vue'
import SiteBackdrop from '@/components/layout/SiteBackdrop.vue'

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
  </v-app>
</template>

<style scoped>
/* FR-BID-01.32 2: 600 미만은 본문 아래에 챗봇 높이 + 여백만큼 빈자리를 둬 마지막 줄(스위치 등)을 챗봇이 가리지 않는다 */
@media (max-width: 599.98px) {
  .app-main {
    padding-bottom: calc(var(--chatbot-size) + var(--chatbot-edge) + 12px) !important;
  }
}
</style>
