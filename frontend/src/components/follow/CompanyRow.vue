<script setup>
// 팔로워·팔로잉 목록의 회사 한 줄: 첫 글자 원 · 회사명› · 업종·지역 · (최근 글) · 팔로우 버튼
import FollowButton from '@/components/follow/FollowButton.vue'
import UiAvatar from '@/components/ui/UiAvatar.vue'

defineProps({
  // { companyId, companyName, industry, regionName, following, latestPostTitle }
  company: { type: Object, required: true },
  showLatestPost: { type: Boolean, default: false },
  confirmUnfollow: { type: Boolean, default: false },
  mock: { type: Boolean, default: false },
})
defineEmits(['navigate'])
</script>

<template>
  <div class="company-row">
    <UiAvatar :name="company.companyName" />
    <div class="company-row__text">
      <router-link
        :to="{
          path: `/companies/${company.companyId}`,
          state: { companyName: company.companyName },
        }"
        class="ui-link font-weight-bold"
        @click="$emit('navigate')"
      >
        {{ company.companyName }}
        <v-icon icon="mdi-chevron-right" size="16" aria-hidden="true" />
      </router-link>
      <p class="text-caption ui-sub">{{ company.industry }} · {{ company.regionName }}</p>
      <p v-if="showLatestPost && company.latestPostTitle" class="text-caption ui-sub">
        최근 글: {{ company.latestPostTitle }}
      </p>
    </div>
    <FollowButton
      :company-id="company.companyId"
      :company-name="company.companyName"
      :following="company.following"
      :confirm-unfollow="confirmUnfollow"
      :mock="mock"
      small
    />
  </div>
</template>

<style scoped>
.company-row {
  display: flex;
  align-items: center;
  gap: 12px;
  padding: 12px 4px;
}

.company-row__text {
  flex: 1;
  min-width: 0;
  overflow-wrap: anywhere;
}
</style>
