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
// FR-BOARD-04.10 쪽 줄 아래에 쓰기 상자(로그인했을 때)나 로그인 안내(안 했을 때)를 둔다. 목록이 보이는 상태(쪽을 부르는 중 포함)에서만 그린다.
// 등록하면 지금 아는 totalCount+1로 마지막 쪽을 구해 그 쪽을 다시 부르고(요청 번호는 그대로 쓴다), 받아 그린 뒤 새 댓글로 스크롤하고
// 「등록했어요」를 aria-live로 알린다. 로그인이 풀리면 쓰던 글자·오류를 지운다.
// 받은 totalCount로 구한 마지막 쪽이 부른 쪽보다 뒤면(그사이 남이 써서 밀림) 그 쪽을 한 번만 더 부른다 (등록 뒤 부르기에서만).
// FR-BOARD-02.10 7번: 로그인 안내는 회색 바 하나에 글과 「로그인하러 가기 →」(UiMoreLink)다.
// FR-BOARD-04.11 삭제되지 않은 최상위 댓글의 「답글」을 누르면 그 댓글의 답글들 맨 끝에 같은 입력 부품(「취소」 포함)이 열리고 포커스를 둔다.
// 한 번에 한 곳만 열린다 (다른 곳을 열면 앞의 글자는 버린다). 비로그인이면 로그인 화면으로, 로그인을 되살리는 중이면 아무것도 안 한다.
// 등록하면 { content, parentId }를 보내고, 성공하면 상자를 닫아 「답글」로 포커스를 돌린 뒤 목록을 그대로 둔 채(자리표시 없이)
// 지금 쪽을 다시 불러 바꿔 끼운다 (쪽은 그대로, 「댓글 N」은 새 commentCount, 새 답글로 스크롤·「등록했어요」).
// 실패하면 상자 아래에 안내를 보이고 입력을 남긴다 (부모가 지워졌으면 404 COMMENT_NOT_FOUND, 글이 지워졌으면 404 POST_NOT_FOUND).
// 쪽을 바꾸거나, 로그아웃하거나, 글 번호가 바뀌면 상자를 닫고 글자·오류를 버린다.
// FR-BOARD-04.12 내 댓글의 「수정」을 누르면 본문 자리가 입력으로 바뀐다. 답글 상자와 합쳐 한 번에 한 곳만 열린다.
// 「취소」·Esc는 요청 없이 닫고 「수정」으로 포커스를 돌린다. 본문이 처음과 같으면 「저장」이 막힌다.
// 저장에 성공하면 그 줄의 본문·고친 시각만 바꾼다. 404 COMMENT_NOT_FOUND면 목록을 다시 불러 「이미 지워진 댓글이에요」를 남기고,
// 다시 부른 목록이 404 POST_NOT_FOUND면(글이 지워짐) 입력을 남긴 채 「이 글은 지워졌습니다」를 보인다.
// FR-BOARD-04.13 내 댓글의 「삭제」는 확인 창을 열고, 확인하면 DELETE를 한 번 보낸다 (보내는 동안 창은 busy).
// 성공하면 지금 쪽을 다시 불러 서버가 준 목록을 그대로 그린다 (빈 쪽이면 마지막 쪽). 실패는 창을 연 채 창 안에 문구를 보인다.
import { computed, nextTick, onBeforeUnmount, ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'

import { createComment, deleteComment, getComments, updateComment } from '@/api/comments'
import ConfirmDialog from '@/components/ConfirmDialog.vue'
import ListPagination from '@/components/ListPagination.vue'
import PostCommentInput from '@/components/posts/PostCommentInput.vue'
import CommentWriteError from '@/components/posts/CommentWriteError.vue'
import PostCommentItem from '@/components/posts/PostCommentItem.vue'
import UiMoreLink from '@/components/ui/UiMoreLink.vue'
import { useAuthStore } from '@/stores/auth'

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
const rootRef = ref(null)
const inputRef = ref(null)

const auth = useAuthStore()
const router = useRouter()
const route = useRoute()

const draft = ref('') // 쓰는 중인 글
const submitting = ref(false)
const writeError = ref(null) // null | 'failed' | 'gone'
const announcement = ref('') // aria-live로 알리는 말
const replyTo = ref(null) // 답글 상자가 열린 부모 댓글 번호 (없으면 null)
const replyDraft = ref('')
const replySubmitting = ref(false)
const replyError = ref(null) // null | 'failed' | 'parentGone' | 'gone'
const editId = ref(null) // 고치는 중인 댓글 번호 (없으면 null)
const editDraft = ref('')
const editOriginal = ref('')
const editSubmitting = ref(false)
const editError = ref(null) // null | 'failed' | 'gone'
const notice = ref('') // 목록 위에 남기는 안내
const postGone = ref(false) // 지우려다 글이 지워진 것을 알게 됨 (정한 것 9번)
const deleteTarget = ref(null) // 확인 창이 묻는 댓글 (없으면 null)
const deleteOpen = ref(false)
const deleting = ref(false)
const deleteError = ref('')
// 창은 처음 필요할 때 그린다 (v-dialog는 그려져 있는 동안 라우터 이동을 한 틱 늦춘다)
const deleteMounted = ref(false)
let pendingScrollId = null // 등록한 댓글 번호. 목록을 받아 그린 뒤 그 자리로 스크롤한다

let latestRequest = 0 // 요청마다 올리는 번호. 마지막 번호의 응답만 반영한다

// 쪽을 부른다. 1쪽은 page 없이 부른다. 받은 쪽이 비었는데 totalCount가 있으면 마지막 쪽을 한 번 더 부른다.
// afterSubmit(등록 뒤 부르기)이면 받은 totalCount의 마지막 쪽이 부른 쪽보다 뒤일 때도 그 쪽을 한 번만 더 부른다.
function load(postId, requestedPage, afterSubmit = false) {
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
      if (afterSubmit && lastPage > requestedPage) {
        page.value = lastPage
        load(postId, lastPage) // 더 부르는 것은 한 번뿐이라 afterSubmit 없이 부른다
        return
      }
      comments.value = body
      phase.value = 'ready'
      pageLoading.value = false
      heldHeight.value = null
      retrying.value = false
      scrollToNewComment()
    },
    () => {
      if (requestId !== latestRequest) return
      comments.value = null
      phase.value = 'error'
      pageLoading.value = false
      heldHeight.value = null
      retrying.value = false
      pendingScrollId = null
    },
  )
}

