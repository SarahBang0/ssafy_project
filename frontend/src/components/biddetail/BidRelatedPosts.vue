<script setup>
// FR-BID-04.2 공고 상세 「해당 공고 관련 게시물」 (디자인 시안 v2 377:5114). 변경 내역 아래.
// GET /api/bids/{bidNo}/posts?size=5로 최신 5개와 전체 건수(totalCount)를 받는다. 더 보기 · 쪽 넘기기는 없다.
// 한 줄: 분류 칩 · 제목 · 댓글 수(0이면 숨김), 오른쪽 「회사명 · 상대 날짜」. 줄 전체가 /posts/<postId> 링크다.
// 분류 이름 · 글쓴이(탈퇴한 회원) · 상대 날짜는 게시판 목록과 같은 코드(utils/postRowText · formatRelativeTime)다.
// 없으면 「아직 관련 게시물이 없습니다」. 실패하면 이 구역에만 문구와 「다시 시도」를 보이고 공고 상세 나머지는 그대로다.
// 다 불러오면 loaded(totalCount)를 올리고, 불러오는 중 · 실패면 loaded(null)이다 (FR-BID-03.19부터 상세 탭 줄은 숫자를 쓰지 않는다).
// 시안의 「글쓰기」 링크는 범위 밖이라 넣지 않는다 (BOARD.md FR-BOARD-03 범위 밖 「이 공고로 글쓰기」).
import { ref, shallowRef, watch } from 'vue'

import { getBidPosts } from '@/api/bids'
import RetryNotice from '@/components/RetryNotice.vue'
import UiChip from '@/components/ui/UiChip.vue'
import UiSectionHead from '@/components/ui/UiSectionHead.vue'
import { formatExactTime, formatRelativeTime } from '@/utils/dateText'
import { postAuthorName, postCategoryLabel } from '@/utils/postRowText'

const PAGE_SIZE = 5

const props = defineProps({
  bidNo: { type: String, required: true },
})
const emit = defineEmits(['loaded'])

const body = shallowRef(null)
const failed = ref(false)
const retrying = ref(false)
const now = ref(new Date()) // 상대 날짜 기준. 응답을 받을 때 한 번 잡는다
let latest = 0

async function load() {
  const seq = ++latest
  // 「다시 시도」 중에는 실패 안내를 두고 버튼만 막는다 (RetryNotice retrying)
  if (!retrying.value) {
    failed.value = false
    body.value = null
  }
  emit('loaded', null)
  try {
    const result = await getBidPosts(props.bidNo, { size: PAGE_SIZE })
    if (seq !== latest) return
    now.value = new Date()
    failed.value = false
    body.value = result
    emit('loaded', result?.totalCount ?? 0)
  } catch {
    if (seq !== latest) return
    body.value = null
    failed.value = true
  } finally {
    if (seq === latest) retrying.value = false
  }
}

function retry() {
  retrying.value = true
  load()
}

watch(() => props.bidNo, load, { immediate: true })
</script>

<template>
  <section id="bid-posts" class="bid-posts" aria-label="해당 공고 관련 게시물">
    <!-- FR-BID-03.19 2번(배포 검수 52): 제목 옆 개수 숫자 없음 -->
    <UiSectionHead title="해당 공고 관련 게시물" />
    <RetryNotice
      v-if="failed"
      message="관련 게시물을 불러오지 못했습니다"
      :retrying="retrying"
      @retry="retry"
    />
    <p v-else-if="!body" role="status" class="ui-sub">불러오는 중입니다</p>
    <ul v-else class="bid-posts__list">
      <li v-if="!body.items?.length" class="bid-posts__empty ui-sub">
        아직 관련 게시물이 없습니다
      </li>
      <li v-for="item in body.items ?? []" :key="item.postId">
        <router-link :to="`/posts/${item.postId}`" class="bid-posts__row">
          <UiChip v-if="postCategoryLabel(item.category)" tone="soft" class="bid-posts__chip">
            <span class="d-sr-only">[</span>{{ postCategoryLabel(item.category)
            }}<span class="d-sr-only">]</span>
          </UiChip>
          <span class="bid-posts__head">
            <span class="bid-posts__title">{{ item.title }}</span>
            <span
              v-if="item.commentCount > 0"
              class="bid-posts__comments"
              data-testid="bid-post-comment-count"
              ><span class="d-sr-only">댓글 </span>[{{ item.commentCount }}]</span
            >
          </span>
          <span class="bid-posts__meta">
            <span>{{ postAuthorName(item.author) }}</span>
            <span aria-hidden="true"> · </span>
            <time :datetime="item.createdAt" :title="formatExactTime(item.createdAt)">{{
              formatRelativeTime(item.createdAt, now)
            }}</time>
          </span>
        </router-link>
      </li>
    </ul>
  </section>
</template>

<style scoped>
/* FR-BID-03.22 Z1-1: 이 구역 12~16px 글자 +2px (칩 · 불러오는 중 글 포함) */
.bid-posts {
  font-size: calc(var(--fs-body) + 2px);
}

.bid-posts :deep(.ui-chip) {
  font-size: calc(var(--fs-chip) + 2px);
}

.bid-posts__list {
  list-style: none;
  border-top: 1px solid var(--line);
}

.bid-posts__list > li {
  border-bottom: 1px solid var(--line);
}

.bid-posts__empty {
  padding: 20px 12px;
  font-size: calc(var(--fs-small) + 2px);
}

.bid-posts__row {
  display: flex;
  align-items: center;
  gap: 14px;
  padding: 14px 12px;
  color: var(--ink);
  text-decoration: none;
}

.bid-posts__row:hover {
  background: var(--white);
}

.bid-posts__row:hover .bid-posts__title {
  text-decoration: underline;
}

.bid-posts__row:focus-visible {
  outline: 2px solid var(--accent);
  outline-offset: -2px;
}

.bid-posts__chip {
  font-weight: 500;
}

.bid-posts__head {
  display: flex;
  flex: 1 1 auto;
  align-items: center;
  gap: 6px;
  min-width: 0;
}

.bid-posts__title {
  min-width: 0;
  overflow: hidden;
  font-size: calc(var(--fs-body) + 2px);
  font-weight: 500;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.bid-posts__comments {
  flex: 0 0 auto;
  font-size: calc(var(--fs-small) + 2px);
  color: var(--mute);
}

.bid-posts__meta {
  flex: 0 0 auto;
  font-size: calc(var(--fs-meta) + 2px);
  color: var(--sub);
  white-space: nowrap;
}

/* 360: 칩 · 제목 줄 아래에 「회사명 · 날짜」 */
@media (max-width: 599.98px) {
  .bid-posts__row {
    flex-wrap: wrap;
    gap: 6px 10px;
  }

  .bid-posts__head {
    flex-basis: calc(100% - 90px);
  }

  .bid-posts__meta {
    flex-basis: 100%;
  }
}
</style>
