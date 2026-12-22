<script setup>
// FR-FOLLOW-01 팔로우 버튼. 내 회사면 그리지 않고, 비로그인이면 로그인 화면으로 보낸다.
// 성공하면 change({ following, followerCount })를 올린다. confirmUnfollow면 취소 전에 확인 창을 띄운다.
// mock: 목 데이터의 회사라 서버를 부르지 않고 화면 상태만 바꾼다.
import { computed, nextTick, ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'

import { followCompany, unfollowCompany } from '@/api/follows'
import ConfirmDialog from '@/components/ConfirmDialog.vue'
import UiButton from '@/components/ui/UiButton.vue'
import { useAuthStore } from '@/stores/auth'
import { Check, Plus } from '@lucide/vue'

const props = defineProps({
  companyId: { type: Number, required: true },
  companyName: { type: String, default: '' },
  following: { type: Boolean, default: false },
  mock: { type: Boolean, default: false },
  confirmUnfollow: { type: Boolean, default: false },
  small: { type: Boolean, default: false },
  // FR-BOARD-01.14 C5: 글 보기처럼 눈에 덜 띄게 둘 때. 팔로우 전에도 검정 채움 대신 보조(G3) 버튼으로 보인다
  soft: { type: Boolean, default: false },
})
const emit = defineEmits(['change'])

const auth = useAuthStore()
const route = useRoute()
const router = useRouter()

const current = ref(props.following)
const busy = ref(false)
const failed = ref(false)
watch(
  () => [props.companyId, props.following],
  () => {
    current.value = props.following
    failed.value = false
    busy.value = false
  },
)

const mine = computed(() => auth.member?.companyId === props.companyId)

const confirmMounted = ref(false)
const confirmOpen = ref(false)

async function send(follow) {
  const id = props.companyId
  busy.value = true
  failed.value = false
  try {
    const result = props.mock
      ? { following: follow }
      : await (follow ? followCompany(id) : unfollowCompany(id))
    if (id !== props.companyId) return
    current.value = result.following
    confirmOpen.value = false
    emit('change', { following: result.following, followerCount: result.followerCount })
  } catch {
    if (id !== props.companyId) return
    failed.value = true
  } finally {
    if (id === props.companyId) busy.value = false
  }
}

async function onClick() {
  if (busy.value || auth.isRestoring) return
  if (!auth.isLoggedIn) {
    router.push({ path: '/login', query: { redirect: route.fullPath } })
    return
  }
  if (current.value && props.confirmUnfollow) {
    failed.value = false
    confirmMounted.value = true
    await nextTick()
    confirmOpen.value = true
    return
  }
  send(!current.value)
}
</script>

<template>
  <span v-if="!mine" class="follow">
    <UiButton
      :variant="current || soft ? 'line' : 'primary'"
      :small="small"
      class="follow__button"
      :class="{ 'ui-follow-btn': !soft, 'ui-follow-btn--on': !soft && current }"
      :aria-pressed="current"
      :aria-label="`${companyName} ${current ? '팔로잉' : '팔로우'}`.trim()"
      :aria-busy="busy ? 'true' : undefined"
      @click="onClick"
    >
      <v-icon :icon="current ? Check : Plus" size="16" class="mr-1" aria-hidden="true" />
      {{ current ? '팔로잉' : '팔로우' }}
    </UiButton>
    <span v-if="failed && !confirmOpen" role="alert" class="text-caption ui-danger ml-2">
      처리하지 못했습니다
    </span>
    <ConfirmDialog
      v-if="confirmMounted"
      v-model="confirmOpen"
      title="팔로우 취소"
      :message="`${companyName} 팔로우를 취소하시겠습니까?`"
      confirm-text="팔로우 취소"
      cancel-text="닫기"
      :busy="busy"
      :error="failed ? '처리하지 못했습니다' : ''"
      @confirm="send(false)"
    />
  </span>
</template>

<style scoped>
.follow {
  display: inline-flex;
  flex: 0 0 auto;
  align-items: center;
}
</style>
