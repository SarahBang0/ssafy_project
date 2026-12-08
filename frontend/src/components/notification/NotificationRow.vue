<script setup>
// 알림 한 줄: 안 읽음 점 · 종류 칩 · 문구 · 시간 (· ›)
import UiChip from '@/components/ui/UiChip.vue'
import { formatExactTime, formatRelativeTime } from '@/utils/dateText'
import { notificationChip, notificationMessage } from '@/utils/notificationText'

defineProps({
  item: { type: Object, required: true },
  now: { type: Date, required: true },
  arrow: { type: Boolean, default: false },
})
defineEmits(['open'])
</script>

<template>
  <button
    type="button"
    class="noti-row"
    :class="{ 'noti-row--unread': !item.read }"
    @click="$emit('open', item)"
  >
    <span class="noti-row__dot" aria-hidden="true" />
    <span v-if="!item.read" class="d-sr-only">안 읽음</span>
    <UiChip>{{ notificationChip(item) }}</UiChip>
    <span class="noti-row__body">
      <span class="noti-row__text">{{ notificationMessage(item) }}</span>
      <time
        class="noti-row__time"
        :datetime="item.createdAt"
        :title="formatExactTime(item.createdAt)"
      >
        {{ formatRelativeTime(item.createdAt, now) }}
      </time>
    </span>
    <v-icon v-if="arrow" icon="mdi-chevron-right" size="18" aria-hidden="true" />
  </button>
</template>

<style scoped>
.noti-row {
  display: flex;
  width: 100%;
  align-items: flex-start;
  gap: 10px;
  padding: 12px 14px;
  text-align: left;
}

.noti-row--unread {
  background: var(--bg);
}

.noti-row__dot {
  flex: 0 0 6px;
  height: 6px;
  margin-top: 8px;
  border-radius: 50%;
}

.noti-row--unread .noti-row__dot {
  background: var(--danger);
}

.noti-row__body {
  display: flex;
  flex: 1;
  flex-direction: column;
  min-width: 0;
}

.noti-row__text {
  font-size: var(--fs-small);
  overflow-wrap: anywhere;
}

.noti-row--unread .noti-row__text {
  font-weight: 700;
}

.noti-row__time {
  color: var(--mute);
  font-size: var(--fs-chip);
}
</style>