// 새로 등록한 댓글이 화면 밖이면 그 자리로 스크롤한다 (nearest: 이미 보이면 움직이지 않는다)
function scrollToNewComment() {
  const commentId = pendingScrollId
  if (commentId === null) return
  pendingScrollId = null
  nextTick(() => {
    rootRef.value
      ?.querySelector(`[data-comment-id="${commentId}"]`)
      ?.scrollIntoView?.({ block: 'nearest' })
  })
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
    draft.value = ''
    writeError.value = null
    closeBoxes()
    closeDelete()
    notice.value = ''
    postGone.value = false
    announcement.value = ''
    pendingScrollId = null
    load(postId, 1)
  },
  { immediate: true },
)

function retry() {
  retrying.value = true
  load(props.postId, page.value)
}

// 부르는 동안 자리 표시가 지킬 앞 목록 높이를 잰다. 이미 부르는 중이면 자리 표시라 처음 잰 값을 쓴다
function holdListHeight() {
  if (!pageLoading.value) heldHeight.value = listRef.value?.getBoundingClientRect().height ?? null
}

function changePage(next) {
  if (next === page.value) return
  closeBoxes()
  notice.value = ''
  page.value = next
  holdListHeight()
  pageLoading.value = true
  headRef.value?.scrollIntoView?.({ block: 'start' }) // 응답을 기다리기 전에 머리로 올린다
  load(props.postId, next)
}

const showWrite = computed(() => phase.value === 'ready' && !auth.isRestoring)

// 로그아웃하면 쓰던 글자·오류·알림을 지운다 (다시 로그인하면 빈 상자)
watch(
  () => auth.isLoggedIn,
  (loggedIn) => {
    if (loggedIn) return
    draft.value = ''
    writeError.value = null
    closeBoxes()
    closeDelete()
    notice.value = ''
    announcement.value = ''
  },
)

