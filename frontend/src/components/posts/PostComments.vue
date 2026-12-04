<script setup>
// FR-BOARD-04.8 글 보기 아래 댓글 구역 (1쪽). 글 보기 화면이 postId만 주고 부른다.
// 글 번호가 바뀌면 getComments로 다시 부르고, 늦게 온 앞 글의 응답은 버린다 (요청 번호).
// 「댓글 N」의 N은 응답 commentCount다. 댓글은 쪽 없이 1쪽을 한 번 부른다 (쪽 줄은 04.9).
import { onBeforeUnmount, ref, watch } from 'vue'

import { getComments } from '@/api/comments'
import PostCommentItem from '@/components/posts/PostCommentItem.vue'

const props = defineProps({
  postId: { type: [Number, String], required: true },
})

// 'loading' | 'ready' | 'error'
const phase = ref('loading')
const comments = ref(null)
const retrying = ref(false)

let latestRequest = 0 // 요청마다 올리는 번호. 마지막 번호의 응답만 반영한다

function load(postId) {
  const requestId = ++latestRequest
  getComments(postId).then(
    (body) => {
      if (requestId !== latestRequest) return
      comments.value = body
      phase.value = 'ready'
      retrying.value = false
    },
    () => {
      if (requestId !== latestRequest) return
      comments.value = null
      phase.value = 'error'
      retrying.value = false
    },
  )
}

watch(
  () => props.postId,
  (postId) => {
    retrying.value = false
    phase.value = 'loading'
    comments.value = null
    load(postId)
  },
  { immediate: true },
)

function retry() {
  retrying.value = true
  load(props.postId)
}

onBeforeUnmount(() => {
  latestRequest++ // 떠난 뒤에 온 응답은 버린다
})
</script>

<template>
  <section class="post-comments mt-8">
    <template v-if="phase === 'loading'">
      <div role="status">
        <span class="d-sr-only">댓글을 불러오는 중이에요</span>
      </div>
      <div class="post-comments__list" aria-hidden="true">
        <v-skeleton-loader boilerplate type="text" color="transparent" class="px-2 py-2" />
        <v-skeleton-loader boilerplate type="paragraph" color="transparent" class="px-2" />
      </div>
    </template>

    <div v-else-if="phase === 'error'" class="text-center py-8">
      <div role="alert">
        <p class="text-body-1 mb-4">댓글을 불러오지 못했어요</p>
      </div>
      <v-btn color="grey-darken-4" :disabled="retrying" :loading="retrying" @click="retry">
        다시 시도
      </v-btn>
    </div>

    <template v-else>
      <h3 class="text-subtitle-1 mb-3">
        <span class="font-weight-bold">댓글</span>
        <span class="font-weight-bold ml-1">{{ comments.commentCount }}</span>
      </h3>
      <ul v-if="comments.items.length > 0" class="post-comments__list">
        <li v-for="item in comments.items" :key="item.commentId">
          <PostCommentItem :comment="item" />
          <ul v-if="item.replies?.length > 0">
            <li v-for="child in item.replies" :key="child.commentId">
              <PostCommentItem :comment="child" reply />
            </li>
          </ul>
        </li>
      </ul>
      <p v-else class="post-comments__list text-body-2 text-grey-darken-1 px-5 py-6">
        아직 댓글이 없어요
      </p>
    </template>
  </section>
</template>

<style scoped>
.post-comments {
  min-width: 0;
}

.post-comments__list {
  list-style: none;
  padding: 0;
  border-top: 2px solid #212121;
}
</style>
