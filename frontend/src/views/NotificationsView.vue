<script setup>
// TODO(API): GET /api/notifications에 종류 묶음 필터가 없다. 「공고」·「커뮤니티」 탭은 최근 100개를 받아 화면에서 거른다.
//
// FR-NOTI-02 알림함 `/me/notifications` (와이어프레임 E1). 줄을 누르면 읽음 + 해당 화면.
import { computed, ref, watch } from 'vue'
import { useRouter } from 'vue-router'

import { getNotifications } from '@/api/notifications'
import ListPagination from '@/components/ListPagination.vue'
import RetryNotice from '@/components/RetryNotice.vue'
import SideNav from '@/components/layout/SideNav.vue'
import NotificationRow from '@/components/notification/NotificationRow.vue'
import PageBody from '@/components/ui/PageBody.vue'
import UiButton from '@/components/ui/UiButton.vue'
import UiChip from '@/components/ui/UiChip.vue'
import UiEmpty from '@/components/ui/UiEmpty.vue'
import UiTabs from '@/components/ui/UiTabs.vue'
import { useAuthStore } from '@/stores/auth'
import { useNotificationStore } from '@/stores/notifications'
import { notificationGroup, notificationTarget } from '@/utils/notificationText'

const PAGE_SIZE = 20
const FILTER_SIZE = 100
const TABS = [
  { key: 'all', label: '전체' },
  { key: 'bid', label: '공고' },
  { key: 'community', label: '커뮤니티' },
]
const GROUPS = [
  { key: 'noti', title: '알림', to: '/me/notifications', selected: true },
  { key: 'account', title: '내 정보', to: '/me/account' },
]

const auth = useAuthStore()
const store = useNotificationStore()
const router = useRouter()

const tab = ref('all')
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
    const result = await getNotifications(
      current === 'all' ? { page: page.value, size: PAGE_SIZE } : { page: 1, size: FILTER_SIZE },
    )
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

const items = computed(() => {
  const list = body.value?.items ?? []
  return tab.value === 'all' ? list : list.filter((item) => notificationGroup(item) === tab.value)
})

async function openItem(item) {
  if (!item.read) {
    store.markRead(item.id)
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
  <PageBody>
    <template #side>
      <SideNav title="마이페이지" :groups="GROUPS">
        <template #footer>
          <div class="noti-me">
            <p class="font-weight-bold">{{ auth.member?.name }}</p>
            <p class="ui-sub">{{ auth.member?.companyName }}</p>
          </div>
        </template>
      </SideNav>
    </template>

    <div class="d-flex align-center ga-3 mb-2">
      <h1 class="text-h5 font-weight-bold">알림</h1>
      <UiChip v-if="store.unreadCount" tone="ink">안 읽음 {{ store.unreadCount }}</UiChip>
      <UiButton class="noti-read-all ml-auto" small :disabled="!store.unreadCount" @click="readAll">
        모두 읽음
      </UiButton>
    </div>
    <p v-if="readError" role="alert" class="ui-danger text-body-2">읽음 처리하지 못했습니다</p>
    <UiTabs v-model="tab" :tabs="TABS" label="알림 구분" class="mb-3" />

    <RetryNotice v-if="failed" message="알림을 불러오지 못했습니다" @retry="load" />
    <p v-else-if="!body" role="status" class="ui-sub">알림을 불러오는 중입니다</p>
    <UiEmpty v-else-if="items.length === 0" message="알림이 없습니다" />
    <template v-else>
      <ul class="ui-list">
        <li v-for="item in items" :key="item.id">
          <NotificationRow :item="item" :now="now" arrow @open="openItem" />
        </li>
      </ul>
      <p v-if="tab !== 'all'" class="text-caption ui-mute mt-2">
        최근 {{ FILTER_SIZE }}개 알림에서 고른 것입니다
      </p>
      <div v-else class="d-flex justify-center">
        <ListPagination
          :page="page"
          :size="body.size"
          :total-count="body.totalCount"
          @update:page="page = $event"
        />
      </div>
    </template>
  </PageBody>
</template>

<style scoped>
.noti-me {
  margin-top: 12px;
  padding: 14px;
  border: 1px solid var(--line);
  border-radius: var(--radius-sm);
  font-size: 0.75rem;
  overflow-wrap: anywhere;
}
</style>