async function submit() {
  if (submitting.value) return
  const sentPostId = props.postId
  submitting.value = true
  writeError.value = null
  announcement.value = ''
  let created
  try {
    created = await createComment(sentPostId, { content: draft.value })
  } catch (error) {
    submitting.value = false
    if (sentPostId !== props.postId || !auth.isLoggedIn) return
    writeError.value = error?.code === 'POST_NOT_FOUND' ? 'gone' : 'failed'
    return
  }
  submitting.value = false
  if (sentPostId !== props.postId) return
  draft.value = ''
  closeBoxes() // 마지막 쪽으로 바뀌므로 열려 있던 답글·고치기 상자는 닫는다
  announcement.value = '등록했습니다'
  const lastPage = Math.ceil(((comments.value?.totalCount ?? 0) + 1) / PAGE_SIZE)
  page.value = lastPage
  holdListHeight() // 목록이 줄었다 늘며 쓰기 상자가 창 밖으로 밀리지 않게 (#721 지은 리뷰)
  pageLoading.value = true
  pendingScrollId = created.commentId
  load(sentPostId, lastPage, true)
  await nextTick() // 입력이 다시 열린 뒤에 포커스를 둔다
  inputRef.value?.focus()
}

// 로그인하면 이 글로 돌아온다 (안내 바 링크 · 「답글」이 같이 쓴다). 라우터 없이 띄우는 곳(부품 테스트)에서도 그려지게 ?.
const loginTo = computed(() => ({ path: '/login', query: { redirect: route?.fullPath } }))

function goLogin() {
  router.push(loginTo.value)
}

function closeReply() {
  replyTo.value = null
  replyDraft.value = ''
  replyError.value = null
  replySubmitting.value = false
}

function focusReplyButton(commentId) {
  rootRef.value
    ?.querySelector(`[data-comment-id="${commentId}"] .post-comment-item__reply-button`)
    ?.focus()
}

async function openReply(commentId) {
  if (auth.isRestoring) return
  if (!auth.isLoggedIn) {
    goLogin()
    return
  }
  if (replyTo.value !== commentId) {
    closeBoxes()
    replyTo.value = commentId
  }
  await nextTick() // 상자가 그려진 뒤에 포커스를 둔다
  rootRef.value?.querySelector('.post-comments__reply-box textarea')?.focus()
}

async function cancelReply() {
  const parentId = replyTo.value
  closeReply()
  await nextTick()
  focusReplyButton(parentId)
}

async function submitReply() {
  if (replySubmitting.value || replyTo.value === null) return
  const sentPostId = props.postId
  const parentId = replyTo.value
  replySubmitting.value = true
  replyError.value = null
  announcement.value = ''
  let created
  try {
    created = await createComment(sentPostId, {
      content: replyDraft.value,
      parentId: Number(parentId),
    })
  } catch (error) {
    if (sentPostId !== props.postId || !auth.isLoggedIn || replyTo.value !== parentId) return
    replySubmitting.value = false
    replyError.value =
      error?.code === 'POST_NOT_FOUND'
        ? 'gone'
        : error?.code === 'COMMENT_NOT_FOUND'
          ? 'parentGone'
          : 'failed'
    return
  }
  if (sentPostId !== props.postId) return
  const stillOpen = replyTo.value === parentId
  if (stillOpen) closeReply()
  announcement.value = '등록했습니다'
  pendingScrollId = created.commentId
  load(sentPostId, page.value) // 목록은 그대로 두고(pageLoading을 켜지 않음) 응답이 오면 바꿔 끼운다
  if (!stillOpen) return
  await nextTick()
  focusReplyButton(parentId)
}

function closeEdit() {
  editId.value = null
  editDraft.value = ''
  editOriginal.value = ''
  editError.value = null
  editSubmitting.value = false
}

// 답글 상자와 고치기 입력은 한 번에 한 곳만 연다 (정한 것 3번)
function closeBoxes() {
  closeReply()
  closeEdit()
}

function focusItemButton(commentId, name) {
  rootRef.value
    ?.querySelector(`[data-comment-id="${commentId}"] .post-comment-item__${name}-button`)
    ?.focus()
}

