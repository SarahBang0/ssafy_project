<script setup>
// FR-NOTI-04.5 알림 설정 `/me/notifications/settings`. 종류별 켜짐 여부를 받은 순서 그대로 보인다.
// FR-NOTI-04.6 스위치를 누르면 그 종류 하나만 바로 바꾸고(낙관적 갱신) PUT한다. 실패하면 되돌린다.
// FR-NOTI-04.7 키보드로 누르면 요청 중 스위치가 disabled가 되어 초점이 body로 빠진다. 요청이 끝나면 그 스위치로 초점을 돌린다.
import { computed, nextTick, onBeforeUnmount, ref, watch } from 'vue'

import ApiError from '@/api/ApiError'
import { getNotificationSettings, updateNotificationSetting } from '@/api/notifications'
import RetryNotice from '@/components/RetryNotice.vue'
import UiEmpty from '@/components/ui/UiEmpty.vue'
import { useAuthStore } from '@/stores/auth'
import { notificationSettingText } from '@/utils/notificationSettingText'

const auth = useAuthStore()

const body = ref(null)
const failed = ref(false)
// 요청 중인 종류와 줄 아래 문구 ('revisit' 다시 켤 때 안내 · 'failed' 실패). 줄마다 하나만 둔다
const busy = ref({})
const notices = ref({})
// 다시 켜면 아직 조건에 맞는 공고가 다음 확인 때 알림으로 올 수 있는 종류
const REVISIT_TYPES = ['PRE_SPEC_BID_OPENED', 'WATCH_DEADLINE', 'WATCH_CHANGED', 'WATCH_CANCELED']
let latest = 0

async function load() {
  const seq = ++latest
  body.value = null
  failed.value = false
  busy.value = {}
  notices.value = {}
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

async function toggle(item, next) {
  const type = item.type
  notices.value = {}
  if (busy.value[type]) return
  const seq = latest
  const before = item.enabled
  item.enabled = next
  busy.value = { ...busy.value, [type]: true }
  // 이 스위치에 초점이 있었으면 기억해 둔다 (요청이 끝난 뒤 body에 있을 때만 돌려준다)
  const active = document.activeElement
  const focused =
    active instanceof HTMLInputElement && active.closest('[data-type]')?.dataset.type === type
      ? active
      : null
  try {
    const result = await updateNotificationSetting(type, next)
    if (seq !== latest) return
    item.enabled = result.enabled
    if (!before && result.enabled && REVISIT_TYPES.includes(type)) {
      notices.value = { ...notices.value, [type]: 'revisit' }
    }
  } catch (e) {
    if (seq !== latest) return
    item.enabled = before
    // 401은 http.js가 로그인으로 보낸다. 실패 문구는 띄우지 않는다
    if (!(e instanceof ApiError && e.status === 401)) {
      notices.value = { ...notices.value, [type]: 'failed' }
    }
  } finally {
    if (seq === latest) {
      busy.value = { ...busy.value, [type]: false }
      if (focused) {
        await nextTick()
        const now = document.activeElement
        if (focused.isConnected && (!now || now === document.body)) focused.focus()
      }
    }
  }
}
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
        :aria-busy="busy[item.type] ? 'true' : undefined"
      >
        <div class="noti-settings__text">
          <div class="noti-settings__name">{{ notificationSettingText(item.type).name }}</div>
          <div v-if="notificationSettingText(item.type).description" class="ui-sub text-body-2">
            {{ notificationSettingText(item.type).description }}
          </div>
          <p v-if="notices[item.type] === 'failed'" role="alert" class="ui-danger text-body-2 mt-1">
            설정을 바꾸지 못했습니다
          </p>
          <p
            v-else-if="notices[item.type] === 'revisit'"
            role="status"
            class="ui-sub text-body-2 mt-1"
          >
            다시 켜면 아직 조건에 맞는 공고는 다음 확인 때 알림이 올 수 있습니다
          </p>
        </div>
        <v-switch
          class="ml-auto flex-0-0"
          :model-value="item.enabled"
          :aria-label="notificationSettingText(item.type).name"
          :disabled="!!busy[item.type]"
          hide-details
          inset
          @update:model-value="toggle(item, $event)"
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
