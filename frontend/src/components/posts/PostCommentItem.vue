<script setup>
// FR-BOARD-04.8 댓글 한 줄 (댓글·답글·삭제된 자리). 보이기만 하고 「답글」·「수정」·「삭제」의 동작은 04.11~04.13에서 붙인다.
// props: comment (07 「댓글 목록」 items[] 한 개), reply (답글 줄이면 true: 회색 바탕·「ㄴ」·「답글」 없음).
// FR-BOARD-04.11 「답글」을 누르면 open-reply를 보낸다. replyOpen은 그 댓글의 답글 상자가 열려 있는지로 「답글」의 aria-expanded가 된다.
// FR-BOARD-04.12 「수정」을 누르면 open-edit를 보낸다. editing이면 본문·버튼 자리에 slot(고치기 입력)을 그린다.
// 「수정」·「삭제」의 aria-label은 「<쓴 시각>에 쓴 댓글 수정」처럼 달아 내 댓글이 여러 개여도 구분되게 한다.
// FR-BOARD-04.15 (1.5차 E1): 회사명은 글 상세 글쓴이와 같은 CompanyLink(회사 화면 링크)다. 탈퇴한 회원은 글자만이다.
// 「답글」 버튼은 보이는 글자는 그대로 두고 aria-label을 「<회사명> 댓글에 답글」(탈퇴면 「탈퇴한 회원 댓글에 답글」)로 달아 줄마다 구분되게 한다.
import { computed } from 'vue'

import CompanyLink from '@/components/follow/CompanyLink.vue'
import { formatExactTime } from '@/utils/dateText'
import { splitContentLinks } from '@/utils/postContent'

const WITHDRAWN_NAME = '탈퇴한 회원'

const props = defineProps({
  comment: { type: Object, required: true },
  reply: { type: Boolean, default: false },
  replyOpen: { type: Boolean, default: false },
  editing: { type: Boolean, default: false },
})
const emit = defineEmits(['open-reply', 'open-edit', 'ask-delete'])

const authorName = computed(() =>
  props.comment.author?.withdrawn ? WITHDRAWN_NAME : props.comment.author?.companyName,
)
const contentParts = computed(() => splitContentLinks(props.comment.content))
const edited = computed(
  () => new Date(props.comment.updatedAt).getTime() > new Date(props.comment.createdAt).getTime(),
)
</script>

<template>
  <div
    class="post-comment-item text-body-2 pr-5 py-4"
    :class="{ 'post-comment-item--reply': reply }"
  >
    <span v-if="reply" class="post-comment-item__arrow text-grey-darken-1" aria-hidden="true">
      ㄴ
    </span>
    <p v-if="comment.deleted" class="text-grey-darken-1">삭제된 댓글입니다</p>
    <template v-else>
      <div class="d-flex align-center justify-space-between ga-2">
        <p class="post-comment-item__info">
          <span class="post-comment-item__author font-weight-bold text-grey-darken-3"
            ><CompanyLink :author="comment.author"
          /></span>
          <time
            :datetime="comment.createdAt"
            class="text-caption text-grey-darken-1 text-no-wrap ml-2"
          >
            {{ formatExactTime(comment.createdAt) }}
          </time>
          <span v-if="edited" class="text-caption text-grey-darken-1 text-no-wrap ml-2"
            >수정됨</span
          >
        </p>
        <div v-if="comment.mine && !editing" class="d-flex flex-shrink-0">
          <v-btn
            variant="text"
            size="small"
            density="compact"
            color="grey-darken-1"
            class="post-comment-item__edit-button"
            :aria-label="`${formatExactTime(comment.createdAt)}에 쓴 댓글 수정`"
            @click="emit('open-edit')"
          >
            수정
          </v-btn>
          <v-btn
            variant="text"
            size="small"
            density="compact"
            color="grey-darken-1"
            class="post-comment-item__delete-button"
            :aria-label="`${formatExactTime(comment.createdAt)}에 쓴 댓글 삭제`"
            @click="emit('ask-delete')"
          >
            삭제
          </v-btn>
        </div>
      </div>
      <!-- white-space: pre-wrap 안이라 조각 사이에 줄바꿈·들여쓰기를 두지 않는다 -->
      <div v-if="editing" class="mt-2">
        <slot name="editor" />
      </div>
      <div v-else class="post-comment-item__content mt-1">
        <template v-for="(part, index) in contentParts" :key="index"
          ><a
            v-if="part.type === 'link'"
            :href="part.value"
            target="_blank"
            rel="noopener noreferrer"
            >{{ part.value }}</a
          ><template v-else>{{ part.value }}</template></template
        >
      </div>
      <v-btn
        v-if="!reply && !editing"
        variant="text"
        size="small"
        density="compact"
        color="grey-darken-1"
        class="post-comment-item__reply-button mt-1 px-0"
        :aria-expanded="replyOpen"
        :aria-label="`${authorName} 댓글에 답글`"
        @click="emit('open-reply')"
      >
        답글
      </v-btn>
    </template>
  </div>
</template>

<style scoped>
.post-comment-item {
  position: relative;
  font-size: var(--fs-small) !important;
  min-width: 0;
  padding-left: 20px;
  border-bottom: 1px solid var(--line);
}

.post-comment-item--reply {
  padding-left: 65px;
  background: var(--bg);
}

.post-comment-item__arrow {
  position: absolute;
  left: 44px;
  top: 16px;
}

.post-comment-item__info {
  min-width: 0;
  overflow-wrap: anywhere;
}

/* 글자 버튼의 기본 최소 폭(가운데 정렬) 때문에 「답글」이 본문보다 안쪽에서 시작하지 않게 한다 */
.post-comment-item__reply-button {
  min-width: 0;
}

.post-comment-item__content {
  min-width: 0;
  overflow-wrap: anywhere;
  white-space: pre-wrap;
}
</style>