const editInputRef = ref(null)
// v-for 안의 ref는 배열이 되므로 함수 ref로 지금 열린 입력 하나만 잡는다
const setEditInput = (instance) => {
  editInputRef.value = instance
}

async function openEdit(comment) {
  closeBoxes()
  notice.value = ''
  editId.value = comment.commentId
  editDraft.value = comment.content
  editOriginal.value = comment.content
  await nextTick()
  editInputRef.value?.focus()
}

async function cancelEdit() {
  const commentId = editId.value
  closeEdit()
  await nextTick()
  focusItemButton(commentId, 'edit')
}

function findComment(commentId) {
  for (const item of comments.value?.items ?? []) {
    if (item.commentId === commentId) return item
    const child = item.replies?.find((reply) => reply.commentId === commentId)
    if (child) return child
  }
  return null
}

// 고치거나 지우려던 댓글이 이미 없을 때: 지금 쪽을 다시 부른다. 글까지 지워졌으면 목록·입력을 그대로 두고 onPostGone을 부른다.
async function reloadAfterGone(onPostGone) {
  const postId = props.postId
  const requestId = ++latestRequest
  let requested = page.value
  try {
    let body = await getComments(postId, requested > 1 ? requested : undefined)
    const lastPage = Math.ceil(body.totalCount / PAGE_SIZE)
    if (body.items.length === 0 && body.totalCount > 0 && requested !== lastPage) {
      requested = lastPage
      body = await getComments(postId, requested > 1 ? requested : undefined)
    }
    if (requestId !== latestRequest) return
    page.value = requested
    comments.value = body
    closeBoxes()
    notice.value = '이미 지워진 댓글입니다'
  } catch (error) {
    if (requestId !== latestRequest) return
    if (error?.code === 'POST_NOT_FOUND') onPostGone()
    else {
      closeBoxes()
      comments.value = null
      phase.value = 'error'
    }
  }
}

async function submitEdit() {
  if (editSubmitting.value || editId.value === null) return
  const sentPostId = props.postId
  const commentId = editId.value
  editSubmitting.value = true
  editError.value = null
  announcement.value = ''
  const stale = () => sentPostId !== props.postId || !auth.isLoggedIn || editId.value !== commentId
  let updated
  try {
    updated = await updateComment(commentId, { content: editDraft.value })
  } catch (error) {
    if (stale()) return
    if (error?.code === 'COMMENT_NOT_FOUND') {
      await reloadAfterGone(() => {
        editSubmitting.value = false
        editError.value = 'gone'
      })
      return
    }
    editSubmitting.value = false
    editError.value = error?.code === 'POST_NOT_FOUND' ? 'gone' : 'failed'
    return
  }
  if (sentPostId !== props.postId) return
  const target = findComment(commentId)
  if (target) {
    target.content = updated.content
    target.updatedAt = updated.updatedAt
  }
  if (editId.value !== commentId) return
  closeEdit()
  announcement.value = '저장했습니다'
  await nextTick()
  focusItemButton(commentId, 'edit')
}

const DELETE_FAILED_TEXT = '댓글을 지우지 못했습니다'
const deleteMessage = computed(() => {
  const base = '댓글을 지우시겠습니까? 지우면 되돌릴 수 없습니다.'
  return deleteTarget.value?.replies?.length > 0
    ? `${base} 답글이 있어서 「삭제된 댓글입니다」로 남습니다`
    : base
})

function closeDelete() {
  deleteOpen.value = false
  deleteTarget.value = null
  deleteError.value = ''
  deleting.value = false
}

async function askDelete(comment) {
  deleteTarget.value = comment
  deleteError.value = ''
  deleting.value = false
  deleteMounted.value = true
  await nextTick() // 닫힌 채로 그려진 뒤 열어야 창이 열기 전 포커스(「삭제」)를 기억한다
  deleteOpen.value = true
}

function onDeleteCancel() {
  deleteError.value = ''
}

