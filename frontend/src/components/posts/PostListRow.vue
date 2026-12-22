<script setup>
// 게시판 글 목록의 한 줄 (FR-BOARD-02.4·02.9 M4, 공고 칩 FR-BOARD-03.7, 댓글 수 FR-BOARD-04.14).
// FR-MYPAGE-02.4: 게시판 목록(PostListView)과 「내 활동」 글 탭이 함께 쓰려고 PostListView에서 그대로 떼어 냈다.
// FR-BOARD-02.10: 600 이상은 분류 · 제목 · 글쓴이 · 작성일 네 열(머리글 줄 없음), 600 미만은 분류 → 제목 → 「글쓴이 · 작성일」로 쌓는다.
// FR-MYPAGE-01.32: 날짜는 오른쪽 맞춤, 960 미만의 댓글 수는 제목 칸 오른쪽 끝.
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
           FR-BOARD-02.10 3번: 모든 폭에서 줄 왼쪽에 붙는다 -->
      <span class="post-list-view__category d-flex justify-start">
        <UiChip v-if="categoryLabel(item.category)" tone="soft" class="post-list-view__badge">
          {{ categoryLabel(item.category) }}
        </UiChip>
      </span>
      <span class="post-list-view__body d-flex align-center ga-3">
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
      <!-- 600 이상에서는 이 상자를 없는 것처럼(display: contents) 두어 글쓴이 · 작성일이 각자 열이 된다 -->
      <span class="post-list-view__meta">
        <span class="post-list-view__author text-truncate" :title="authorName(item.author)">
          {{ authorName(item.author) }}
        </span>
        <span class="post-list-view__date">
          <span class="post-list-view__dot" aria-hidden="true">·</span>
          <time :datetime="item.createdAt" :title="formatExactTime(item.createdAt)">
            {{ formatRelativeTime(item.createdAt, now) }}
          </time>
        </span>
      </span>
    </router-link>
  </li>
</template>

<style scoped>
.post-list-view__row {
  border-bottom: 1px solid var(--line);
}

/* FR-BOARD-02.10: 분류 · 제목 · 글쓴이 · 작성일. 줄마다 따로인 그리드라 제목 말고는 고정 폭이어야 줄끼리 맞는다 */
.post-list-view__link {
  display: grid;
  grid-template-columns: 80px minmax(0, 1fr) 160px 88px;
  column-gap: 16px;
  align-items: center;
  min-width: 0;
  padding: 18px 8px;
  color: inherit;
  text-decoration: none;
}

.post-list-view__body {
  min-width: 0;
  padding-right: 8px; /* 열 간격 16 + 8 = 글쓴이까지 24 */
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
  display: contents;
  font-size: var(--fs-meta);
  color: var(--mute);
}

.post-list-view__author {
  min-width: 0;
  font-weight: 700;
  color: var(--ink);
}

/* FR-MYPAGE-01.32 4-1: 날짜의 오른쪽 끝을 줄마다 맞춘다 (600 미만은 글쓴이 뒤에 이어지는 글자라 영향이 없다) */
.post-list-view__date {
  text-align: right;
  white-space: nowrap;
}

.post-list-view__dot {
  display: none;
}

/* 1280 미만은 본문이 좁아 제목 자리를 더 남긴다 */
@media (max-width: 1279.98px) {
  .post-list-view__link {
    grid-template-columns: 80px minmax(0, 1fr) 120px 88px;
    column-gap: 12px;
  }

  .post-list-view__body {
    padding-right: 12px;
  }
}

/* FR-MYPAGE-01.32 4-2: 댓글 수는 제목 길이와 상관없이 제목 칸의 오른쪽 끝에 둔다 (공고 칩은 제목 옆) */
@media (max-width: 959.98px) {
  .post-list-view__comment-count {
    margin-left: auto;
  }
}

/* 360: 분류 → 제목 → 글쓴이 · 작성일로 쌓는다. 긴 회사 이름은 줄이고 작성일은 남긴다 */
@media (max-width: 599.98px) {
  .post-list-view__link {
    grid-template-columns: minmax(0, 1fr);
    row-gap: 6px;
  }

  .post-list-view__body {
    padding-right: 0;
  }

  .post-list-view__meta {
    display: flex;
    gap: 4px;
    min-width: 0;
  }

  .post-list-view__date {
    flex: 0 0 auto;
  }

  .post-list-view__dot {
    display: inline;
    margin-right: 4px;
  }
}
</style>
