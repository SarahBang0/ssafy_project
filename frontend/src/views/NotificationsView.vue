<script setup>
// FR-NOTI-02 알림함 `/me/notifications` (와이어프레임 E1). 줄을 누르면 읽음 + 해당 화면.
// 「공고」 · 「커뮤니티」 탭은 서버 거르기(group=BID · COMMUNITY, FR-NOTI-02.7)로 전체 알림에서 쪽을 나눈다 (FR-NOTI-02.6).
import { computed, ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'

import { getNotifications } from '@/api/notifications'
import ListPagination from '@/components/ListPagination.vue'
import RetryNotice from '@/components/RetryNotice.vue'
import NotificationRow from '@/components/notification/NotificationRow.vue'
import UiButton from '@/components/ui/UiButton.vue'
import UiChip from '@/components/ui/UiChip.vue'
import UiEmpty from '@/components/ui/UiEmpty.vue'
import UiTabs from '@/components/ui/UiTabs.vue'
import { useNotificationStore } from '@/stores/notifications'
import { notificationTarget } from '@/utils/notificationText'
import { Settings } from '@lucide/vue'

// FR-BID-01.65 9번: 한 쪽 12개
const PAGE_SIZE = 12
// 탭 → 서버 group 값 (전체는 group 없음)
const TABS = [
  { key: 'all', label: '전체', group: undefined },
  { key: 'bid', label: '공고', group: 'BID' },
  { key: 'community', label: '커뮤니티', group: 'COMMUNITY' },
]

const store = useNotificationStore()
const router = useRouter()
const route = useRoute()

// BUG-1732 (FR-BID-01.41 1번, D-118): 탭은 주소 ?tab=(bid · community)로 연다. 없거나 모르는 값은 「전체」(주소는 고치지 않는다).
// 탭을 누르면 router.replace로 주소를 바꾼다 (「전체」는 tab 키를 뺀다).
const tab = computed({
  get: () => {
    const key = route.query.tab
    return TABS.some((t) => t.key === key && key !== 'all') ? key : 'all'
  },
  set: (key) => {
    const query = { ...route.query }
    if (key === 'all') delete query.tab
    else query.tab = key
    router.replace({ query })
  },
})
const page = ref(1)
const body = ref(null)
const failed = ref(false)
const readError = ref(false)
const now = ref(new Date())
let latest = 0

async function load() {
  const seq = ++latest
  const current = tab.value
  body.value = null
  failed.value = false
  now.value = new Date()
  try {
    const group = TABS.find((t) => t.key === current)?.group
    const result = await getNotifications({ page: page.value, size: PAGE_SIZE, group })
    if (seq !== latest) return
    body.value = result
  } catch {
    if (seq === latest) failed.value = true
  }
}

store.refresh()
watch([tab, page], ([nextTab], [prevTab] = []) => {
  // 탭을 바꾸면 1쪽부터 (쪽이 바뀌면 이 watch가 한 번 더 돈다)
  if (prevTab !== undefined && nextTab !== prevTab && page.value !== 1) {
    page.value = 1
    return
  }
  load()
})
load()

const items = computed(() => body.value?.items ?? [])

async function openItem(item) {
  if (!item.read) {
    store.markRead(item.id, item.type)
    body.value = {
      ...body.value,
      items: body.value.items.map((row) => (row.id === item.id ? { ...row, read: true } : row)),
    }
  }
  const target = notificationTarget(item)
  if (target) router.push(target)
}

async function readAll() {
  readError.value = false
  try {
    await store.markAllRead()
    if (body.value) {
      body.value = {
        ...body.value,
        items: body.value.items.map((row) => ({ ...row, read: true })),
      }
    }
  } catch {
    readError.value = true
  }
}
</script>

<template>
  <!-- 마이페이지 띠 · LNB(알림 · 내 정보) · 내 이름 상자는 SectionShell이 그린다 (route meta.section 'mypage', FR-USER-03.16) -->
  <div class="noti">
    <div class="d-flex align-center ga-3 mb-2">
      <h1 class="noti__title">알림</h1>
      <UiChip v-if="store.unreadCount" tone="deep">안 읽음 {{ store.unreadCount }}</UiChip>
      <router-link
        to="/me/notifications/settings"
        class="noti__gear ml-auto d-inline-flex align-center justify-center"
        aria-label="알림 설정"
      >
        <v-icon :icon="Settings" size="20" aria-hidden="true" />
      </router-link>
    </div>
    <p v-if="readError" role="alert" class="ui-danger text-body-2">읽음 처리하지 못했습니다</p>
    <!-- FR-NOTI-02.12: 목록은 탭 아래 선에 바로 붙고, 불러오는 중 · 실패 · 빈 화면 문구만 간격 12 -->
    <UiTabs v-model="tab" :tabs="TABS" label="알림 구분" :class="{ 'mb-3': !items.length }">
      <!-- FR-BID-01.65 10번: 「모두 읽음」은 탭 줄 오른쪽 끝 -->
      <template #end>
        <UiButton class="noti-read-all" small :disabled="!store.unreadCount" @click="readAll">
          모두 읽음
        </UiButton>
      </template>
    </UiTabs>

    <RetryNotice v-if="failed" message="알림을 불러오지 못했습니다" @retry="load" />
    <p v-else-if="!body" role="status" class="ui-sub">알림을 불러오는 중입니다</p>
    <UiEmpty v-else-if="items.length === 0" message="알림이 없습니다" />
    <template v-else>
      <div class="noti__board">
        <ul class="ui-list">
          <li v-for="item in items" :key="item.id">
            <NotificationRow :item="item" :now="now" arrow page @open="openItem" />
          </li>
        </ul>
      </div>
      <div class="d-flex justify-center">
        <ListPagination
          :page="page"
          :size="body.size"
          :total-count="body.totalCount"
          @update:page="page = $event"
        />
      </div>
    </template>
  </div>
</template>

<style scoped>
.noti__title {
  font-size: var(--fs-page-title);
  font-weight: 700;
  color: var(--ink);
}

/* FR-NOTI-02.10 3번 · 02.12: 줄 바탕이 목록보다 양옆 24px 넓게 깔릴 자리 (줄 안 글자 자리는 그대로, 360은 화면 폭 안: 바깥 여백 16까지만).
   뒤의 흰 판은 02.12에서 없앴다 */
.noti__board {
  --noti-bleed: min(24px, var(--page-gutter));
  margin-inline: calc(-1 * var(--noti-bleed));
  padding-inline: var(--noti-bleed);
}

/* FR-NOTI-02.12: 탭 아래 선이 있어 알림함 목록의 윗선은 없다 */
.noti__board .ui-list {
  border-top: 0;
}

/* FR-NOTI-02.12: 탭 글자와 세로 가운데를 맞춘다. 글자 가운데는 줄 바닥에서 14 + 글줄(글자 크기 × 1.5)의 반,
   버튼(높이 28) 가운데는 아래 여백 + 14라서 아래 여백 = 글자 크기 × 0.75다 (17px면 12.75, 14px면 10.5) */
.noti-read-all {
  margin-bottom: calc(var(--fs-tab) * 0.75);
}

/* FR-NOTI-04.7 알림 설정으로 가는 톱니 (아이콘만, 누르는 칸 40x40) */
.noti__gear {
  width: 40px;
  height: 40px;
  color: var(--sub);
  text-decoration: none;
  border-radius: var(--radius-md);
}

.noti__gear:hover {
  color: var(--ink);
}

.noti__gear:focus-visible {
  outline: 2px solid var(--accent-strong);
  outline-offset: 2px;
}
</style>
