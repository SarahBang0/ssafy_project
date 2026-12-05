<script setup>
// FR-BOARD-04.8 글 보기 아래 댓글 구역. 글 보기 화면이 postId만 주고 부른다.
// 글 번호가 바뀌면 getComments로 다시 부르고, 늦게 온 앞 글의 응답은 버린다 (요청 번호).
// 「댓글 N」의 N은 응답 commentCount다.
// FR-BOARD-04.9 목록 아래 쪽 줄(ListPagination, 20개씩)을 더했다. 쪽을 누르면 그 쪽을 부르고(주소는 그대로),
// 「댓글 N」 머리로 스크롤한다. 쪽을 부르는 동안은 머리·쪽 줄을 두고 목록 자리만 자리 표시다.
// 빠르게 바꾸면 마지막 요청만 반영하고, 받은 쪽이 비었는데 totalCount가 있으면 마지막 쪽을 저절로 부른다.
// 1쪽은 늘 page 없이 부른다. 글 번호가 바뀌면 1쪽부터다.
// 쪽을 부르는 동안 자리 표시가 앞 목록의 높이(min-height)를 지킨다. 본문이 짧은 글을 큰 창에서 볼 때
// 목록이 줄어 페이지가 창보다 짧아지면 브라우저가 스크롤을 0으로 되돌려 머리 스크롤이 깨지기 때문이다.
import { onBeforeUnmount, ref, watch } from 'vue'

import { getComments } from '@/api/comments'
import ListPagination from '@/components/ListPagination.vue'
import PostCommentItem from '@/components/posts/PostCommentItem.vue'

const props = defineProps({
  postId: { type: [Number, String], required: true },
})

const PAGE_SIZE = 20 // 서버가 늘 20개씩 준다 (07 「댓글 목록」)

// 'loading'(처음 여는 중) | 'ready' | 'error'
const phase = ref('loading')
const comments = ref(null)
const retrying = ref(false)
const page = ref(1) // 지금 보는(부르는) 쪽
const pageLoading = ref(false) // 머리·쪽 줄을 둔 채 다른 쪽을 부르는 중
const headRef = ref(null)
const listRef = ref(null) // 그려진 목록(또는 빈 안내). 쪽을 바꾸기 직전 높이를 잰다
const heldHeight = ref(null) // 부르는 동안 자리 표시가 지키는 높이(px). 응답·글 번호 변경에 푼다

let latestRequest = 0 // 요청마다 올리는 번호. 마지막 번호의 응답만 반영한다

// 쪽을 부른다. 1쪽은 page 없이 부른다. 받은 쪽이 비었는데 totalCount가 있으면 마지막 쪽을 한 번 더 부른다.
function load(postId, requestedPage) {
  const requestId = ++latestRequest
  getComments(postId, requestedPage > 1 ? requestedPage : undefined).then(
    (body) => {
      if (requestId !== latestRequest) return
      const lastPage = Math.ceil(body.totalCount / PAGE_SIZE)
      if (body.items.length === 0 && body.totalCount > 0 && requestedPage !== lastPage) {
        page.value = lastPage
        load(postId, lastPage)
        return
      }
      comments.value = body
      phase.value = 'ready'
      pageLoading.value = false
      heldHeight.value = null
      retrying.value = false
    },
    () => {
      if (requestId !== latestRequest) return
      comments.value = null
      phase.value = 'error'
      pageLoading.value = false
      heldHeight.value = null
      retrying.value = false
    },
  )
}

watch(
  () => props.postId,
  (postId) => {
    retrying.value = false
    pageLoading.value = false
    heldHeight.value = null
    phase.value = 'loading'
    comments.value = null
    page.value = 1
    load(postId, 1)
  },
  { immediate: true },
)

function retry() {
  retrying.value = true
  load(props.postId, page.value)
}

function changePage(next) {
  if (next === page.value) return
  page.value = next
  if (!pageLoading.value) heldHeight.value = listRef.value?.getBoundingClientRect().height ?? null // 두 번째엔 자리 표시라 처음 잰 값을 쓴다
  pageLoading.value = true
  headRef.value?.scrollIntoView?.({ block: 'start' }) // 응답을 기다리기 전에 머리로 올린다
  load(props.postId, next)
}

onBeforeUnmount(() => {
  latestRequest++ // 떠난 뒤에 온 응답은 버린다
})
</script>

<template>
  <section class="post-comments mt-8">
    <div v-if="phase === 'error'" class="text-center py-8">
      <div role="alert">
        <p class="text-body-1 mb-4">댓글을 불러오지 못했어요</p>
      </div>
      <v-btn color="grey-darken-4" :disabled="retrying" :loading="retrying" @click="retry">
        다시 시도
      </v-btn>
    </div>

    <template v-else>
      <h3 v-if="phase === 'ready'" ref="headRef" class="post-comments__head text-subtitle-1 mb-3">
        <span class="font-weight-bold">댓글</span>
        <span class="font-weight-bold ml-1">{{ comments.commentCount }}</span>
      </h3>

      <template v-if="phase === 'loading' || pageLoading">
        <div role="status">
          <span class="d-sr-only">댓글을 불러오는 중이에요</span>
        </div>
        <div
          class="post-comments__list"
          aria-hidden="true"
          :style="heldHeight ? { minHeight: `${heldHeight}px` } : undefined"
        >
          <v-skeleton-loader boilerplate type="text" color="transparent" class="px-2 py-2" />
          <v-skeleton-loader boilerplate type="paragraph" color="transparent" class="px-2" />
        </div>
      </template>
      <ul v-else-if="comments.items.length > 0" ref="listRef" class="post-comments__list">
        <li v-for="item in comments.items" :key="item.commentId">
          <PostCommentItem :comment="item" />
          <ul v-if="item.replies?.length > 0">
            <li v-for="child in item.replies" :key="child.commentId">
              <PostCommentItem :comment="child" reply />
            </li>
          </ul>
        </li>
      </ul>
      <p v-else ref="listRef" class="post-comments__list text-body-2 text-grey-darken-1 px-5 py-6">
        아직 댓글이 없어요
      </p>

      <ListPagination
        v-if="phase === 'ready'"
        :page="page"
        :size="PAGE_SIZE"
        :total-count="comments.totalCount"
        @update:page="changePage"
      />
    </template>
  </section>
</template>

<style scoped>
.post-comments {
  min-width: 0;
}

.post-comments__head {
  scroll-margin-top: 80px; /* 고정 헤더(64px)에 가리지 않게 */
}

.post-comments__list {
  list-style: none;
  padding: 0;
  border-top: 2px solid #212121;
}
</style>
