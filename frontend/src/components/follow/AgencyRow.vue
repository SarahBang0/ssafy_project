<script setup>
// 관심 기관 목록의 기관 한 줄 (FR-FOLLOW-03.10): 첫 글자 원 · 기관명› · 「MM/DD 팔로우」 · 팔로잉 버튼
import { computed } from 'vue'

import AgencyFollowButton from '@/components/follow/AgencyFollowButton.vue'
import UiAvatar from '@/components/ui/UiAvatar.vue'
import { formatMonthDay } from '@/utils/dateText'
import { ChevronRight } from '@lucide/vue'

const props = defineProps({
  // { agencyCode, agencyName, followedAt }
  agency: { type: Object, required: true },
  following: { type: Boolean, default: true },
})
const emit = defineEmits(['change'])

// 날짜를 읽을 수 없으면 빈 글자라 그 줄을 그리지 않는다
const followedDate = computed(() => formatMonthDay(props.agency.followedAt))

function onChange({ following }) {
  emit('change', { agencyCode: props.agency.agencyCode, following })
}
</script>

<template>
  <div class="agency-row">
    <UiAvatar :name="agency.agencyName" />
    <div class="agency-row__text">
      <router-link
        :to="`/agencies/${encodeURIComponent(agency.agencyCode)}`"
        class="ui-link font-weight-bold"
      >
        {{ agency.agencyName }}
        <v-icon :icon="ChevronRight" size="16" aria-hidden="true" />
      </router-link>
      <p v-if="followedDate" class="text-caption ui-sub">{{ followedDate }} 팔로우</p>
    </div>
    <AgencyFollowButton
      :agency-code="agency.agencyCode"
      :agency-name="agency.agencyName"
      :following="following"
      small
      @change="onChange"
    />
  </div>
</template>

<style scoped>
.agency-row {
  display: flex;
  align-items: center;
  gap: 12px;
  padding: 12px 4px;
}

.agency-row__text {
  flex: 1;
  min-width: 0;
  overflow-wrap: anywhere;
}
</style>
