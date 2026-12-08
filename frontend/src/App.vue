<script setup>
import ChatWidget from '@/components/chat/ChatWidget.vue'
import AppFooter from '@/components/layout/AppFooter.vue'
import AppHeader from '@/components/layout/AppHeader.vue'
</script>

<template>
  <v-app>
    <AppHeader />
    <v-main>
      <router-view />
    </v-main>
    <AppFooter />
    <!-- FR-AI-01 오른쪽 아래 챗봇 -->
    <ChatWidget />
  </v-app>
</template>
