<script setup>
// 팔로워·팔로잉 목록의 회사 한 줄: 첫 글자 원 · 회사명› · 업종·지역 · (최근 글) · 팔로우 버튼
// 버튼이 성공하면 change({ companyId, following })를 올린다 (목록이 값을 적어 두게, BUG-1373)
import { computed } from 'vue'

import FollowButton from '@/components/follow/FollowButton.vue'
import UiAvatar from '@/components/ui/UiAvatar.vue'
import { ChevronRight } from '@lucide/vue'

const props = defineProps({
  // { companyId, companyName, industry, regionName, following, latestPostTitle }
  company: { type: Object, required: true },
  showLatestPost: { type: Boolean, default: false },
  confirmUnfollow: { type: Boolean, default: false },
})
defineEmits(['navigate', 'change'])

// 회원이 모두 탈퇴한 회사 줄은 서버가 이름을 「탈퇴한 회사」로 준다 (내 팔로잉에만 남음, 서버 FOLLOW.md 정한 것 5번).
// 회사 화면이 404라 링크 없이 이름만 보인다.
const WITHDRAWN_NAME = '탈퇴한 회사'
const withdrawn = computed(() => props.company.companyName === WITHDRAWN_NAME)

// 업종 · 지역 중 있는 것만 (서버는 없으면 null, 「탈퇴한 회사」 줄은 둘 다 null, FR-FOLLOW-01.5)
const subLine = computed(() =>
  [props.company.industry, props.company.regionName].filter((value) => value).join(' · '),
)
</script>

<template>
  <div class="company-row">
    <UiAvatar :name="company.companyName" />
    <div class="company-row__text">
      <span v-if="withdrawn" class="font-weight-bold ui-sub">{{ company.companyName }}</span>
      <router-link
        v-else
        :to="`/companies/${company.companyId}`"
        class="ui-link font-weight-bold"
        @click="$emit('navigate')"
      >
        {{ company.companyName }}
        <v-icon :icon="ChevronRight" size="16" aria-hidden="true" />
      </router-link>
      <p v-if="subLine" class="text-caption ui-sub">{{ subLine }}</p>
      <p v-if="showLatestPost && company.latestPostTitle" class="text-caption ui-sub">
        최근 글: {{ company.latestPostTitle }}
      </p>
    </div>
    <FollowButton
      :company-id="company.companyId"
      :company-name="company.companyName"
      :following="company.following"
      :confirm-unfollow="confirmUnfollow"
      small
      @change="$emit('change', { companyId: company.companyId, following: $event.following })"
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