async function confirmDelete() {
  if (deleting.value || !deleteTarget.value) return
  const sentPostId = props.postId
  const commentId = deleteTarget.value.commentId
  deleting.value = true
  deleteError.value = ''
  announcement.value = ''
  const stale = () =>
    sentPostId !== props.postId || !auth.isLoggedIn || deleteTarget.value?.commentId !== commentId
  try {
    await deleteComment(commentId)
  } catch (error) {
    if (stale()) return
    if (error?.code === 'COMMENT_NOT_FOUND') {
      closeDelete()
      await reloadAfterGone(() => {
        postGone.value = true
      })
      return
    }
    deleting.value = false
    deleteError.value = DELETE_FAILED_TEXT
    return
  }
  if (sentPostId !== props.postId) return
  closeDelete()
  closeBoxes()
  notice.value = ''
  announcement.value = '지웠습니다'
  load(sentPostId, page.value) // 지금 쪽을 다시 불러 서버가 준 목록을 그대로 그린다
  await nextTick()
  headRef.value?.focus({ preventScroll: true }) // 지운 줄의 버튼은 사라지므로 머리에 포커스를 둔다
}

onBeforeUnmount(() => {
  latestRequest++ // 떠난 뒤에 온 응답은 버린다
})
</script>

<template>
  <section ref="rootRef" class="post-comments mt-8">
    <div v-if="phase === 'error'" class="text-center py-8">
      <div role="alert">
        <p class="text-body-1 mb-4">댓글을 불러오지 못했습니다</p>
      </div>
      <v-btn color="grey-darken-4" :disabled="retrying" :loading="retrying" @click="retry">
        다시 시도
      </v-btn>
    </div>

    <template v-else>
      <h3 v-if="phase === 'ready'" ref="headRef" tabindex="-1" class="post-comments__head mb-3">
        <span class="font-weight-bold">댓글</span>
        <span class="post-comments__count font-weight-bold ml-1">{{ comments.commentCount }}</span>
      </h3>

      <p v-if="notice" role="alert" class="post-comments__notice text-body-2 mb-2">{{ notice }}</p>
      <CommentWriteError
        v-if="postGone"
        error="gone"
        failed-text="댓글을 지우지 못했습니다"
        class="mb-3"
      />

      <template v-if="phase === 'loading' || pageLoading">
        <div role="status">
          <span class="d-sr-only">댓글을 불러오는 중입니다</span>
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
        <li v-for="item in comments.items" :key="item.commentId" :data-comment-id="item.commentId">
          <PostCommentItem
            :comment="item"
            :reply-open="replyTo === item.commentId"
            :editing="editId === item.commentId"
            @open-reply="openReply(item.commentId)"
            @open-edit="openEdit(item)"
            @ask-delete="askDelete(item)"
          >
            <template #editor>
              <PostCommentInput
                :ref="setEditInput"
                v-model="editDraft"
                :busy="editSubmitting"
                :submit-blocked="editDraft === editOriginal"
                cancelable
                submit-text="저장"
                aria-label="댓글 고치기"
                @submit="submitEdit"
                @cancel="cancelEdit"
                @escape="cancelEdit"
              />
              <CommentWriteError :error="editError" failed-text="댓글을 고치지 못했습니다" />
            </template>
          </PostCommentItem>
          <ul v-if="item.replies?.length > 0" class="post-comments__replies">
            <li
              v-for="child in item.replies"
              :key="child.commentId"
              :data-comment-id="child.commentId"
            >
              <PostCommentItem
                :comment="child"
                reply
                :editing="editId === child.commentId"
                @open-edit="openEdit(child)"
                @ask-delete="askDelete(child)"
              >
                <template #editor>
                  <PostCommentInput
                    :ref="setEditInput"
                    v-model="editDraft"
                    :busy="editSubmitting"
                    :submit-blocked="editDraft === editOriginal"
                    cancelable
                    submit-text="저장"
                    aria-label="댓글 고치기"
                    @submit="submitEdit"
                    @cancel="cancelEdit"
                    @escape="cancelEdit"
                  />
                  <CommentWriteError :error="editError" failed-text="댓글을 고치지 못했습니다" />
                </template>
              </PostCommentItem>
            </li>
          </ul>
          <div v-if="replyTo === item.commentId" class="post-comments__reply-box">
            <PostCommentInput
              v-model="replyDraft"
              :busy="replySubmitting"
              cancelable
              aria-label="답글"
              placeholder="답글을 남겨 주십시오. 답글에는 회사명이 함께 보입니다."
              @submit="submitReply"
              @cancel="cancelReply"
            />
            <div v-if="replyError" role="alert" class="mt-2">
              <template v-if="replyError === 'gone'">
                <p class="text-body-2 mb-2">이 글은 지워졌습니다</p>
                <v-btn to="/posts" exact color="grey-darken-4" size="small">목록으로</v-btn>
              </template>
              <p v-else-if="replyError === 'parentGone'" class="text-body-2 text-error mb-0">
                이미 지워진 댓글입니다
              </p>
              <p v-else class="text-body-2 text-error mb-0">답글을 등록하지 못했습니다</p>
            </div>
          </div>
        </li>
      </ul>
      <p v-else ref="listRef" class="post-comments__list text-body-2 text-grey-darken-1 px-5 py-6">
        아직 댓글이 없습니다
      </p>

      <ListPagination
        v-if="phase === 'ready'"
        :page="page"
        :size="PAGE_SIZE"
        :total-count="comments.totalCount"
        @update:page="changePage"
      />

      <template v-if="showWrite">
        <div v-if="auth.isLoggedIn" class="mt-4">
          <PostCommentInput
            ref="inputRef"
            v-model="draft"
            :busy="submitting"
            placeholder="댓글을 남겨 주십시오. 댓글에는 회사명이 함께 보입니다."
            @submit="submit"
          />
          <div v-if="writeError" role="alert" class="mt-2">
            <template v-if="writeError === 'gone'">
              <p class="text-body-2 mb-2">이 글은 지워졌습니다</p>
              <v-btn to="/posts" exact color="grey-darken-4" size="small">목록으로</v-btn>
            </template>
            <p v-else class="text-body-2 text-error mb-0">댓글을 등록하지 못했습니다</p>
          </div>
        </div>
        <div
          v-else
          class="post-comments__login d-flex flex-wrap align-center justify-space-between mt-4 py-3"
        >
          <p class="post-comments__login-text text-body-2 mb-0">로그인하면 댓글을 쓸 수 있습니다</p>
          <UiMoreLink :to="loginTo" class="post-comments__login-link flex-0-0 text-no-wrap"
            >로그인하러 가기</UiMoreLink
          >
        </div>
      </template>
      <div v-if="phase === 'ready'" aria-live="polite" class="d-sr-only">{{ announcement }}</div>

      <ConfirmDialog
        v-if="deleteMounted"
        v-model="deleteOpen"
        title="댓글 삭제"
        :message="deleteMessage"
        confirm-text="삭제"
        :busy="deleting"
        :error="deleteError"
        @confirm="confirmDelete"
        @cancel="onDeleteCancel"
      />
    </template>
  </section>
