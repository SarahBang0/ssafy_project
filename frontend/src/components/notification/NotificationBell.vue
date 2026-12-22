<script setup>
// FR-NOTI-02 헤더 종 아이콘 (와이어프레임 A2). 안 읽은 수 배지, 누르면 바로 아래에 최근 5개.
// 줄을 누르면 읽음 처리 후 해당 화면으로 가고, 바깥을 누르면 닫힌다.
import { ref, watch } from 'vue'
import { useRouter } from 'vue-router'

import { getNotifications } from '@/api/notifications'
import NotificationRow from '@/components/notification/NotificationRow.vue'
import UiChip from '@/components/ui/UiChip.vue'
import { useHeaderPop } from '@/composables/useHeaderPop'
import { useNotificationStore } from '@/stores/notifications'
import { notificationTarget } from '@/utils/notificationText'
import { Bell, ChevronRight } from '@lucide/vue'

const PREVIEW_SIZE = 5

const router = useRouter()
const store = useNotificationStore()
const { popOffset } = useHeaderPop()

const open = ref(false)
const items = ref(null)
const failed = ref(false)
const now = ref(new Date())
let latest = 0

store.refresh()

watch(open, async (value) => {
  if (!value) return
  const seq = ++latest
  items.value = null
  failed.value = false
  now.value = new Date()
  store.refresh()
  try {
    const body = await getNotifications({ page: 1, size: PREVIEW_SIZE })
    if (seq === latest) items.value = body.items
  } catch {
    if (seq === latest) failed.value = true
  }
})

function openItem(item) {
  open.value = false
  if (!item.read) store.markRead(item.id, item.type)
  const target = notificationTarget(item)
  if (target) router.push(target)
}

async function readAll() {
  try {
    await store.markAllRead()
    items.value = items.value?.map((item) => ({ ...item, read: true })) ?? null
  } catch {
    failed.value = true
  }
}
</script>

<template>
  <v-menu
    v-model="open"
    location="bottom end"
    :close-on-content-click="false"
    :offset="popOffset"
    transition="header-pop"
  >
    <template #activator="{ props }">
      <v-btn
        v-bind="props"
        icon
        variant="text"
        class="noti-bell ui-icon-hover"
        :aria-label="store.unreadCount ? `알림, 안 읽음 ${store.unreadCount}건` : '알림'"
        title="알림"
      >
        <!-- FR-BID-01.68: 종의 둥근 윗부분이 보이게 위로 4px, 오른쪽으로 2px 옮긴다. 왼쪽 시작점이 고정이라 길어지면 오른쪽으로만 늘어난다 -->
        <v-badge
          :offset-x="-2"
          :offset-y="-4"
          :model-value="store.unreadCount > 0"
          :content="store.unreadCount > 99 ? '99+' : store.unreadCount"
          color="error"
        >
          <v-icon :icon="Bell" size="24" />
        </v-badge>
      </v-btn>
    </template>

    <v-card class="noti-panel" max-width="calc(100vw - 24px)">
      <div class="noti-panel__head">
        <strong>알림</strong>
        <UiChip v-if="store.unreadCount" tone="ink">안 읽음 {{ store.unreadCount }}</UiChip>
        <button
          type="button"
          class="noti-panel__read-all"
          :disabled="!store.unreadCount"
          @click="readAll"
        >
          모두 읽음
        </button>
      </div>
      <p v-if="failed" role="alert" class="noti-panel__state ui-danger">
        알림을 처리하지 못했습니다
      </p>
      <p v-else-if="!items" role="status" class="noti-panel__state">불러오는 중입니다</p>
      <p v-else-if="items.length === 0" class="noti-panel__state">새 알림이 없습니다</p>
      <ul v-if="items?.length" class="noti-panel__list">
        <li v-for="item in items" :key="item.id">
          <NotificationRow :item="item" :now="now" @open="openItem" />
        </li>
      </ul>
      <router-link to="/me/notifications" class="noti-panel__all" @click="open = false">
        알림 전체 보기
        <v-icon :icon="ChevronRight" size="16" aria-hidden="true" />
      </router-link>
    </v-card>
  </v-menu>
</template>

<style scoped>
/* 종 위 안 읽은 수 (FR-BID-01.68): 「글자 14px 미만 없음」(FR-BID-01.20 A1)은 이 숫자만 예외. 이유(지은 댓글 95):
   14px 글자 · 22px 바탕이 24px 종에 비해 너무 크다. 같은 수는 창의 「안 읽음 n」과 읽기 이름으로도 알 수 있다.
   흰 2px는 box-shadow라 빨간 부분은 16px로 남는다 */
.noti-bell :deep(.v-badge__badge) {
  min-width: 16px;
  height: 16px;
  padding: 0 3px;
  border-radius: 8px;
  box-shadow: 0 0 0 2px var(--white);
  font-size: 10px;
  font-weight: 700;
  line-height: 1;
}

/* 디자인 시안 v2 A2 377:4052 (FR-USER-02.11): 1920 프레임 폭 430, 떠 있는 창은 그림자 */
.noti-panel {
  width: var(--noti-panel);
  border-radius: var(--radius-md);
  box-shadow: var(--shadow-float);
}

/* FR-BID-01.65 바뀜 2: 위 scoped 그림자는 Vuetify VMenu.css(.v-menu > .v-overlay__content > .v-card)의 기본 그림자에 진다.
   메뉴는 body로 옮겨 그려지므로 전역 선택자에 클래스를 하나 더 붙여 프로필 상자(AppHeader)와 같은 --shadow-float를 준다 */
:global(.v-menu > .v-overlay__content > .v-card.noti-panel) {
  border-radius: var(--radius-md);
  box-shadow: var(--shadow-float);
}

.noti-panel__head {
  display: flex;
  align-items: center;
  gap: 8px;
  padding: 14px 16px;
  border-bottom: 1px solid var(--line);
}

.noti-panel__read-all {
  margin-left: auto;
  color: var(--sub);
  font-size: var(--fs-meta);
}

.noti-panel__read-all:disabled {
  color: var(--placeholder);
}

.noti-panel__state {
  padding: 20px 16px;
  color: var(--sub);
  font-size: var(--fs-small);
  text-align: center;
}

.noti-panel__list {
  padding: 0;
  list-style: none;
}

.noti-panel__list li {
  border-bottom: 1px solid var(--line);
}

.noti-panel__all {
  display: block;
  padding: 12px;
  color: var(--ink);
  font-size: var(--fs-small);
  font-weight: 700;
  text-align: center;
  text-decoration: none;
}
</style>
