<script setup>
// 알림 한 줄: 안 읽음 점 · 종류 칩 · 문구 · 시간 (· ›)
// page: 알림함 화면 모양(FR-NOTI-02.10) — 종류 칩 칸 고정 폭, 「」 안 제목만 굵게, › 세로 가운데. 헤더 종 목록은 page 없이 예전 모양.
import UiChip from '@/components/ui/UiChip.vue'
import { formatExactTime, formatRelativeTime } from '@/utils/dateText'
import {
  notificationChip,
  notificationMessage,
  notificationSegments,
} from '@/utils/notificationText'

defineProps({
  item: { type: Object, required: true },
  now: { type: Date, required: true },
  arrow: { type: Boolean, default: false },
  page: { type: Boolean, default: false },
})
defineEmits(['open'])
</script>

<template>
  <button
    type="button"
    class="noti-row"
    :class="{ 'noti-row--unread': !item.read, 'noti-row--page': page }"
    @click="$emit('open', item)"
  >
    <span class="noti-row__dot" aria-hidden="true" />
    <span v-if="!item.read" class="d-sr-only">안 읽음</span>
    <span class="noti-row__chip-col"
      ><UiChip>{{ notificationChip(item) }}</UiChip></span
    >
    <span class="noti-row__body">
      <span v-if="page" class="noti-row__text">
        <template v-for="(part, index) in notificationSegments(item)" :key="index">
          <strong v-if="part.bold" class="noti-row__title">{{ part.text }}</strong>
          <template v-else>{{ part.text }}</template>
        </template>
      </span>
      <span v-else class="noti-row__text">{{ notificationMessage(item) }}</span>
      <time
        class="noti-row__time"
        :datetime="item.createdAt"
        :title="formatExactTime(item.createdAt)"
      >
        {{ formatRelativeTime(item.createdAt, now) }}
      </time>
    </span>
    <v-icon
      v-if="arrow"
      class="noti-row__arrow"
      icon="mdi-chevron-right"
      size="18"
      aria-hidden="true"
    />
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

.noti-row--unread:not(.noti-row--page) .noti-row__text {
  font-weight: 700;
}

/* FR-NOTI-02.10: 알림함은 「」 안 제목만 굵게 (안 읽은 줄도 같다, 안 읽음은 점으로만) */
.noti-row__title {
  font-weight: 700;
}

.noti-row__chip-col {
  display: flex;
  flex: 0 0 auto;
}

/* 가장 긴 종류 이름 「관심 기관」(4글자 + 띄어쓰기)이 들어가는 폭: 칩 글자 4.5칸 + 칩 안쪽 여백 · 테두리 18px.
   모든 줄의 문장 첫 글자가 같은 세로선에 선다 */
.noti-row--page .noti-row__chip-col {
  width: calc(var(--fs-chip) * 4.5 + 18px);
}

/* › 는 줄의 세로 가운데 */
.noti-row--page .noti-row__arrow {
  align-self: center;
  flex: 0 0 auto;
}

/* 360: 칩 칸은 그대로 두고 줄 안 여백만 줄여 문장 폭을 지킨다 */
@media (max-width: 599.98px) {
  .noti-row--page {
    gap: 8px;
    padding-inline: 10px;
  }
}

.noti-row__time {
  color: var(--mute);
  font-size: var(--fs-chip);
}
</style>
