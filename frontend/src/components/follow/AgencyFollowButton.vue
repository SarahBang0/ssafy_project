<script setup>
// FR-FOLLOW-03.9 기관 팔로우 버튼. 비로그인이면 로그인 화면으로 보내고, 취소는 확인 창 없이 바로 한다.
// 성공하면 change({ following })를 올린다. 실패는 상태를 그대로 두고 문구만 보인다.
// 동작은 회사 FollowButton(FOLLOW-01)과 같고, 기관 상세의 「리뷰 쓰기」가 강조 버튼이라 둘 다 테두리 버튼이다.
// FR-REVIEW-06.6: 색은 회사 버튼과 같은 공용 클래스 ui-follow-btn(tokens.css)이 정한다.
import { ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'

import { followAgency, unfollowAgency } from '@/api/agencies'
import UiButton from '@/components/ui/UiButton.vue'
import { useAuthStore } from '@/stores/auth'
import { Check, Plus } from '@lucide/vue'

const props = defineProps({
  agencyCode: { type: String, required: true },
  agencyName: { type: String, default: '' },
  following: { type: Boolean, default: false },
  small: { type: Boolean, default: false },
})
const emit = defineEmits(['change'])

const auth = useAuthStore()
const route = useRoute()
const router = useRouter()

const current = ref(props.following)
const busy = ref(false)
const failed = ref(false)
watch(
  () => [props.agencyCode, props.following],
  () => {
    current.value = props.following
    failed.value = false
    busy.value = false
  },
)

async function send(follow) {
  const code = props.agencyCode
  busy.value = true
  failed.value = false
  try {
    const result = await (follow ? followAgency(code) : unfollowAgency(code))
    if (code !== props.agencyCode) return
    current.value = result.following
    emit('change', { following: result.following })
  } catch {
    if (code !== props.agencyCode) return
    failed.value = true
  } finally {
    if (code === props.agencyCode) busy.value = false
  }
}

function onClick() {
  if (busy.value || auth.isRestoring) return
  if (!auth.isLoggedIn) {
    router.push({ path: '/login', query: { redirect: route.fullPath } })
    return
  }
  send(!current.value)
}
</script>

<template>
  <span class="agency-follow">
    <UiButton
      variant="line"
      :small="small"
      class="agency-follow__button ui-follow-btn"
      :class="{ 'ui-follow-btn--on': current }"
      :aria-pressed="current"
      :aria-label="`${agencyName} ${current ? '팔로잉' : '팔로우'}`.trim()"
      :aria-busy="busy ? 'true' : undefined"
      @click="onClick"
    >
      <v-icon :icon="current ? Check : Plus" size="16" class="mr-1" aria-hidden="true" />
      {{ current ? '팔로잉' : '팔로우' }}
    </UiButton>
    <span v-if="failed" role="alert" class="text-caption ui-danger ml-2">
      처리하지 못했습니다
    </span>
  </span>
</template>

<style scoped>
.agency-follow {
  display: inline-flex;
  flex: 0 0 auto;
  align-items: center;
}
</style>
