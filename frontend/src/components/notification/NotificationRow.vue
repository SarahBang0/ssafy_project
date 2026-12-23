<script setup>
// 알림 한 줄: 안 읽음 점 · 종류 칩 · 문구 · 시간 (· ›)
// 문장은 알림함 · 헤더 종 목록 모두 notificationSegments로 「」 안 제목만 굵게 (FR-NOTI-02.10 · 02.11).
// page: 알림함 화면 모양(FR-NOTI-02.10) — 종류 칩 칸 고정 폭, › 세로 가운데. 헤더 종 목록은 page 없이 예전 칸 모양.
import UiChip from '@/components/ui/UiChip.vue'
import { formatExactTime, formatRelativeTime } from '@/utils/dateText'
import { notificationChip, notificationSegments } from '@/utils/notificationText'
import { ChevronRight } from '@lucide/vue'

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
      <span class="noti-row__text">
        <template v-for="(part, index) in notificationSegments(item)" :key="index">
          <strong v-if="part.bold" class="noti-row__title">{{ part.text }}</strong>
          <template v-else>{{ part.text }}</template>
        </template>
      </span>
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
      :icon="ChevronRight"
      size="20"
      aria-hidden="true"
    />
  </button>
</template>

<style scoped>
/* 펼침 창 모양(page 없음, FR-BID-01.65): 오른쪽 여백 20 · 왼쪽 16 (머리 「알림」과 같은 선).
   안 읽음 점은 흐름 밖에서 왼쪽 여백 안에 둔다 */
.noti-row {
  position: relative;
  display: flex;
  width: 100%;
  align-items: flex-start;
  gap: 10px;
  padding: 12px 20px 12px 16px;
  text-align: left;
}

/* 알림함(page) 줄 바탕은 아래 ::before가 그린다 (FR-NOTI-02.12) */
.noti-row--unread:not(.noti-row--page) {
  background: var(--bg);
}

/* 안 읽은 줄은 바탕이 --bg라 칩이 묻힌다: 칩 바탕은 흰색 (FR-BID-01.65 7번) */
.noti-row--unread :deep(.ui-chip) {
  background: var(--white);
}

/* 점 세로 위치: 줄 위 여백 12 + 칩 높이(27)의 가운데 - 점 반지름 3 */
.noti-row__dot {
  position: absolute;
  top: 22px;
  left: 5px;
  width: 6px;
  height: 6px;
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

/* 낱말 중간(음절 사이)에서 줄을 바꾸지 않는다. 화면보다 긴 낱말만 끊는다 */
.noti-row__text {
  font-size: var(--fs-small);
  word-break: keep-all;
  overflow-wrap: anywhere;
}

/* FR-NOTI-02.10 · 02.11: 알림함과 헤더 종 목록 모두 「」 안 제목만 굵게 (안 읽은 줄도 같다, 안 읽음은 점 · 배경으로만) */
.noti-row__title {
  font-weight: 700;
}

.noti-row__chip-col {
  display: flex;
  flex: 0 0 auto;
}

/* 펼침 창: 시간은 문장 아래 오른쪽 (FR-BID-01.65 3번) */
.noti-row:not(.noti-row--page) .noti-row__time {
  align-self: flex-end;
}

/* 알림함 모양 (FR-BID-01.65 8번): 줄을 목록 왼쪽 · 오른쪽 여백(--noti-bleed, NotificationsView가 정함)까지 넓히고
   종류 칩은 목록 왼쪽 끝(제목 「알림」과 같은 선)에서 시작한다. 점은 왼쪽 여백 안.
   칩 칸은 가장 긴 종류 이름 「관심 기관」 폭(5칸 = 70px), 칩 칸과 문장 사이 8px이라 문장 시작선이 모든 줄에서 같다.
   › 자리는 예전과 같게 오른쪽 padding에 여백을 더한다 */
.noti-row--page {
  gap: 8px;
  width: calc(100% + 2 * var(--noti-bleed, 0px));
  margin-inline: calc(-1 * var(--noti-bleed, 0px));
  padding-inline: var(--noti-bleed, 0px) calc(var(--noti-bleed, 0px) + 14px);
  /* ::before 바탕이 줄 내용 뒤, 부모 바탕 앞에 오게 */
  isolation: isolate;
}

/* FR-NOTI-02.12: 줄 바탕은 따로 깐 층이다. 목록 폭 안은 고르고, 양옆으로 넘친 구간(--noti-bleed)은 바깥으로 갈수록 투명하다.
   mask는 이 층에만 걸려 글자 · 칩 · 점 · › · 초점 테두리는 흐려지지 않는다 */
.noti-row--page::before {
  --noti-row-fade: linear-gradient(
    to right,
    transparent 0,
    rgb(0 0 0 / 0.16) calc(var(--noti-bleed, 0px) * 0.3),
    rgb(0 0 0 / 0.84) calc(var(--noti-bleed, 0px) * 0.7),
    #000 var(--noti-bleed, 0px),
    #000 calc(100% - var(--noti-bleed, 0px)),
    rgb(0 0 0 / 0.84) calc(100% - var(--noti-bleed, 0px) * 0.7),
    rgb(0 0 0 / 0.16) calc(100% - var(--noti-bleed, 0px) * 0.3),
    transparent 100%
  );

  content: '';
  position: absolute;
  inset: 0;
  z-index: -1;
  background: transparent;
  pointer-events: none;
  transition: background-color 120ms;
  -webkit-mask-image: var(--noti-row-fade);
  mask-image: var(--noti-row-fade);
}

.noti-row--page.noti-row--unread::before {
  background: var(--bg);
}

.noti-row--page :deep(.ui-chip) {
  transition: background-color 120ms;
}

/* 마우스를 올린 줄만 흰 바탕. 안 읽은 줄의 흰 칩은 묻히지 않게 --bg (터치에서는 누른 뒤 남지 않게 뺀다) */
@media (hover: hover) {
  .noti-row--page:hover::before {
    background: var(--white);
  }

  .noti-row--page.noti-row--unread:hover :deep(.ui-chip) {
    background: var(--bg);
  }
}

.noti-row--page .noti-row__dot {
  left: calc(var(--noti-bleed, 0px) / 2 - 3px);
}

.noti-row--page .noti-row__chip-col {
  width: calc(var(--fs-chip) * 5);
}

/* › 는 줄의 세로 가운데 */
.noti-row--page .noti-row__arrow {
  align-self: center;
  flex: 0 0 auto;
}

@media (max-width: 599.98px) {
  .noti-row--page {
    padding-right: calc(var(--noti-bleed, 0px) + 10px);
  }
}

.noti-row__time {
  color: var(--mute);
  font-size: var(--fs-chip);
}
</style>
