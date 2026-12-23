<script setup>
// FR-NOTI-04.5 알림 설정 `/me/notifications/settings`. 종류별 켜짐 여부를 받은 순서 그대로 보인다.
// FR-NOTI-04.6 스위치를 누르면 그 종류 하나만 바로 바꾸고(낙관적 갱신) PUT한다. 실패하면 되돌린다.
// FR-NOTI-04.7 키보드로 누르면 요청 중 스위치가 disabled가 되어 초점이 body로 빠진다. 요청이 끝나면 그 스위치로 초점을 돌린다.
// FR-USER-07.24 「구성원 합류」(MEMBER_JOINED) 줄은 기업 대표에게만 보인다. 회원 종류를 받기 전에는 자리만 잡고 가린다.
// FR-NOTI-04.8 디자이너 검수: 얇은 스위치(트랙 36×20 · 손잡이 16 · 누르는 영역 40) · 줄 글자 17/15/14px.
// FR-NOTI-04.9 폭 960 미만에서는 이름 15 · 설명 14 · 묶음 제목 14px.
import { computed, nextTick, onBeforeUnmount, ref, watch } from 'vue'

import ApiError from '@/api/ApiError'
import { getNotificationSettings, updateNotificationSetting } from '@/api/notifications'
import RetryNotice from '@/components/RetryNotice.vue'
import UiEmpty from '@/components/ui/UiEmpty.vue'
import { useAuthStore } from '@/stores/auth'
import { notificationGroup } from '@/utils/notificationText'
import { memberJoinedSetting, notificationSettingText } from '@/utils/notificationSettingText'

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

const memberJoined = computed(() => memberJoinedSetting(auth))
const items = computed(() =>
  (body.value?.items ?? []).filter(
    (item) => item.type !== 'MEMBER_JOINED' || memberJoined.value !== 'hide',
  ),
)
// FR-BID-01.65 11번: 알림함 탭과 같은 묶음 「공고」 → 「커뮤니티」 → (서버가 모르는 종류가 있을 때만) 「기타」. 묶음 안 순서는 서버가 준 순서
const GROUPS = [
  { key: 'bid', title: '공고' },
  { key: 'community', title: '커뮤니티' },
  { key: null, title: '기타' },
]
const groups = computed(() =>
  GROUPS.map((group) => ({
    ...group,
    items: items.value.filter((item) => notificationGroup(item) === group.key),
  })).filter((group) => group.items.length > 0),
)
const pendingRow = (item) => item.type === 'MEMBER_JOINED' && memberJoined.value === 'pending'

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
    <template v-else>
      <section v-for="group in groups" :key="group.key ?? 'etc'" class="noti-settings__group">
        <h2 :id="`noti-settings-group-${group.key ?? 'etc'}`" class="noti-settings__group-title">
          {{ group.title }}
        </h2>
        <ul class="ui-list" :aria-labelledby="`noti-settings-group-${group.key ?? 'etc'}`">
          <li
            v-for="item in group.items"
            :key="item.type"
            class="noti-settings__row d-flex align-center ga-3"
            :class="{ 'noti-settings__row--pending': pendingRow(item) }"
            :data-type="item.type"
            :aria-busy="busy[item.type] ? 'true' : undefined"
          >
            <div class="noti-settings__text">
              <div class="noti-settings__name">{{ notificationSettingText(item.type).name }}</div>
              <div
                v-if="notificationSettingText(item.type).description"
                class="noti-settings__desc ui-sub"
              >
                {{ notificationSettingText(item.type).description }}
              </div>
              <p
                v-if="notices[item.type] === 'failed'"
                role="alert"
                class="noti-settings__notice ui-danger mt-1"
              >
                설정을 바꾸지 못했습니다
              </p>
              <p
                v-else-if="notices[item.type] === 'revisit'"
                role="status"
                class="noti-settings__notice ui-sub mt-1"
              >
                다시 켜면 아직 조건에 맞는 공고는 다음 확인 때 알림이 올 수 있습니다
              </p>
            </div>
            <v-switch
              class="noti-settings__switch ml-auto flex-0-0"
              color="var(--accent)"
              :ripple="false"
              :model-value="item.enabled"
              :aria-label="notificationSettingText(item.type).name"
              :disabled="!!busy[item.type]"
              hide-details
              inset
              @update:model-value="toggle(item, $event)"
            />
          </li>
        </ul>
      </section>
    </template>
  </div>
