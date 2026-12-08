<script setup>
// 「우리 회사」 왼쪽 메뉴 (와이어프레임 E4). 지금은 관심 기업 화면만 쓴다.
import SideNav from '@/components/layout/SideNav.vue'
import { useAuthStore } from '@/stores/auth'

const auth = useAuthStore()

const groups = [
  { key: 'profile', title: '회사 프로필', to: '/company' },
  { key: 'conditions', title: '맞춤 조건', to: '/company/conditions' },
  { key: 'follows', title: '관심 기업', to: '/me/follows', selected: true },
]
</script>

<template>
  <SideNav title="우리 회사" :groups="groups">
    <template #footer>
      <div class="company-side__info">
        <p class="font-weight-bold">{{ auth.member?.companyName }}</p>
        <p class="ui-sub">회사 프로필은 대표만 고칠 수 있습니다</p>
      </div>
    </template>
  </SideNav>
</template>

<style scoped>
.company-side__info {
  margin-top: 12px;
  padding: 14px;
  border: 1px solid var(--line);
  border-radius: var(--radius-sm);
  font-size: 0.75rem;
  overflow-wrap: anywhere;
}
</style>
