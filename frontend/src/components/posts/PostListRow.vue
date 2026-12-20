<script setup>
// 게시판 글 목록의 한 줄 (FR-BOARD-02.4·02.9 M4, 공고 칩 FR-BOARD-03.7, 댓글 수 FR-BOARD-04.14).
// FR-MYPAGE-02.4: 게시판 목록(PostListView)과 「내 활동」 글 탭이 함께 쓰려고 PostListView에서 그대로 떼어 냈다.
// item: 07 「글 목록」 items[] 한 줄 · now: 상대 시각 기준(Date)
import { Link } from '@lucide/vue'

import UiChip from '@/components/ui/UiChip.vue'
import { formatExactTime, formatRelativeTime } from '@/utils/dateText'
import {
  postAuthorName as authorName,
  postCategoryLabel as categoryLabel,
} from '@/utils/postRowText'

defineProps({
  item: { type: Object, required: true },
  now: { type: Date, required: true },
})

// FR-BOARD-03.7 목록 한 줄의 공고 칩. bid: { bidNoticeNo, title, status } (03.2 bid와 같은 키), 공고가 없으면 null.
// 객체이고 title이 빈 글자가 아닌 문자열일 때만 칩을 그린다. 취소(CANCELED)면 툴팁 · 읽기 글자에 「취소됨」.
// 서버 FR-BOARD-03.8(#1225, PR #1232)이 develop에 들어와 실제 응답으로 bid(연결 · null) · 관련 글 목록의 같은 bid를 확인했다 (2026-12-10).
function bidChipOf(item) {
  const bid = item?.bid
  if (!bid || typeof bid !== 'object' || typeof bid.title !== 'string') return null
  const title = bid.title.trim()
  if (!title) return null
  const canceled = bid.status === 'CANCELED'
  return {
    tooltip: canceled ? `${title} · 취소됨` : title,
    label: canceled ? `공고 연결: ${title}, 취소됨` : `공고 연결: ${title}`,
  }
}
</script>

<template>
  <li class="post-list-view__row">
    <router-link :to="`/posts/${item.postId}`" class="post-list-view__link">
      <!-- FR-BOARD-02.9 M4: 분류 배지는 공고 목록의 분류 · 협상 칩과 같은 UiChip(soft) 크기, 줄 안 세로 가운데.
           600 이상은 왼쪽 칸 가운데, 360은 제목 위 제목과 같은 시작선 -->
      <span class="post-list-view__category d-flex justify-start justify-sm-center">
        <UiChip v-if="categoryLabel(item.category)" tone="soft" class="post-list-view__badge">
          {{ categoryLabel(item.category) }}
        </UiChip>
      </span>
      <span class="post-list-view__body">
        <span class="d-flex align-center ga-2">
          <span class="post-list-view__title text-truncate">
            {{ item.title }}
          </span>
          <!-- FR-BOARD-03.7 공고 칩: 줄 링크 안의 글자라 따로 가지 않는다. 마우스를 올리면 공고 제목 -->
          <span
            v-if="bidChipOf(item)"
            class="post-list-view__bid flex-0-0"
            data-testid="post-bid-chip"
          >
            <v-icon :icon="Link" size="16" aria-hidden="true" />
            <span aria-hidden="true">공고</span>
            <span class="d-sr-only">{{ bidChipOf(item).label }}</span>
            <v-tooltip activator="parent" location="top" :text="bidChipOf(item).tooltip" />
          </span>
          <!-- FR-BOARD-04.14 댓글 수: 0이면 숨기고, 제목이 길면 제목이 줄고 수는 남는다 -->
          <span
            v-if="item.commentCount > 0"
            class="post-list-view__comment-count flex-0-0"
            data-testid="post-comment-count"
          >
            <span class="d-sr-only">댓글 </span>[{{ item.commentCount }}]
          </span>
        </span>
        <span class="post-list-view__meta d-block mt-1">
          <span class="post-list-view__author">{{ authorName(item.author) }}</span>
          <span>
            ·
            <time :datetime="item.createdAt" :title="formatExactTime(item.createdAt)">
              {{ formatRelativeTime(item.createdAt, now) }}
            </time>
          </span>
        </span>
      </span>
    </router-link>
  </li>
</template>

<style scoped>
.post-list-view__row {
  border-bottom: 1px solid var(--line);
}

/* 왼쪽 분류 칸(시안 108) + 제목 · 글쓴이 줄 */
.post-list-view__link {
  display: grid;
  grid-template-columns: 108px minmax(0, 1fr);
  align-items: center;
  min-width: 0;
  padding: 18px 8px;
  color: inherit;
  text-decoration: none;
}

.post-list-view__body {
  min-width: 0;
}

.post-list-view__title {
  min-width: 0;
  font-size: var(--fs-card-title);
  font-weight: 700;
  color: var(--ink);
}

/* FR-BOARD-03.7 공고 칩: 모서리 4 · 옅은 청록 바탕 (03.5 「연결된 공고」 칩을 줄인 모양) */
.post-list-view__bid {
  display: inline-flex;
  align-items: center;
  gap: 2px;
  padding: 1px 6px;
  border-radius: var(--radius-sm);
  background: var(--accent-soft);
  color: var(--accent-strong);
  font-size: var(--fs-small);
  font-weight: 600;
  white-space: nowrap;
}

.post-list-view__comment-count {
  font-size: var(--fs-small);
  color: var(--mute);
}

.post-list-view__meta {
  font-size: var(--fs-meta);
  color: var(--mute);
}

.post-list-view__author {
  font-weight: 700;
  color: var(--ink);
}

/* 360: 분류 칸은 제목 위로 */
@media (max-width: 599.98px) {
  .post-list-view__link {
    grid-template-columns: minmax(0, 1fr);
    gap: 6px;
  }
}
</style>