</template>

<style scoped>
/* FR-USER-07.24: 회원 종류를 받기 전 「구성원 합류」 줄은 자리만 잡고 가린다 (07.11과 같은 방식, 낭독기 · 초점에서도 빠진다) */
.noti-settings__row--pending {
  visibility: hidden;
}

.noti-settings__title {
  font-size: var(--fs-page-title);
  font-weight: 700;
  color: var(--ink);
}

/* FR-BID-01.65 11번: 묶음 제목은 줄 이름(17px 500)보다 작은 16px · 묶음 사이 24px */
.noti-settings__group {
  margin-top: 24px;
}

.noti-settings__group:first-of-type {
  margin-top: 0;
}

.noti-settings__group-title {
  margin-bottom: 4px;
  font-size: var(--fs-body);
  font-weight: 700;
  color: var(--sub);
}

.noti-settings__text {
  min-width: 0;
}

/* 줄 글자 (FR-NOTI-04.8 디자이너 검수): 이름 17 Medium · 설명 15 · 안내 · 실패 14. 위아래 여백은 12 → 14 */
.noti-settings__row {
  padding-block: 14px;
}

.noti-settings__name {
  font-size: 17px;
  font-weight: 500;
  line-height: 1.4;
  color: var(--ink);
}

.noti-settings__desc {
  margin-top: 2px;
  font-size: 15px;
  line-height: 1.5;
}

.noti-settings__notice {
  font-size: var(--fs-small);
  line-height: 1.5;
}

/* 얇은 스위치 (FR-NOTI-04.8): Vuetify inset 알약(52×32)을 트랙 36×20 · 손잡이 16으로 줄인다.
   누르는 영역(손잡이 둘레 input)은 40×40을 둔다. 켜짐 --accent · 꺼짐 --border · 요청 중 흐리게 · 키보드 초점 링 */
.noti-settings__switch :deep(.v-selection-control) {
  min-height: 40px;
}

.noti-settings__switch :deep(.v-selection-control .v-selection-control__wrapper) {
  width: 40px;
  height: 40px;
  justify-content: center;
}

.noti-settings__switch :deep(.v-selection-control .v-selection-control__input) {
  width: 40px;
  height: 40px;
  transform: translateX(-8px);
}

.noti-settings__switch
  :deep(.v-selection-control.v-selection-control--dirty .v-selection-control__input) {
  transform: translateX(8px);
}

/* 둥근 마우스 올림 · 초점 그림자는 두지 않는다 (초점은 트랙 링으로 보인다) */
.noti-settings__switch :deep(.v-selection-control .v-selection-control__input::before) {
  display: none;
}

.noti-settings__switch :deep(.v-selection-control .v-switch__track) {
  width: 36px;
  min-width: 36px;
  height: 20px;
  padding: 0;
  border-radius: var(--radius-lg);
  background-color: var(--border);
  opacity: 1;
}

/* 켜짐은 요청 중(disabled)에도 청록을 둔다 (Vuetify는 disabled면 color를 뗀다) */
.noti-settings__switch :deep(.v-selection-control.v-selection-control--dirty .v-switch__track) {
  background-color: var(--accent);
}

.noti-settings__switch :deep(.v-selection-control .v-switch__thumb) {
  width: 16px;
  height: 16px;
  transform: none;
  background-color: var(--white);
  box-shadow: 0 1px 2px color-mix(in srgb, var(--ink) 25%, transparent);
}

.noti-settings__switch :deep(.v-selection-control--disabled) {
  opacity: 0.45;
}

.noti-settings__switch :deep(.v-selection-control--focus-visible .v-switch__track) {
  outline: 2px solid var(--accent-deep);
  outline-offset: 2px;
}

/* FR-NOTI-04.9: 폭 960 미만은 줄 글자를 줄인다 (이름 15 · 설명 14 · 묶음 제목 14) */
@media (max-width: 959.98px) {
  .noti-settings__name {
    font-size: 15px;
  }

  .noti-settings__desc {
    font-size: 14px;
  }

  .noti-settings__group-title {
    font-size: 14px;
  }
}
</style>
