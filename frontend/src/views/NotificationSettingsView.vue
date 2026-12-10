<script setup>
// FR-NOTI-04.5 알림 설정 `/me/notifications/settings`. 종류별 켜짐 여부를 받은 순서 그대로 보인다.
// 스위치는 아직 읽기 전용이다 (누르면 바뀌게 하는 것은 FR-NOTI-04.6).
import { computed, onBeforeUnmount, ref, watch } from 'vue'

import { getNotificationSettings } from '@/api/notifications'
import RetryNotice from '@/components/RetryNotice.vue'
import UiEmpty from '@/components/ui/UiEmpty.vue'
import { useAuthStore } from '@/stores/auth'
import { notificationSettingText } from '@/utils/notificationSettingText'

const auth = useAuthStore()

const body = ref(null)
const failed = ref(false)
let latest = 0

async function load() {
  const seq = ++latest
  body.value = null
  failed.value = false
  try {
    const result = await getNotificationSettings()
    if (seq !== latest) return
    body.value = result
  } catch {
    if (seq === latest) failed.value = true
  }
}

// 화면을 떠나거나 로그아웃하면 늦게 온 응답은 그리지 않는다
onBeforeUnmount(() => {
  latest += 1
})
watch(
  () => auth.isLoggedIn,
  (loggedIn) => {
    if (!loggedIn) latest += 1
  },
)

load()

const items = computed(() => body.value?.items ?? [])
</script>

<template>
  <!-- 마이페이지 띠 · LNB · 내 이름 상자는 SectionShell이 그린다 (route meta.section 'mypage') -->
  <div class="noti-settings">
    <h1 class="noti-settings__title mb-2">알림 설정</h1>

    <RetryNotice v-if="failed" message="설정을 불러오지 못했습니다" @retry="load" />
    <p v-else-if="!body" role="status" class="ui-sub">설정을 불러오는 중입니다</p>
    <UiEmpty v-else-if="items.length === 0" message="설정할 알림이 없습니다" />
    <ul v-else class="ui-list">
      <li
        v-for="item in items"
        :key="item.type"
        class="noti-settings__row d-flex align-center ga-3 py-3"
        :data-type="item.type"
      >
        <div class="noti-settings__text">
          <div class="noti-settings__name">{{ notificationSettingText(item.type).name }}</div>
          <div v-if="notificationSettingText(item.type).description" class="ui-sub text-body-2">
            {{ notificationSettingText(item.type).description }}
          </div>
        </div>
        <v-switch
          class="ml-auto flex-grow-0"
          :model-value="item.enabled"
          :aria-label="notificationSettingText(item.type).name"
          readonly
          hide-details
          inset
        />
      </li>
    </ul>
  </div>
</template>

<style scoped>
.noti-settings__title {
  font-size: var(--fs-page-title);
  font-weight: 700;
  color: var(--ink);
}

.noti-settings__text {
  min-width: 0;
}

.noti-settings__name {
  font-weight: 700;
  color: var(--ink);
}
</style>