</template>

<style scoped>
.post-comments {
  min-width: 0;
}

.post-comments__head {
  font-size: var(--fs-section);
  color: var(--ink);
  scroll-margin-top: 80px; /* 고정 헤더(64px)에 가리지 않게 */
}

/* 디자인 시안 v2 D2 (FR-BOARD-02.7): 「댓글 N」의 수는 회색 */
.post-comments__count {
  color: var(--mute);
}

.post-comments__login {
  gap: 4px 12px;
  padding-inline: 16px;
  font-size: var(--fs-small); /* 링크 글자 크기를 옆 안내 글과 맞춘다 */
  background: var(--bg);
}

/* 한 줄에 안 들어가면 링크만 둘째 줄 오른쪽으로 내려간다 */
.post-comments__login-link {
  margin-left: auto;
}

@media (max-width: 599.98px) {
  .post-comments__login {
    column-gap: 8px;
    padding-inline: 12px;
  }
}

.post-comments__reply-box {
  min-width: 0;
  padding: 12px 20px 12px 65px; /* 답글 줄과 같은 들여쓰기 */
  border-bottom: 1px solid var(--line);
}

/* 답글 줄 왼쪽에 ○ 글머리 기호가 보이던 것 (FR-BOARD-04.8에서 생긴 버그) */
.post-comments__replies {
  list-style: none;
  padding: 0;
}

.post-comments__list {
  list-style: none;
  padding: 0;
  border-top: 1px solid var(--line);
}
</style>
